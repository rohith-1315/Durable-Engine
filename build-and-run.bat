@echo off
REM Quick build and run script for the Durable Engine CLI (Windows)

echo ==========================================
echo   Durable Engine Build Script (Windows)
echo ==========================================
echo.

REM Step 1: Build the project
echo [1/3] Building project...
call mvn clean install -q

if errorlevel 1 (
    echo.
    echo Error: Build failed
    exit /b 1
)

echo.
echo Build successful!
echo.

REM Step 2: Check if JAR exists
set CLI_JAR=cli\target\durable-engine-cli.jar
if not exist "%CLI_JAR%" (
    echo Error: CLI JAR not found at %CLI_JAR%
    exit /b 1
)

echo CLI JAR created at: %CLI_JAR%
echo.

REM Step 3: Run the CLI
echo [2/3] Starting CLI application...
echo.
echo ==========================================
echo   Running Durable Engine CLI
echo ==========================================
echo.

java -jar "%CLI_JAR%" %*
