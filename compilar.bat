@echo off
cd /d "%~dp0"
call dependencias.bat
if errorlevel 1 exit /b 1
if not exist build mkdir build
javac -encoding UTF-8 -cp "lib/*" -d build src\ArtBeer.java src\Pedido.java
if errorlevel 1 exit /b 1
jar cfm GestaoVendas.jar MANIFEST.MF -C build .
