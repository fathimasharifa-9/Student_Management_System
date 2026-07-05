# PowerShell Script to Compile and Run the Student Management System
$ProjectDir = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host "Navigating to project directory: $ProjectDir"
Set-Location $ProjectDir

# Ensure bin folder exists
if (-not (Test-Path "bin")) {
    New-Item -ItemType Directory -Path "bin" | Out-Null
}

# Clear any previous class files
Remove-Item -Path "bin\*" -Recurse -Force -ErrorAction SilentlyContinue

# Verify environment setup (JDK & SQLite jar)
if (-not (Test-Path "jdk\bin\javac.exe")) {
    Write-Error "Portable JDK not found. Please run: python setup_env.py first to download dependencies."
    Exit
}

if (-not (Test-Path "lib\sqlite-jdbc.jar")) {
    Write-Error "SQLite JDBC Driver not found. Please run: python setup_env.py first to download dependencies."
    Exit
}

Write-Host "Compiling Java sources..." -ForegroundColor Green
$javac = ".\jdk\bin\javac.exe"
$classpath = "lib/sqlite-jdbc.jar;lib/slf4j-api.jar;lib/slf4j-simple.jar;lib/javax.servlet-api.jar;lib/flatlaf.jar"
$javaFiles = Get-ChildItem -Path "src" -Filter "*.java" | ForEach-Object { $_.FullName }
$compileCmd = & $javac -d bin -cp $classpath $javaFiles 2>&1

if ($LASTEXITCODE -ne 0) {
    Write-Error "Compilation failed!"
    Write-Output $compileCmd
    Exit
}

Write-Host "Compilation successful. Starting server on http://localhost:8080 ..." -ForegroundColor Green
Write-Host "Press Ctrl+C to stop the server." -ForegroundColor Yellow

$java = ".\jdk\bin\java.exe"
& $java -cp "bin;lib/sqlite-jdbc.jar;lib/slf4j-api.jar;lib/slf4j-simple.jar;lib/javax.servlet-api.jar;lib/flatlaf.jar" Main
