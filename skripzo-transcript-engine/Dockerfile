FROM python:3.10-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    WHISPER_MODEL=base \
    WHISPER_CACHE_DIR=/tmp/whisper_cache \
    HF_HOME=/tmp/hf_cache \
    PORT=7860

RUN apt-get update && \
    apt-get install -y --no-install-recommends ffmpeg && \
    rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Prepare writable cache directories for non-root Hugging Face Spaces containers
RUN mkdir -p /tmp/whisper_cache /tmp/hf_cache && \
    chmod -R 777 /tmp/whisper_cache /tmp/hf_cache

# Optionally pre-warm the lightweight Whisper model during build (best-effort)
RUN python -c "from faster_whisper import WhisperModel; WhisperModel('base', device='cpu', compute_type='int8', download_root='/tmp/whisper_cache')" || true

COPY app.py .

EXPOSE 7860

CMD ["sh", "-c", "uvicorn app:app --host 0.0.0.0 --port ${PORT:-7860}"]
