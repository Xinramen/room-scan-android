param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$AndroidSdk = $env:ANDROID_HOME,
    [string]$Gradle = (Join-Path $PSScriptRoot 'gradlew.bat'),
    [string]$GradleUserHome = (Join-Path $PSScriptRoot '.gradle/user-home')
)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome -or -not (Test-Path -LiteralPath "$JavaHome/bin/java.exe")) { throw 'Set JAVA_HOME or pass -JavaHome with a Java 17 installation.' }
if (-not $AndroidSdk -or -not (Test-Path -LiteralPath "$AndroidSdk/platforms/android-35/android.jar")) { throw 'Install Android SDK platform 35 and pass -AndroidSdk.' }
$env:JAVA_HOME = $JavaHome
$env:ANDROID_HOME = $AndroidSdk
$env:ANDROID_USER_HOME = Join-Path $PSScriptRoot '.gradle/android-user'
$env:GRADLE_USER_HOME = $GradleUserHome
Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force '.gradle' | Out-Null
    if (-not (Test-Path -LiteralPath '.gradle/debug.keystore')) {
        if (Test-Path -LiteralPath 'signing-cert.sha256') { throw 'Restore the original private .gradle/debug.keystore before building updates. Generating a new key would break updates for existing installs.' }
        & "$JavaHome/bin/keytool.exe" -genkeypair -keystore '.gradle/debug.keystore' -storepass android -keypass android -alias androiddebugkey -dname 'CN=Android Debug,O=Android,C=US' -keyalg RSA -keysize 2048 -validity 10000
        if ($LASTEXITCODE -ne 0) { throw 'Could not create development signing key.' }
    }
    & "$JavaHome/bin/keytool.exe" -exportcert -keystore '.gradle/debug.keystore' -storepass android -alias androiddebugkey -file '.gradle/signing-certificate.der'
    if ($LASTEXITCODE -ne 0) { throw 'Could not read development signing certificate.' }
    $actualCertificate = (Get-FileHash -LiteralPath '.gradle/signing-certificate.der' -Algorithm SHA256).Hash.ToLowerInvariant()
    if ((Test-Path -LiteralPath 'signing-cert.sha256') -and $actualCertificate -ne (Get-Content 'signing-cert.sha256' -Raw).Trim()) { throw 'Wrong signing key: this APK would not update the existing app.' }
    & $Gradle --no-daemon assembleDebug lintDebug testDebugUnitTest
    if ($LASTEXITCODE -ne 0) { throw 'Android build or lint failed.' }
    Write-Output (Join-Path $PSScriptRoot 'app/build/outputs/apk/debug/app-debug.apk')
} finally { Pop-Location }
