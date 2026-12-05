@echo off
rem Build the game and run it. Double-click this file.
cd /d "%~dp0"
javac -encoding UTF-8 -d build src\game\*.java
if errorlevel 1 (
    echo.
    echo Build failed. Check that JDK is installed and read the messages above.
    pause
    exit /b 1
)
start "" javaw -cp build game.GameWindow
