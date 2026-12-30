@echo off
setlocal
pushd "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "apk-yap.ps1" %*
set "ERR=%ERRORLEVEL%"
popd
echo.
if not "%ERR%"=="0" (
  echo Islem hata ile sonlandi (Kod: %ERR%).
)
pause
exit /b %ERR%
