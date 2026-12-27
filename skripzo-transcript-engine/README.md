# SKRIPZO Open-Source Transcript Engine

Self-hosted, zero-paid-API backend for converting **YouTube videos**, **YouTube Shorts**, **Instagram Reels**, and uploaded **video/audio files** (up to 25 MB) into clean timestamped scripts.

Powered by:
- **`youtube-transcript-api`** — Stage A instant caption extraction (1–2s)
- **`yt-dlp`** + **`ffmpeg`** — lightweight audio-only fallback (max 15 minutes)
- **`faster-whisper`** (`base` / `tiny`, CPU `int8`, `vad_filter=True`) — accurate local transcription for Hindi, Hinglish, and English

> **Android Build Isolation:** This folder sits outside `app/` and is NOT included in `settings.gradle.kts`, so Android APK/AAB builds completely ignore it.

---

## Option 1: Deploy Free on Hugging Face Spaces (Docker SDK — 16 GB RAM)

1. Go to [huggingface.co/spaces](https://huggingface.co/spaces) and click **Create new Space**.
2. Choose:
   - **SDK:** `Docker`
   - **Hardware:** `CPU basic (Free • 16 GB RAM)`
   - **Visibility:** Public or Private
3. Upload the 3 files from `skripzo-transcript-engine/`:
   - `app.py`
   - `requirements.txt`
   - `Dockerfile`
4. Open **Settings → Variables and secrets → New secret**:
   - Name: `ENGINE_SECRET_KEY`
   - Value: *(any strong random secret string, never commit it to GitHub)*
5. Wait for the Space build to turn **Running**. Your base URL will look like:
   ```
   https://your-username-your-space.hf.space
   ```

---

## Option 2: Deploy on Render.com

1. Create a new **Web Service** on [render.com](https://render.com) connected to your GitHub repo.
2. Set **Root Directory** to `skripzo-transcript-engine` and **Environment** to `Docker`.
3. Under **Environment Variables**, add:
   - `ENGINE_SECRET_KEY`: *(your strong random secret)*
   - `WHISPER_MODEL`: `tiny` (recommended for 512 MB free tier) or `base` (recommended for 2 GB+ RAM)
4. Deploy. Render automatically supplies `$PORT` and the container binds to it.

---

## Connect to SKRIPZO Admin Panel

1. Open **SKRIPZO Admin Panel → Studio & App Controls → Media Extractor Engine**.
2. Paste your **Self-Hosted Engine Base URL** (no trailing slash).
3. Enter the matching **Engine Secret Key (`X-Engine-Key`)**.
4. Tap **Test Engine Connection** (`GET /health`) — verify the green **Connected ✓** badge appears.
5. Click **Save Extractor Engine Live**.

---

## API Endpoints

- `GET /health` → Returns `{"status": "ok", "engine": "SKRIPZO Open-Source Extractor"}`.
- `POST /extract` → JSON body `{"url": "...", "language": "auto"}` + optional `X-Engine-Key` header.
- `POST /extract-file` → Multipart upload (`file`, max 25 MB; optional `language`) + optional `X-Engine-Key` header.

Temporary audio files are automatically deleted inside a `finally:` block after every request.
