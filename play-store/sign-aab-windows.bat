@echo off
setlocal
echo Letras Diferentes - owner-controlled upload-key signing
echo Keep the keystore and passwords private. Do not upload them to GitHub.
where keytool >nul 2>&1
if errorlevel 1 (
  if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe" set "PATH=%ProgramFiles%\Android\Android Studio\jbr\bin;%PATH%"
)
where keytool >nul 2>&1 || (echo Install a Java JDK or Android Studio first. & pause & exit /b 1)
where jarsigner >nul 2>&1 || (echo jarsigner not found. & pause & exit /b 1)
set "KEYDIR=%USERPROFILE%\LetrasDiferentes-private-signing"
if not exist "%KEYDIR%" mkdir "%KEYDIR%"
set "KEY=%KEYDIR%\letras-diferentes-upload.jks"
if not exist "%KEY%" (
  echo Creating your first upload key. Set a strong password and fill in the certificate prompts.
  keytool -genkeypair -v -storetype PKCS12 -keystore "%KEY%" -alias letras-diferentes-upload -keyalg RSA -keysize 3072 -validity 10000
  if errorlevel 1 exit /b 1
)
set /p "AAB=Paste the full path of the unsigned AAB (without quotes): "
if not exist "%AAB%" (echo AAB not found. & pause & exit /b 1)
set "OUT=%KEYDIR%\letras-diferentes-upload-signed.aab"
if exist "%OUT%" (echo Signed output already exists. Move it aside first to avoid overwriting. & pause & exit /b 1)
jarsigner -keystore "%KEY%" -signedjar "%OUT%" "%AAB%" letras-diferentes-upload
if errorlevel 1 exit /b 1
jarsigner -verify -verbose -certs "%OUT%"
if errorlevel 1 exit /b 1
echo Signed bundle: "%OUT%"
echo Private upload key: "%KEY%"
echo Back up your key securely and separately from your password.
pause
