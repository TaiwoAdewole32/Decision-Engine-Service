# Build from the repository root (the image needs both ml/ and services/ml-service/):
#   docker build -f services/ml-service/Dockerfile --target runtime -t fairloan-ml-service .
#   docker build -f services/ml-service/Dockerfile --target trainer -t fairloan-trainer .
# docker compose builds both. The model artifact is not baked in: the trainer writes it to a mounted
# folder and the runtime image reads it from MODEL_PATH.

# ---- shared base: training package + service code --------------------------------------
FROM python:3.12-slim AS base
# LightGBM needs the OpenMP runtime.
RUN apt-get update && apt-get install -y --no-install-recommends libgomp1 \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /srv
COPY ml/pyproject.toml ml/pyproject.toml
COPY ml/src ml/src
COPY services/ml-service/pyproject.toml services/ml-service/pyproject.toml
COPY services/ml-service/app services/ml-service/app
RUN pip install --no-cache-dir ./ml ./services/ml-service \
    && useradd --create-home --uid 10001 app

# ---- trainer: one-off job that downloads HMDA data and trains the model ----------------
FROM base AS trainer
RUN pip install --no-cache-dir "./ml[tracking]"
USER app
ENTRYPOINT ["python", "-m", "fairloan.cli"]
CMD ["train", "--data-dir", "/data", "--out", "/artifacts"]

# ---- runtime: the scoring API (default target) ----------------------------------------
FROM base AS runtime
USER app
WORKDIR /srv/services/ml-service
ENV MODEL_PATH=/models/model.joblib
EXPOSE 8000
HEALTHCHECK --interval=10s --timeout=3s --start-period=10s --retries=5 \
    CMD python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8000/health')"
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
