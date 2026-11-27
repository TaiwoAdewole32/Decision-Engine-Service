# Build from the repository root (the image needs both ml/ and services/ml-service/):
#   docker build -f services/ml-service/Dockerfile -t fairloan-ml-service .
# The model artifact is not baked in; mount it and point MODEL_PATH at it:
#   docker run -p 8000:8000 -v ./ml/artifacts/baseline:/models:ro fairloan-ml-service
FROM python:3.12-slim

# LightGBM needs the OpenMP runtime.
RUN apt-get update && apt-get install -y --no-install-recommends libgomp1 \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /srv
COPY ml/pyproject.toml ml/pyproject.toml
COPY ml/src ml/src
COPY services/ml-service/pyproject.toml services/ml-service/pyproject.toml
COPY services/ml-service/app services/ml-service/app
RUN pip install --no-cache-dir ./ml ./services/ml-service

RUN useradd --create-home --uid 10001 app
USER app
WORKDIR /srv/services/ml-service
ENV MODEL_PATH=/models/model.joblib
EXPOSE 8000
HEALTHCHECK --interval=15s --timeout=3s CMD python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8000/health')"
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
