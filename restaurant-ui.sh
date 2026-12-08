#!/bin/sh
# Double-clickable launcher for the Restaurant UI (macOS / Linux).
# Run `chmod +x restaurant-ui.sh` once; then double-click or run it.
exec java -jar "$(dirname "$0")/restaurant.jar" --ui
