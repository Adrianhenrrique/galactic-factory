@echo off
setlocal
title Galactic Factory - compilar
cd /d "%~dp0"
if not exist gradlew.bat (
  echo Extraia o zip inteiro antes de abrir este arquivo.
  goto fim
)
set "JDK=%LOCALAPPDATA%\galactic-factory-jdk21"
if not exist "%JDK%\bin\javac.exe" (
  echo Baixando o Java 21, so na primeira vez...
  if exist "%JDK%" rmdir /s /q "%JDK%"
  mkdir "%JDK%"
  curl.exe -fL "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse" -o "%TEMP%\gf-jdk21.zip"
  if errorlevel 1 goto semjava
  tar.exe -xf "%TEMP%\gf-jdk21.zip" -C "%JDK%" --strip-components=1
  if errorlevel 1 goto semjava
)
set "JAVA_HOME=%JDK%"
echo Compilando. A primeira vez baixa o Minecraft e o NeoForge e demora alguns minutos...
call gradlew.bat build --no-daemon --console=plain > compilacao.txt 2>&1
if errorlevel 1 (
  echo.
  echo DEU ERRO. O motivo esta no arquivo compilacao.txt.
  start "" notepad compilacao.txt
  goto fim
)
echo.
echo PRONTO. O .jar esta na pasta que abriu.
start "" explorer "%~dp0build\libs"
goto fim
:semjava
echo Nao consegui baixar o Java 21. Confira a internet e tente de novo.
:fim
echo.
pause
