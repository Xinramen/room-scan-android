param(
    [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][string]$Notes,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$AndroidSdk = $env:ANDROID_HOME,
    [string]$Gradle,
    [string]$GradleUserHome,
    [string]$RepoCheckout
)
$ErrorActionPreference = 'Stop'
$androidRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$workspace = Split-Path $androidRoot -Parent
$repository = 'https://github.com/Xinramen/room-scan-android.git'
if ($Notes.Length -gt 2000) { throw 'Release notes must be no longer than 2000 characters.' }
if (-not $RepoCheckout) { $RepoCheckout = Join-Path $workspace 'work/github-publish' }
$RepoCheckout = [IO.Path]::GetFullPath($RepoCheckout)
if ($RepoCheckout -eq $workspace -or $RepoCheckout -eq $androidRoot) { throw 'Use a separate publishing checkout; the source workspace must not be replaced.' }
if (-not $JavaHome) {
    $bundledJava = Join-Path $workspace 'work/android-tools/java'
    $jdk = Get-ChildItem -LiteralPath $bundledJava -Directory -ErrorAction SilentlyContinue | Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'bin/java.exe') } | Select-Object -First 1
    if ($jdk) { $JavaHome = $jdk.FullName }
}
if (-not $AndroidSdk) { $AndroidSdk = Join-Path $workspace 'work/android-tools/sdk' }
if (-not $Gradle) {
    $cachedGradle = Join-Path $workspace 'work/android-tools/gradle-8.11.1/bin/gradle.bat'
    $Gradle = if (Test-Path -LiteralPath $cachedGradle) { $cachedGradle } else { Join-Path $androidRoot 'gradlew.bat' }
}
if (-not $GradleUserHome) {
    $cache = Join-Path $workspace 'work/android-tools/gradle-cache'
    $GradleUserHome = if (Test-Path -LiteralPath $cache) { $cache } else { Join-Path $androidRoot '.gradle/user-home' }
}
if (-not $JavaHome -or -not (Test-Path -LiteralPath (Join-Path $JavaHome 'bin/java.exe'))) { throw 'Java 17 is required. Pass -JavaHome.' }
if (-not (Test-Path -LiteralPath (Join-Path $AndroidSdk 'platforms/android-35/android.jar'))) { throw 'Android SDK platform 35 is required. Pass -AndroidSdk.' }
if (-not (Test-Path -LiteralPath (Join-Path $androidRoot '.gradle/debug.keystore'))) { throw 'Restore the original private Android signing key before publishing.' }

# Authentication is handled by Git Credential Manager, never a token in source.
$env:GIT_TERMINAL_PROMPT = '0'
$env:GCM_INTERACTIVE = 'never'
function Git-Checked {
    param([string[]]$GitArguments)
    & git -C $RepoCheckout @GitArguments
    if ($LASTEXITCODE -ne 0) { throw "Git command failed: $($GitArguments[0]). Resolve the reported error before publishing." }
}
if (-not (Test-Path -LiteralPath $RepoCheckout)) {
    New-Item -ItemType Directory -Force (Split-Path $RepoCheckout -Parent) | Out-Null
    & git clone -- $repository $RepoCheckout
    if ($LASTEXITCODE -ne 0) { throw 'Could not clone the Android repository.' }
}
$actualRoot = (Git-Checked -GitArguments @('rev-parse', '--show-toplevel') | Out-String).Trim()
if ([IO.Path]::GetFullPath($actualRoot) -ne $RepoCheckout) { throw 'The publish path must be the root of its own Git checkout.' }
$remote = (Git-Checked -GitArguments @('remote', 'get-url', 'origin') | Out-String).Trim()
if ($remote -ne $repository) { throw "Unexpected origin. Expected $repository" }
$branch = (Git-Checked -GitArguments @('branch', '--show-current') | Out-String).Trim()
if ($branch -ne 'main') { throw 'The publishing checkout must be on main.' }
$dirty = Git-Checked -GitArguments @('status', '--porcelain')
if ($dirty) { throw 'Publishing checkout has uncommitted files. Inspect and resolve them before retrying; nothing has been discarded.' }
Git-Checked -GitArguments @('fetch', 'origin', 'main')
$ahead = (Git-Checked -GitArguments @('rev-list', '--count', 'origin/main..HEAD') | Out-String).Trim()
if ([int]$ahead -gt 0) { throw "A local publishing commit is waiting. Inspect it and run git -C `"$RepoCheckout`" push origin main, then retry. Do not rebuild it." }
Git-Checked -GitArguments @('merge', '--ff-only', 'origin/main')
Git-Checked -GitArguments @('config', 'user.name', 'Xinramen')
Git-Checked -GitArguments @('config', 'user.email', '56459126+Xinramen@users.noreply.github.com')
Git-Checked -GitArguments @('push', '--dry-run', 'origin', 'HEAD:main')

$published = Get-Content -LiteralPath (Join-Path $RepoCheckout 'update.json') -Raw | ConvertFrom-Json
$buildFile = Join-Path $androidRoot 'app/build.gradle'
$buildText = Get-Content -LiteralPath $buildFile -Raw
$localCode = [int][regex]::Match($buildText, 'versionCode\s+(\d+)').Groups[1].Value
$localVersion = [version][regex]::Match($buildText, "versionName\s+'([^']+)'").Groups[1].Value
$remoteVersion = [version]$published.versionName
$nextCode = [Math]::Max($localCode, [int]$published.versionCode) + 1
$nextVersion = if ($localVersion -gt $remoteVersion) { $localVersion.ToString() } else { '{0}.{1}.{2}' -f $remoteVersion.Major, $remoteVersion.Minor, ($remoteVersion.Build + 1) }
$buildText = [regex]::Replace($buildText, 'versionCode\s+\d+', "versionCode $nextCode")
$buildText = [regex]::Replace($buildText, "versionName\s+'[^']+'", "versionName '$nextVersion'")
[IO.File]::WriteAllText($buildFile, $buildText)
Write-Output "Building Room Scan $nextVersion (version code $nextCode)"
& (Join-Path $androidRoot 'build-apk.ps1') -JavaHome $JavaHome -AndroidSdk $AndroidSdk -Gradle $Gradle -GradleUserHome $GradleUserHome

$apk = Join-Path $androidRoot 'app/build/outputs/apk/debug/app-debug.apk'
$signerTool = Join-Path $AndroidSdk 'build-tools/35.0.0/apksigner.bat'
$signerOutput = & $signerTool verify --print-certs $apk
if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed.' }
$expectedCertificate = (Get-Content -LiteralPath (Join-Path $androidRoot 'signing-cert.sha256') -Raw).Trim()
if (-not (($signerOutput | Out-String).Contains("certificate SHA-256 digest: $expectedCertificate"))) { throw 'Built APK has the wrong signing certificate.' }
$oldNotes = $env:ROOM_SCAN_RELEASE_NOTES
try {
    $env:ROOM_SCAN_RELEASE_NOTES = $Notes
    & node (Join-Path $PSScriptRoot 'package-update.mjs')
    if ($LASTEXITCODE -ne 0) { throw 'Release packaging failed.' }
} finally { $env:ROOM_SCAN_RELEASE_NOTES = $oldNotes }

# Replace only a clean, committed source mirror inside the verified checkout.
# Never remove the source workspace or any Git metadata.
$targetAndroid = [IO.Path]::GetFullPath((Join-Path $RepoCheckout 'android'))
if ($targetAndroid -ne "$RepoCheckout$([IO.Path]::DirectorySeparatorChar)android" -or $targetAndroid -eq $androidRoot) { throw 'Unsafe Android mirror destination.' }
if (Test-Path -LiteralPath $targetAndroid) { Remove-Item -LiteralPath $targetAndroid -Recurse -Force }
function Copy-Source {
    param([string]$Source, [string]$Destination)
    New-Item -ItemType Directory -Force $Destination | Out-Null
    foreach ($item in Get-ChildItem -LiteralPath $Source -Force) {
        if ($item.PSIsContainer) {
            if ($item.Name -notin @('.gradle', 'build', '__pycache__', '.git')) { Copy-Source -Source $item.FullName -Destination (Join-Path $Destination $item.Name) }
        } elseif ($item.Name -ne 'local.properties' -and $item.Extension -notin @('.keystore', '.jks', '.pem')) {
            Copy-Item -LiteralPath $item.FullName -Destination (Join-Path $Destination $item.Name)
        }
    }
}
Copy-Source -Source $androidRoot -Destination $targetAndroid
$staging = Join-Path $workspace 'outputs/android/github-upload'
$manifest = Get-Content -LiteralPath (Join-Path $staging 'update.json') -Raw | ConvertFrom-Json
$apkName = [IO.Path]::GetFileName(([uri]$manifest.apkUrl).AbsolutePath)
$releaseFiles = @('README.md', 'BUILD-FLOW.md', 'VALIDATION.md', 'FOUR-PHOTO-GUIDE.md', 'room-scan-source.zip', 'update.json', $apkName)
foreach ($name in $releaseFiles) { Copy-Item -LiteralPath (Join-Path $staging $name) -Destination (Join-Path $RepoCheckout $name) }
Git-Checked -GitArguments (@('add', '--', 'android') + $releaseFiles)
$staged = Git-Checked -GitArguments @('diff', '--cached', '--name-only')
if ($staged | Where-Object { $_ -match '(\.keystore$|\.jks$|\.pem$|(^|/)\.gradle/|(^|/)local\.properties$)' }) { throw 'Refusing to commit private signing or machine configuration files.' }
Git-Checked -GitArguments @('commit', '-m', "Publish Android $nextVersion with in-app update metadata")
Git-Checked -GitArguments @('push', 'origin', 'HEAD:main')

$publicManifest = Invoke-RestMethod -Uri "https://raw.githubusercontent.com/Xinramen/room-scan-android/main/update.json?release=$nextCode" -Headers @{'Cache-Control'='no-cache'}
if ($publicManifest.versionCode -ne $nextCode -or $publicManifest.sha256 -ne $manifest.sha256) { throw 'Push succeeded, but GitHub raw metadata has not refreshed yet. Verify update.json before retrying; do not rebuild immediately.' }
$verifyFile = Join-Path $workspace 'work/android-tools/published-verification.apk'
New-Item -ItemType Directory -Force (Split-Path $verifyFile -Parent) | Out-Null
Invoke-WebRequest -Uri $publicManifest.apkUrl -OutFile $verifyFile
if ((Get-FileHash -LiteralPath $verifyFile -Algorithm SHA256).Hash.ToLowerInvariant() -ne $manifest.sha256) { throw 'Published APK checksum verification failed.' }
Write-Output "Published and verified $nextVersion. Open Room Scan on the phone and tap Check for updates."
