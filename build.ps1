param(
    [switch]$TestOnly,
    [switch]$MobileAgent,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Kotlin = $env:KOTLIN_HOME,
    [string]$Sdk = $env:ANDROID_HOME
)
if ($args.Count) { throw 'Unsupported flag. Only the mobile-agent build remains.' }
$CompileSdk = 36
$BuildTools = '36.0.0'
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
    $main = 'app/src/main/kotlin/dev/local/mobileagent'
    $tests = 'app/src/test/kotlin/dev/local/mobileagent'
    $core = 'core','actions','perception','runtime','reasoning','voice' | ForEach-Object { "$main/$_" }
    Compile-Kotlin ($core + $tests) 'build/mobile-tests.jar' $stdlib
    Invoke-Checked $java @('-cp', "build/mobile-tests.jar;$stdlib", 'dev.local.mobileagent.ControllerTestKt')
    if ($TestOnly) { return }

    if (!$Sdk) { throw 'Provide -Sdk or set ANDROID_HOME.' }
    $tools = Join-Path $Sdk "build-tools\$BuildTools"
    $android = Join-Path $Sdk "platforms\android-$CompileSdk\android.jar"
    if (!(Test-Path -LiteralPath $android)) { throw 'Missing Platform 36. No download attempted.' }
    $aapt = Join-Path $tools 'aapt2.exe'
    $apk = 'build/mobile-agent-unsigned.apk'
    $launcher = 'dev.local.mobileagent.ui.AgentActivity'
    $manifestPath = 'app/src/main/AndroidManifest.xml'
    Compile-Kotlin @($main) 'build/mobile.jar' "$stdlib;$android"
    $platformClasses = "build/mobile.jar;$stdlib;$android"
    Compile-Kotlin @('app/src/platformTest/kotlin/dev/local/mobileagent') 'build/mobile-sdk.jar' $platformClasses
    foreach ($test in 'BackStopTestKt','ReadBackFrameTestKt','SdkTestKt') {
        Invoke-Checked $java @('-cp', "build/mobile-sdk.jar;$platformClasses", "dev.local.mobileagent.ui.$test")
    }
    Invoke-Checked $aapt @('link', '-I', $android, '--manifest', $manifestPath,
        '-o', 'build/base.apk')
    Invoke-Checked $java @('-cp', "$tools\lib\d8.jar", 'com.android.tools.r8.D8',
        '--min-api', '34', '--lib', $android, '--output', 'build/code.zip', 'build/mobile.jar', $stdlib)
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory((Resolve-Path 'build/code.zip').Path,
        (Resolve-Path 'build').Path, $true)
    Invoke-Checked (Join-Path $Jdk 'bin\jar.exe') @('uf', 'build/base.apk', '-C', 'build', 'classes.dex')
    Invoke-Checked "$tools\zipalign.exe" @('-f', '4', 'build/base.apk', $apk)
    Invoke-Checked "$tools\zipalign.exe" @('-c', '4', $apk)
    $tree = Invoke-Checked $aapt @('dump', 'xmltree', $apk, '--file', 'AndroidManifest.xml')
    & .\tools\check-manifest.ps1 -Tree $tree -CompileSdk $CompileSdk
    $archive = [IO.Compression.ZipFile]::OpenRead((Resolve-Path $apk).Path)
    try {
        if (($archive.Entries.FullName -match '\.dex$') -join ',' -cne 'classes.dex') {
            throw 'Expected a single DEX file.'
        }
        $dex = $archive.GetEntry('classes.dex').Open()
        try {
            $memory = [IO.MemoryStream]::new()
            try {
                $dex.CopyTo($memory)
                $content = [Text.Encoding]::ASCII.GetString($memory.ToArray())
                & .\tools\check-dex.ps1 -Content $content
                $memory.Position = 0
                if ((Get-FileHash -InputStream $memory).Hash -ne (Get-FileHash build/classes.dex).Hash) {
                    throw 'Packaged DEX does not match D8 output.'
                }
            } finally { $memory.Dispose() }
        } finally { $dex.Dispose() }
    } finally { $archive.Dispose() }
    $manifest = Invoke-Checked $aapt @('dump', 'badging', $apk)
    if (!($manifest -match "^targetSdkVersion:'36'") -or
        !($manifest -cmatch ("^launchable-activity: name='" + [regex]::Escape($launcher) + "'"))) {
        throw 'Unexpected target SDK or launcher.'
    }
    $manifest
    Write-Output "Verified $apk (unsigned)"
} finally {
    Pop-Location
}
