param(
    [switch]$TestOnly,
    [switch]$VoicePreview,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Kotlin = $env:KOTLIN_HOME,
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$BuildTools = "35.0.1"
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed ($LASTEXITCODE)" }
}

if (!$Jdk -or !$Kotlin) { throw 'Provide -Jdk and -Kotlin or set JAVA_HOME and KOTLIN_HOME.' }
$java = Join-Path $Jdk 'bin\java.exe'
$compiler = Join-Path $Kotlin 'lib\*'
$stdlib = Join-Path $Kotlin 'lib\kotlin-stdlib.jar'
function Compile-Kotlin([string[]]$Sources, [string]$OutputFile, [string]$Libraries) {
    Invoke-Checked $java (@('-cp', $compiler, 'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler',
        '-no-stdlib', '-no-reflect', '-jvm-target', '1.8', '-classpath', $Libraries,
        '-d', $OutputFile) + $Sources)
}

Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force -Path build | Out-Null
    $main = 'app/src/main/kotlin/dev/local/packlist'
    $tests = 'app/src/test/kotlin/dev/local/packlist'
    Compile-Kotlin @("$main/Session.kt", "$main/Itinerary.kt", "$main/Handoff.kt", "$main/LocalCommands.kt", $tests) 'build/tests.jar' $stdlib
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.SessionTestKt')
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.PlannerTestKt')
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.VoiceTestKt')
    if ($TestOnly) { return }

    if (!$Sdk) { throw 'Provide -Sdk or set ANDROID_HOME.' }
    $tools = Join-Path $Sdk "build-tools\$BuildTools"
    $android = Join-Path $Sdk 'platforms\android-35\android.jar'
    $aapt = Join-Path $tools 'aapt2.exe'
    $sources = @($main)
    $manifestPath = 'app/src/main/AndroidManifest.xml'
    $apk = 'build/packlist-unsigned.apk'
    if ($VoicePreview) {
        $sources += 'app/src/voice/kotlin'
        $apk = 'build/voice-preview-unsigned.apk'
        $voice = (Get-Content -Raw -LiteralPath $manifestPath).Replace('<queries>', @'
<uses-permission android:name="android.permission.RECORD_AUDIO" />
    <queries>
        <intent><action android:name="android.speech.RecognitionService" /></intent>
'@).Replace('</application>', '<activity android:name=".VoiceActivity" android:exported="false" /></application>')
        $manifestPath = 'build/AndroidManifest.xml'
        Set-Content -LiteralPath $manifestPath -Value $voice -Encoding utf8
    }
    Compile-Kotlin $sources 'build/app.jar' "$stdlib;$android"
    Invoke-Checked $aapt @('link', '-I', $android, '--manifest', $manifestPath,
        '-o', 'build/base.apk')
    Invoke-Checked $java @('-cp', "$tools\lib\d8.jar", 'com.android.tools.r8.D8',
        '--min-api', '34', '--lib', $android, '--output', 'build/code.zip', 'build/app.jar', $stdlib)
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory((Resolve-Path 'build/code.zip').Path,
        (Resolve-Path 'build').Path, $true)
    Invoke-Checked (Join-Path $Jdk 'bin\jar.exe') @('uf', 'build/base.apk', '-C', 'build', 'classes.dex')
    Invoke-Checked "$tools\zipalign.exe" @('-f', '4', 'build/base.apk', $apk)
    Invoke-Checked "$tools\zipalign.exe" @('-c', '4', $apk)
    $permissions = @(Invoke-Checked $aapt @('dump', 'permissions', $apk))
    $extra = [int]$VoicePreview.IsPresent
    if (@($permissions -match 'uses-permission').Count -ne $extra -or
        ($VoicePreview -and !($permissions -match 'android\.permission\.RECORD_AUDIO'))) {
        throw 'Unexpected permission list.'
    }
    $tree = Invoke-Checked $aapt @('dump', 'xmltree', $apk, '--file', 'AndroidManifest.xml')
    $visible = @('com.google.android.apps.maps', 'com.google.android.calendar', 'com.samsung.android.calendar')
    if (@($tree -match 'E: package ').Count -ne $visible.Count -or
        ($tree -match 'E: (provider|service|receiver|activity-alias) ') -or
        @($tree -match 'E: uses-permission').Count -ne $extra -or
        @($tree -match 'E: intent ').Count -ne $extra -or
        @($tree -match 'E: activity ').Count -ne (2 + $extra) -or
        @($tree -match 'android:name.*="android\.speech\.RecognitionService"').Count -ne $extra -or
        @($tree -match 'android:exported.*=true').Count -ne 1) {
        throw 'Unexpected component, permission or visibility declaration.'
    }
    foreach ($package in $visible) {
        if (!($tree -match ('android:name.*="' + [regex]::Escape($package) + '"'))) {
            throw "Missing package declaration for $package"
        }
    }
    $archive = [IO.Compression.ZipFile]::OpenRead((Resolve-Path $apk).Path)
    try {
        $dex = $archive.GetEntry('classes.dex').Open()
        try {
            if ((Get-FileHash -InputStream $dex).Hash -ne (Get-FileHash build/classes.dex).Hash) {
                throw 'Packaged DEX does not match D8 output.'
            }
        } finally { $dex.Dispose() }
    } finally { $archive.Dispose() }
    $manifest = Invoke-Checked $aapt @('dump', 'badging', $apk)
    if (!($manifest -match "^targetSdkVersion:'36'") -or
        !($manifest -match "^launchable-activity: name='dev\.local\.packlist\.PlannerActivity'")) {
        throw 'Unexpected target SDK or launcher.'
    }
    $manifest
    Write-Output "Verified $apk (unsigned, $extra requested permissions)"
} finally {
    Pop-Location
}
