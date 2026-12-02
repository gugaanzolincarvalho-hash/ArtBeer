@echo off
cd /d "%~dp0"
if not exist GestaoVendas.jar call compilar.bat
if errorlevel 1 exit /b 1
java -jar GestaoVendas.jar
