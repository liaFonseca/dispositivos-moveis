# Imagem do interactions-service. O contexto de build é a pasta backend/ (para poder copiar common/).
FROM python:3.12-slim
WORKDIR /app
COPY common/requirements.txt /app/requirements.txt
RUN pip install --no-cache-dir -r /app/requirements.txt
COPY common /app/common
COPY interactions-service /app/service
ENV DB_PATH=/data/interactions.db
EXPOSE 8000
CMD ["uvicorn", "service.main:app", "--host", "0.0.0.0", "--port", "8000"]
