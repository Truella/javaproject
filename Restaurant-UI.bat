@echo off
rem Double-clickable launcher for the Restaurant UI (Windows).
rem Uses javaw so no console window stays open behind the app.
start "" javaw -jar "%~dp0restaurant.jar" --ui
