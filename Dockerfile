# Community-maintained container packaging of the official TDLib Telegram Bot API server.
# The server binary itself is built from Telegram's upstream source.
FROM ghcr.io/gramiojs/telegram-bot-api:latest

# Render routes public HTTPS traffic to this internal HTTP port.
ENV TELEGRAM_HTTP_PORT=10000
ENV TELEGRAM_LOCAL=1
