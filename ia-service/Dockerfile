FROM python:3.15-slim@sha256:0f67aa500f18586fe4e9bb124c4431661e28e5254fddab76027fc8b8fc751b8a AS base
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 PIP_NO_CACHE_DIR=1
WORKDIR /app

# Correções de segurança do sistema que a imagem oficial ainda não trouxe.
RUN apt-get update && apt-get -y upgrade && rm -rf /var/lib/apt/lists/*

# Só as versões travadas, conferidas pelo hash (./travar.sh refaz a lista).
COPY requirements.txt ./
RUN pip install --no-compile --require-hashes --only-binary :all: -r requirements.txt
COPY pyproject.toml ./
COPY src ./src
RUN pip install --no-compile --no-deps --no-build-isolation . && useradd --system --uid 10001 ia

COPY prompts ./prompts
COPY golden ./golden
ENV IA_PASTA_PROMPTS=/app/prompts IA_PASTA_GOLDEN=/app/golden

USER ia
EXPOSE 8090
HEALTHCHECK --interval=10s --timeout=3s --retries=5 \
  CMD python -c "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8090/saude', timeout=2)"
CMD ["uvicorn", "ia_service.main:criar_app", "--factory", "--host", "0.0.0.0", "--port", "8090", "--no-access-log"]
