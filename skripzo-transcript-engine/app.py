import hmac
import logging
import os
import re
import shutil
import tempfile
import threading
from pathlib import Path
from typing import List, Optional
from urllib.parse import parse_qs, urlparse

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

logging.basicConfig(level=logging.INFO, format="%(asctime)s [%(levelname)s] %(message)s")
logger = logging.getLogger("skripzo-engine")

MAX_UPLOAD_BYTES = 25 * 1024 * 1024  # 25 MB
MAX_AUDIO_DURATION_SEC = 15 * 60     # 15 minutes
ALLOWED_UPLOAD_EXTS = {
    ".mp4", ".mov", ".mkv", ".webm", ".avi", ".m4v",
    ".mp3", ".m4a", ".wav", ".aac", ".ogg", ".opus", ".flac"
}

WHISPER_MODEL_NAME = os.getenv("WHISPER_MODEL", "base").strip() or "base"
WHISPER_CACHE_DIR = os.getenv("WHISPER_CACHE_DIR", "/tmp/whisper_cache").strip() or "/tmp/whisper_cache"

_whisper_model = None
_whisper_lock = threading.Lock()

LANG_ALIAS_TO_ISO = {
    "hindi": "hi",
    "english": "en",
    "urdu": "ur",
    "bengali": "bn",
    "tamil": "ta",
    "telugu": "te",
    "marathi": "mr",
    "gujarati": "gu",
    "punjabi": "pa",
    "kannada": "kn",
    "malayalam": "ml",
    "spanish": "es",
    "french": "fr",
    "german": "de",
    "arabic": "ar",
    "hinglish": None,
    "auto": None,
    "auto-detect": None,
    "": None,
}


def normalize_whisper_language(preferred_language: str) -> Optional[str]:
    """Convert display names or locale tags to a valid Whisper ISO-639-1 code (or None for auto)."""
    pref = (preferred_language or "auto").strip().lower()
    if pref in LANG_ALIAS_TO_ISO:
        return LANG_ALIAS_TO_ISO[pref]
    base = re.split(r"[-_\s]", pref)[0]
    if base in LANG_ALIAS_TO_ISO:
        return LANG_ALIAS_TO_ISO[base]
    if re.fullmatch(r"[a-z]{2,3}", base):
        return base
    return None

app = FastAPI(
    title="SKRIPZO Open-Source Transcript Engine",
    version="1.0.0",
    description="Self-hosted zero-paid-API video/audio-to-script extractor powered by youtube-transcript-api, yt-dlp, and faster-whisper."
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["*"],
)


class ExtractRequest(BaseModel):
    url: str = Field(..., min_length=8, max_length=2048)
    language: str = Field(default="auto", max_length=24)


class TranscriptSegment(BaseModel):
    start: float
    text: str


class ExtractResponse(BaseModel):
    success: bool
    platform: str
    source: str
    language: str
    transcript: str
    segments: List[TranscriptSegment]


def verify_engine_key(x_engine_key: Optional[str] = Header(default=None, alias="X-Engine-Key")):
    """Optional shared-secret protection using constant-time comparison."""
    configured = os.getenv("ENGINE_SECRET_KEY", "").strip()
    if not configured:
        return
    provided = (x_engine_key or "").strip()
    if not provided or not hmac.compare_digest(provided.encode("utf-8"), configured.encode("utf-8")):
        raise HTTPException(
            status_code=401,
            detail="Unauthorized: invalid or missing X-Engine-Key header."
        )


def detect_platform(raw_url: str) -> str:
    parsed = urlparse(raw_url.strip())
    if parsed.scheme.lower() not in ("http", "https") or not parsed.netloc:
        raise HTTPException(status_code=400, detail="Please enter a valid http/https video link.")
    host = parsed.netloc.lower().lstrip("www.")
    if host in ("youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "youtube-nocookie.com"):
        return "youtube"
    if host in ("instagram.com", "m.instagram.com", "instagr.am"):
        return "instagram"
    return "other"


def extract_youtube_video_id(raw_url: str) -> Optional[str]:
    parsed = urlparse(raw_url.strip())
    host = parsed.netloc.lower().lstrip("www.")
    path = parsed.path or ""
    if host == "youtu.be":
        vid = path.strip("/").split("/")[0]
        return vid if re.fullmatch(r"[A-Za-z0-9_-]{11}", vid) else None
    if "youtube" in host:
        qs = parse_qs(parsed.query)
        if qs.get("v"):
            vid = qs["v"][0]
            return vid if re.fullmatch(r"[A-Za-z0-9_-]{11}", vid) else None
        for prefix in ("/shorts/", "/embed/", "/live/", "/v/"):
            if prefix in path:
                vid = path.split(prefix, 1)[1].split("/")[0].split("?")[0]
                return vid if re.fullmatch(r"[A-Za-z0-9_-]{11}", vid) else None
    return None


def try_youtube_captions(video_id: str, preferred_language: str) -> Optional[ExtractResponse]:
    """Stage A: Instant caption fetch via youtube-transcript-api (1-2s, zero audio download)."""
    try:
        from youtube_transcript_api import YouTubeTranscriptApi
    except ImportError:
        logger.warning("youtube-transcript-api not installed; skipping Stage A.")
        return None

    iso_pref = normalize_whisper_language(preferred_language)
    lang_priority = []
    if iso_pref:
        lang_priority.append(iso_pref)
    for code in ("hi", "en", "en-IN", "en-US", "hi-IN"):
        if code not in lang_priority:
            lang_priority.append(code)

    try:
        api = YouTubeTranscriptApi()
        transcript_list = api.list(video_id) if hasattr(api, "list") else YouTubeTranscriptApi.list_transcripts(video_id)
        chosen = None
        for finder in ("find_manually_created_transcript", "find_generated_transcript"):
            if chosen is not None:
                break
            try:
                chosen = getattr(transcript_list, finder)(lang_priority)
            except Exception:
                pass
        if chosen is None:
            for item in transcript_list:
                chosen = item
                break
        if chosen is None:
            return None

        raw_items = chosen.fetch()
        segments: List[TranscriptSegment] = []
        for entry in raw_items:
            if isinstance(entry, dict):
                txt = str(entry.get("text", "")).strip()
                st = float(entry.get("start", 0.0) or 0.0)
            else:
                txt = str(getattr(entry, "text", "")).strip()
                st = float(getattr(entry, "start", 0.0) or 0.0)
            txt = re.sub(r"\s+", " ", txt).strip()
            if txt:
                segments.append(TranscriptSegment(start=round(st, 2), text=txt))

        full_text = " ".join(s.text for s in segments).strip()
        if not full_text:
            return None

        detected_lang = str(getattr(chosen, "language_code", "auto") or "auto")
        return ExtractResponse(
            success=True,
            platform="youtube",
            source="captions",
            language=detected_lang,
            transcript=full_text,
            segments=segments
        )
    except Exception as exc:
        logger.info("Stage A captions unavailable for %s: %s", video_id, exc)
        return None


def get_whisper_model():
    global _whisper_model
    if _whisper_model is None:
        with _whisper_lock:
            if _whisper_model is None:
                os.makedirs(WHISPER_CACHE_DIR, exist_ok=True)
                from faster_whisper import WhisperModel
                logger.info("Loading faster-whisper model '%s' (CPU int8)...", WHISPER_MODEL_NAME)
                _whisper_model = WhisperModel(
                    WHISPER_MODEL_NAME,
                    device="cpu",
                    compute_type="int8",
                    download_root=WHISPER_CACHE_DIR
                )
    return _whisper_model


def download_audio_with_ytdlp(url: str, temp_dir: str) -> Path:
    """Download lightweight audio-only stream with a strict 15-minute limit."""
    import yt_dlp

    output_tpl = os.path.join(temp_dir, "audio.%(ext)s")

    def duration_filter(info, *, incomplete):
        duration = info.get("duration")
        if duration and duration > MAX_AUDIO_DURATION_SEC:
            return f"Video exceeds {MAX_AUDIO_DURATION_SEC // 60}-minute limit for open-source extraction."
        return None

    ydl_opts = {
        "format": "bestaudio[ext=m4a]/bestaudio/best",
        "outtmpl": output_tpl,
        "noplaylist": True,
        "quiet": True,
        "no_warnings": True,
        "socket_timeout": 30,
        "max_filesize": MAX_UPLOAD_BYTES * 2,
        "match_filter": duration_filter,
        "postprocessors": [
            {
                "key": "FFmpegExtractAudio",
                "preferredcodec": "mp3",
                "preferredquality": "64",
            }
        ],
    }

    try:
        with yt_dlp.YoutubeDL(ydl_opts) as ydl:
            info = ydl.extract_info(url, download=True)
            if info and info.get("duration") and info["duration"] > MAX_AUDIO_DURATION_SEC:
                raise HTTPException(
                    status_code=400,
                    detail="Video is longer than 15 minutes. Please trim or upload a shorter clip."
                )
    except HTTPException:
        raise
    except Exception as exc:
        msg = str(exc).lower()
        if "private" in msg or "login" in msg or "sign in" in msg:
            raise HTTPException(
                status_code=403,
                detail="This video or Reel appears private or requires login. Download it and upload the file instead."
            )
        if "unavailable" in msg or "not found" in msg or "404" in msg:
            raise HTTPException(
                status_code=404,
                detail="Video not found or unavailable. Please check the link and try again."
            )
        if "exceeds" in msg or "15-minute" in msg:
            raise HTTPException(
                status_code=400,
                detail="Video is longer than 15 minutes. Please trim or upload a shorter clip."
            )
        raise HTTPException(
            status_code=422,
            detail="Could not download audio from this link. Try uploading the video/audio file directly."
        )

    candidates = sorted(Path(temp_dir).glob("audio.*"), key=lambda p: p.stat().st_size, reverse=True)
    if not candidates:
        raise HTTPException(status_code=422, detail="Audio stream could not be extracted from this URL.")
    return candidates[0]


def transcribe_with_whisper(audio_path: Path, platform: str, preferred_language: str) -> ExtractResponse:
    model = get_whisper_model()
    lang_arg = normalize_whisper_language(preferred_language)

    try:
        segments_iter, info = model.transcribe(
            str(audio_path),
            language=lang_arg,
            beam_size=1,
            vad_filter=True,
            vad_parameters={"min_silence_duration_ms": 500},
        )
        segments: List[TranscriptSegment] = []
        for seg in segments_iter:
            txt = re.sub(r"\s+", " ", (seg.text or "")).strip()
            if txt:
                segments.append(TranscriptSegment(start=round(float(seg.start), 2), text=txt))
    except Exception:
        logger.exception("Whisper transcription failed")
        raise HTTPException(
            status_code=500,
            detail="Transcription failed on the server. Please try again with a shorter clip."
        )

    full_text = " ".join(s.text for s in segments).strip()
    if not full_text:
        raise HTTPException(
            status_code=422,
            detail="No clear speech was detected in this media file."
        )

    detected_lang = str(getattr(info, "language", lang_arg or "auto") or "auto")
    return ExtractResponse(
        success=True,
        platform=platform,
        source="whisper",
        language=detected_lang,
        transcript=full_text,
        segments=segments
    )


@app.get("/health")
def health():
    return {
        "status": "ok",
        "engine": "SKRIPZO Open-Source Extractor",
        "whisper_model": WHISPER_MODEL_NAME,
        "auth_enabled": bool(os.getenv("ENGINE_SECRET_KEY", "").strip()),
    }


@app.post("/extract", response_model=ExtractResponse, dependencies=[Depends(verify_engine_key)])
def extract_from_url(payload: ExtractRequest):
    raw_url = payload.url.strip()
    platform = detect_platform(raw_url)
    if platform == "other":
        raise HTTPException(
            status_code=400,
            detail="Unsupported link. Paste a public YouTube Video, YouTube Shorts, or Instagram Reel URL."
        )

    # Stage A: Instant YouTube Captions (1-2s)
    if platform == "youtube":
        video_id = extract_youtube_video_id(raw_url)
        if not video_id:
            raise HTTPException(status_code=400, detail="Could not find a valid YouTube video ID in this link.")
        caption_res = try_youtube_captions(video_id, payload.language)
        if caption_res is not None:
            return caption_res

    # Stage B: Open-source yt-dlp audio-only + faster-whisper local CPU transcription
    temp_dir = tempfile.mkdtemp(prefix="skripzo_extract_")
    try:
        audio_path = download_audio_with_ytdlp(raw_url, temp_dir)
        return transcribe_with_whisper(audio_path, platform=platform, preferred_language=payload.language)
    finally:
        shutil.rmtree(temp_dir, ignore_errors=True)


@app.post("/extract-file", response_model=ExtractResponse, dependencies=[Depends(verify_engine_key)])
async def extract_from_file(
    file: UploadFile = File(...),
    language: str = Form(default="auto")
):
    filename = Path(file.filename or "upload.mp4").name
    ext = Path(filename).suffix.lower() or ".mp4"
    if ext not in ALLOWED_UPLOAD_EXTS:
        raise HTTPException(
            status_code=400,
            detail="Unsupported file type. Please upload an MP4, MOV, WebM, MP3, M4A, WAV, AAC, or OGG file."
        )

    temp_dir = tempfile.mkdtemp(prefix="skripzo_upload_")
    target_path = Path(temp_dir) / f"input{ext}"
    total_bytes = 0
    try:
        with target_path.open("wb") as out:
            while True:
                chunk = await file.read(1024 * 1024)
                if not chunk:
                    break
                total_bytes += len(chunk)
                if total_bytes > MAX_UPLOAD_BYTES:
                    raise HTTPException(
                        status_code=413,
                        detail="File exceeds the 25 MB limit. Please upload a shorter or compressed clip."
                    )
                out.write(chunk)

        if total_bytes == 0:
            raise HTTPException(status_code=400, detail="Uploaded file is empty.")

        return transcribe_with_whisper(target_path, platform="upload", preferred_language=language)
    finally:
        await file.close()
        shutil.rmtree(temp_dir, ignore_errors=True)
