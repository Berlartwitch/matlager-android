param()
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

if (-not (Get-Command java -ErrorAction SilentlyContinue) -and -not $env:JAVA_HOME) {
    $matlagerJavaCandidates = @(
        'C:\Program Files\Android\Android Studio\jbr',
        (Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr')
    )
    $matlagerJava = $matlagerJavaCandidates | Where-Object { Test-Path -LiteralPath (Join-Path $_ 'bin\java.exe') } | Select-Object -First 1
    if ($matlagerJava) { $env:JAVA_HOME = $matlagerJava }
    else { throw 'Java mangler. Installer Android Studio, og bruk medfolgende JDK (17 eller 21).' }
}

if (-not (Test-Path -LiteralPath 'local.properties')) {
    $matlagerSdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
    if (-not (Test-Path -LiteralPath $matlagerSdk)) { throw 'Android SDK mangler. Apne prosjektet i Android Studio og installer Android SDK Platform 35.' }
    $matlagerSdkProperty = $matlagerSdk.Replace('\', '/').Replace(':', '\:')
    [IO.File]::WriteAllText((Join-Path $PSScriptRoot 'local.properties'), "sdk.dir=$matlagerSdkProperty`n", [Text.UTF8Encoding]::new($false))
}

& "$PSScriptRoot\gradlew.bat" --no-daemon testDebugUnitTest lintDebug assembleDebug
if ($LASTEXITCODE -ne 0) { throw "Byggingen feilet (kode $LASTEXITCODE). Les feilmeldingen over." }
$matlagerApk = Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path -LiteralPath $matlagerApk)) { throw 'Ingen APK ble funnet etter bygging.' }
Copy-Item -LiteralPath $matlagerApk -Destination (Join-Path $PSScriptRoot 'Matlager-debug.apk')
Write-Output 'Ferdig: Matlager-debug.apk. Overfor filen til Android-telefonen og apne den for a installere.'
