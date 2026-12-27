@echo off
cd /d "%~dp0"

docker compose up -d --wait
if errorlevel 1 (
    echo.
    echo No se pudo encender la base. Abre Docker Desktop, espera "Engine running" e intenta otra vez.
    pause
    exit /b 1
)

rem Si Java o la web quedaron encendidos de antes, los cierra para liberar sus puertos
for %%p in (8081 5173) do (
    for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":%%p " ^| findstr LISTENING') do taskkill /PID %%a /F >nul 2>&1
)

start "BilleteraSegura - JAVA" cmd /k mvnw.cmd spring-boot:run
cd web
start "BilleteraSegura - WEB" cmd /k npm run dev
