@echo off
if not exist lib mkdir lib
call :baixar org/xerial/sqlite-jdbc/3.50.3.0/sqlite-jdbc-3.50.3.0.jar sqlite-jdbc.jar
if errorlevel 1 exit /b 1
call :baixar com/google/code/gson/gson/2.13.1/gson-2.13.1.jar gson.jar
exit /b %errorlevel%

:baixar
if exist "lib\%2" exit /b 0
curl.exe -fLsS "https://repo.maven.apache.org/maven2/%1" -o "lib\%2.tmp"
if errorlevel 1 exit /b 1
move /y "lib\%2.tmp" "lib\%2" >nul
