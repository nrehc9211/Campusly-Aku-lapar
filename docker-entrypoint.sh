#!/bin/sh
# Starts Campusly inside Docker.
# Every file Java writes (data/, uploads/, output/, config.txt) lives in $STORAGE_DIR.
# On Railway, mount a Volume at /app/storage so accounts, posts and user API keys survive restarts.
set -e
STORE="${STORAGE_DIR:-/app/storage}"
mkdir -p "$STORE"

for d in data uploads output; do
    if [ ! -d "$STORE/$d" ]; then
        if [ -d "/app/seed/$d" ]; then
            cp -r "/app/seed/$d" "$STORE/$d"          # first start: the demo data from GitHub
        else
            mkdir -p "$STORE/$d"
        fi
    fi
    rm -rf "/app/$d"
    ln -s "$STORE/$d" "/app/$d"
done

# config.txt only holds the keys users enter on the website (USER_KEY_...).
# The main settings and API_KEY come from environment variables.
if [ ! -f "$STORE/config.txt" ]; then
    echo "# Created on the server. Main settings are environment variables; user keys are added below by Java." > "$STORE/config.txt"
fi
ln -sf "$STORE/config.txt" /app/config.txt

exec java -cp out app.Main
