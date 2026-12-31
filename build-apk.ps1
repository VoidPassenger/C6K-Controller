param(
    [string]$AndroidSdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }),
    [string]$Java = $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Android\Android Studio\jbr' }),
    [switch]$Release,
    [switch]$Test
)

$ErrorActionPreference = 'Stop'
$project = $PSScriptRoot
$source = Join-Path $project 'app\src\main'
$work = Join-Path $project 'build'
$tools = Join-Path $AndroidSdk 'build-tools\36.0.0'
$platform = Join-Path $AndroidSdk 'platforms\android-35\android.jar'
$javaBin = Join-Path $Java 'bin'
$config = Get-Content -Raw -LiteralPath (Join-Path $project 'app\build.gradle')
$version = [regex]::Match($config,"versionName\s+'(\d+\.\d+\.\d+)'").Groups[1].Value
$code = [regex]::Match($config,'versionCode\s+(\d+)').Groups[1].Value
if (!$version -or !$code) { throw 'Missing Android version in app/build.gradle' }
if ($Release -and $env:GITHUB_REF_TYPE -eq 'tag' -and $env:GITHUB_REF_NAME -ne "v$version") {
    throw "Tag does not match app/build.gradle. Expected v$version."
}

function Invoke-Tool([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Falha em $Program (codigo $LASTEXITCODE)." }
}

$env:JAVA_HOME = $Java
$classes = Join-Path $work 'classes'
# Compile from current sources only, including after removing a class.
if (Test-Path -LiteralPath $classes) {
    Get-ChildItem -LiteralPath $classes -Recurse -File -Filter '*.class' | Remove-Item -Force
}
$generated = Join-Path $work 'generated'
$dex = Join-Path $work 'dex'
New-Item -ItemType Directory -Force $classes,$generated,$dex | Out-Null
$compiled = Join-Path $work 'resources.zip'
$unsigned = Join-Path $work 'unsigned.apk'
$aligned = Join-Path $work 'aligned.apk'
$apk = Join-Path $project 'C6K-Controller.apk'
$manifest = Join-Path $work 'AndroidManifest.xml'
$xml = [xml](Get-Content (Join-Path $source 'AndroidManifest.xml') -Raw)
$xml.DocumentElement.SetAttribute('package', 'io.github.voidpassenger.controllerc6k')
$xml.Save($manifest)

Invoke-Tool (Join-Path $tools 'aapt2.exe') @('compile', '--dir', (Join-Path $source 'res'), '-o', $compiled)
Invoke-Tool (Join-Path $tools 'aapt2.exe') @('link', '-I', $platform, '--manifest',
    $manifest, '--java', $generated, '--min-sdk-version', '28',
    '--target-sdk-version', '35', '--version-code', $code, '--version-name', $version,
    '-o', $unsigned, $compiled)

$files = @(Get-ChildItem (Join-Path $source 'java'),$generated -Recurse -File -Filter '*.java' |
    ForEach-Object { $_.FullName })
Invoke-Tool (Join-Path $javaBin 'javac.exe') (@('-encoding', 'UTF-8', '--release', '17',
    '-classpath', $platform, '-d', $classes) + $files)
$compiledClasses = @(Get-ChildItem $classes -Recurse -File -Filter '*.class' | ForEach-Object { $_.FullName })
if ($Test) {
    $testDir = Join-Path $work 'tests'
    New-Item -ItemType Directory -Force -Path $testDir | Out-Null
    $cp = "$classes;$platform;$testDir"
    Invoke-Tool (Join-Path $javaBin 'javac.exe') @('-encoding', 'UTF-8', '--release', '17',
        '-classpath', $cp, '-d', $testDir, (Join-Path $project 'tests\RemoteLayoutTest.java'),
        (Join-Path $project 'tests\TvProtocolTest.java'),
        (Join-Path $project 'tests\TranslationsTest.java'))
    Invoke-Tool (Join-Path $javaBin 'java.exe') @('-cp', $cp, 'io.github.voidpassenger.controllerc6k.TvProtocolTest')
    Invoke-Tool (Join-Path $javaBin 'java.exe') @('-cp', $cp, 'io.github.voidpassenger.controllerc6k.RemoteLayoutTest')
    Invoke-Tool (Join-Path $javaBin 'java.exe') @('-cp', $cp, 'io.github.voidpassenger.controllerc6k.TranslationsTest', (Join-Path $source 'res'))
}
Invoke-Tool (Join-Path $javaBin 'java.exe') (@('-cp', (Join-Path $tools 'lib\d8.jar'), 'com.android.tools.r8.D8',
    '--lib', $platform, '--min-api', '28', '--output', $dex) + $compiledClasses)

Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::Open($unsigned, 'Update')
try {
    Get-ChildItem $dex -File -Filter 'classes*.dex' | ForEach-Object {
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $_.FullName, $_.Name) | Out-Null
    }
} finally { $archive.Dispose() }

$stamp = Join-Path $work 'debug.jks'
$signing = @('--ks-pass', 'pass:android', '--ks-key-alias', 'androiddebugkey')
if ($Release) {
    if (!$env:C6K_KEYSTORE -or !$env:C6K_STORE_PASSWORD -or !$env:C6K_KEY_PASSWORD -or !$env:C6K_KEY_ALIAS) {
        throw 'Missing release signing configuration. See docs/BUILD.md.'
    }
    $stamp = (Resolve-Path -LiteralPath $env:C6K_KEYSTORE).Path
    $signing = @('--ks-pass', 'env:C6K_STORE_PASSWORD', '--key-pass', 'env:C6K_KEY_PASSWORD', '--ks-key-alias', $env:C6K_KEY_ALIAS)
    $apk = Join-Path $work "C6K-Controller-$version.apk"
} elseif (-not (Test-Path -LiteralPath $stamp)) {
    Invoke-Tool (Join-Path $javaBin 'keytool.exe') @('-genkeypair', '-keystore', $stamp, '-storepass', 'android',
        '-keypass', 'android', '-alias', 'androiddebugkey', '-keyalg', 'RSA', '-keysize', '2048',
        '-validity', '10000', '-dname', 'CN=C6K Controller Debug, O=Android, C=BR')
}
Invoke-Tool (Join-Path $tools 'zipalign.exe') @('-f', '4', $unsigned, $aligned)
Invoke-Tool (Join-Path $javaBin 'java.exe') (@('-jar', (Join-Path $tools 'lib\apksigner.jar'),
    'sign', '--ks', $stamp) + $signing + @('--out', $apk, $aligned))
Invoke-Tool (Join-Path $javaBin 'java.exe') @('-jar', (Join-Path $tools 'lib\apksigner.jar'), 'verify', '--verbose', $apk)
$hash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
$name = Split-Path -Leaf $apk
$out = Join-Path $work $(if ($Release) { 'release' } else { 'preview' })
New-Item -ItemType Directory -Force -Path $out | Out-Null
Copy-Item -LiteralPath $apk -Destination (Join-Path $out $name)
[IO.File]::WriteAllText((Join-Path $out 'SHA256SUMS'), "$hash  $name`n", [Text.Encoding]::ASCII)
$notes = Get-Content -LiteralPath (Join-Path $project 'docs\RELEASE.md') -Raw -Encoding UTF8
$notes = $notes.Replace('{{version}}', $version).Replace('{{apk}}', $name).Replace('{{hash}}', $hash)
[IO.File]::WriteAllText((Join-Path $out 'release-notes.md'), $notes, [Text.UTF8Encoding]::new($false))
Write-Output $apk
