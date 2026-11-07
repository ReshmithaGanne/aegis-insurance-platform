@echo off
where mvn >nul 2>nul
if %ERRORLEVEL% EQU 0 (
  mvn %*
  exit /b %ERRORLEVEL%
)
echo Maven is not installed. Install Maven 3.9+ or run this project with Docker Compose.
exit /b 127
