FROM python:3.13-alpine
# Servis ne radi kao root.
RUN adduser -S -D app
USER app
COPY shop.py shop.css logo.svg /app/
ENV PYTHONUNBUFFERED=1
ENTRYPOINT ["python", "/app/shop.py"]
