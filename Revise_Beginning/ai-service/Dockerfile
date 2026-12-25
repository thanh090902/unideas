FROM python:3.12-slim
WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app/ app/

# Render/Railway quy uoc dung bien PORT - mac dinh 8000 khop voi AI_SERVICE_BASE_URL localhost:8000 dung khi chay local.
CMD ["sh", "-c", "uvicorn app.main:app --host 0.0.0.0 --port ${PORT:-8000}"]
