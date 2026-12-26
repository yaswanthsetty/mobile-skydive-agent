param(
    [switch]$TestOnly,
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
    Compile-Kotlin @("$main/Session.kt", "$main/Itinerary.kt", "$main/Handoff.kt", $tests) 'build/tests.jar' $stdlib
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.SessionTestKt')
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.PlannerTestKt')
    if ($TestOnly) { return }

    if (!$Sdk) { throw 'Provide -Sdk or set ANDROID_HOME.' }
    $tools = Join-Path $Sdk "build-tools\$BuildTools"
    $android = Join-Path $Sdk 'platforms\android-35\android.jar'
    $aapt = Join-Path $tools 'aapt2.exe'
    Compile-Kotlin @($main) 'build/app.jar' "$stdlib;$android"
    Invoke-Checked $aapt @('link', '-I', $android, '--manifest', 'app/src/main/AndroidManifest.xml',
        '-o', 'build/base.apk')
    Invoke-Checked $java @('-cp', "$tools\lib\d8.jar", 'com.android.tools.r8.D8',
        '--min-api', '34', '--lib', $android, '--output', 'build/code.zip', 'build/app.jar', $stdlib)
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory((Resolve-Path 'build/code.zip').Path,
        (Resolve-Path 'build').Path, $true)
    Invoke-Checked (Join-Path $Jdk 'bin\jar.exe') @('uf', 'build/base.apk', '-C', 'build', 'classes.dex')
    $apk = 'build/packlist-unsigned.apk'
    Invoke-Checked "$tools\zipalign.exe" @('-f', '4', 'build/base.apk', $apk)
    Invoke-Checked "$tools\zipalign.exe" @('-c', '4', $apk)
    $permissions = Invoke-Checked $aapt @('dump', 'permissions', $apk)
    if ($permissions -match 'uses-permission') { throw 'Dayplan must not request permissions.' }
    $tree = Invoke-Checked $aapt @('dump', 'xmltree', $apk, '--file', 'AndroidManifest.xml')
    $visible = @('com.google.android.apps.maps', 'com.google.android.calendar', 'com.samsung.android.calendar')
    if (@($tree -match 'E: package ').Count -ne $visible.Count -or
        ($tree -match 'E: (intent|provider|service|receiver|activity-alias|uses-permission) ') -or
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
    Write-Output "Verified $apk (unsigned, no requested permissions)"
} finally {
    Pop-Location
}
