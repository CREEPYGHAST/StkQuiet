$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$dir = Join-Path (Get-Location) 'build\host'
New-Item -ItemType Directory -Force $dir | Out-Null
$archive = Join-Path $dir 'api.zip'
if (!(Test-Path $archive)) {
    Invoke-WebRequest -UseBasicParsing -Uri 'https://repo.maven.apache.org/maven2/io/github/libxposed/api/102.0.0/api-102.0.0.aar' -OutFile $archive
}
if ((Get-FileHash $archive).Hash -ne '423484A6E1807E7A423C4B88FCD8176D104318259D91791877FED88FE91479D0') {
    throw 'API archive checksum mismatch'
}
Expand-Archive -Path $archive -DestinationPath "$dir\api" -Force
$cp = "$env:ANDROID_HOME\platforms\android-37.0\android.jar;$dir\api\classes.jar"
$src = 'app\src\main\java\io\github\creepyghast\stkquiet'
$tests = (Get-ChildItem -Path tests -Recurse -Filter *.java).FullName
& "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 --release 17 -d "$dir\classes" -cp $cp "$src\Policy.java" "$src\Preferences.java" "$src\QuietModule.java" $tests
if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
foreach ($test in 'PolicyTest','HookTest') {
    & "$env:JAVA_HOME\bin\java.exe" -cp "$dir\classes;$cp" "io.github.creepyghast.stkquiet.$test"
    if ($LASTEXITCODE -ne 0) { throw "$test failed" }
}
