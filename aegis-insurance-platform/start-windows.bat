@echo off
setlocal
where java >nul 2>nul || (echo Java 21 is required. & exit /b 1)
where mvn >nul 2>nul
if errorlevel 1 (echo Maven 3.9+ not found. Install Maven or use docker compose up --build. & exit /b 1)
echo Starting Aegis services in separate windows...
start "Aegis Eureka" cmd /k "cd /d %~dp0eureka-server && mvn spring-boot:run"
timeout /t 8 /nobreak >nul
start "Aegis Auth" cmd /k "cd /d %~dp0auth-service && mvn spring-boot:run"
start "Aegis Policy" cmd /k "cd /d %~dp0policy-service && mvn spring-boot:run"
timeout /t 4 /nobreak >nul
start "Aegis Claims" cmd /k "cd /d %~dp0claim-service && mvn spring-boot:run"
start "Aegis Approvals" cmd /k "cd /d %~dp0approval-service && mvn spring-boot:run"
start "Aegis Gateway" cmd /k "cd /d %~dp0api-gateway && mvn spring-boot:run"
start "Aegis Frontend" cmd /k "cd /d %~dp0frontend && node serve.js"
echo Started. Eureka: http://localhost:8761  Frontend: http://localhost:5500
