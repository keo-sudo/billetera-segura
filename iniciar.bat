@echo off
cd /d "%~dp0"

docker compose up -d --wait
if errorlevel 1 (
    echo.
    echo No se pudo encender la base. Abre Docker Desktop, espera "Engine running" e intenta otra vez.
    pause
    exit /b 1
)

start "BilleteraSegura - JAVA" cmd /k mvnw.cmd spring-boot:run
cd web
start "BilleteraSegura - WEB" cmd /k npm run dev
