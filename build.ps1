$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$version = '9.4.1'
$cache = Join-Path $env:LOCALAPPDATA 'StkQuiet-build'
New-Item -ItemType Directory -Force $cache | Out-Null
$dir = Join-Path $cache "gradle-$version"
if (!(Test-Path (Join-Path $dir 'bin\gradle.bat'))) {
    $zip = Join-Path $cache "gradle-$version-bin.zip"
    $url = "https://services.gradle.org/distributions/gradle-$version-bin.zip"
    Invoke-WebRequest -Uri $url -OutFile $zip
    $expected = '2ab2958f2a1e51120c326cad6f385153bb11ee93b3c216c5fccebfdfbb7ec6cb'
    $actual = (Get-FileHash $zip -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($expected -ne $actual) { throw 'Gradle SHA256 mismatch' }
    Expand-Archive $zip -DestinationPath $cache -Force
}
& (Join-Path $dir 'bin\gradle.bat') --no-daemon :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Gradle build failed' }
Write-Host 'APK: app\build\outputs\apk\debug\app-debug.apk'
