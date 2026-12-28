# Build a test-only APK signed with the disposable identity from sign-emulator.ps1.
# This is a separate build. Nothing here installs an APK or connects to a device.
param([string]$Jdk = $env:JAVA_HOME, [string]$Sdk = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (!$Jdk -or !$Sdk) { throw 'Specify the installed JDK and Android SDK.' }
$tools = Join-Path $Sdk 'build-tools\36.0.0'
$android = Join-Path $Sdk 'platforms\android-36\android.jar'
$java = Join-Path $Jdk 'bin\java.exe'
$signer = Join-Path $tools 'lib\apksigner.jar'
$source = Join-Path $PSScriptRoot '..\app\src\androidTest'
$output = Join-Path $PSScriptRoot '..\build\mobile-check'
$store = Join-Path $output 'disposable.p12'
if (!(Test-Path -LiteralPath $store)) { throw 'Run sign-emulator.ps1 first.' }
$apk = Join-Path $output 'safety-tests.apk'
$work = Join-Path $output ('test-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path "$work\classes" | Out-Null

function Invoke-TestBuildTool([string]$Tool, [string[]]$Params) {
    & $Tool @Params
    if ($LASTEXITCODE) { throw "Test build failed with $Tool" }
}

Invoke-TestBuildTool "$Jdk\bin\javac.exe" @('--release', '11', '-classpath', $android,
    '-d', "$work\classes", "$source\java\dev\local\mobileagent\test\SafetyChecks.java")
Invoke-TestBuildTool "$Jdk\bin\jar.exe" @('cf', "$work\tests.jar", '-C', "$work\classes", '.')
Invoke-TestBuildTool $java @('-cp', "$tools\lib\d8.jar", 'com.android.tools.r8.D8',
    '--min-api', '34', '--lib', $android, '--output', $work, "$work\tests.jar")
Invoke-TestBuildTool "$tools\aapt2.exe" @('link', '-I', $android, '--manifest',
    "$source\AndroidManifest.xml", '-o', "$work\test.apk")
Invoke-TestBuildTool "$Jdk\bin\jar.exe" @('uf', "$work\test.apk", '-C', $work, 'classes.dex')
Invoke-TestBuildTool "$tools\zipalign.exe" @('-f', '4', "$work\test.apk", "$work\aligned.apk")
$env:MOBILE_TEST_STORE_PASS = 'android'
try {
    Invoke-TestBuildTool $java @('-jar', $signer, 'sign', '--ks', $store, '--ks-key-alias', 'emulator',
        '--ks-pass', 'env:MOBILE_TEST_STORE_PASS', '--out', $apk, "$work\aligned.apk")
} finally {
    $env:MOBILE_TEST_STORE_PASS = $null
}
Invoke-TestBuildTool $java @('-jar', $signer, 'verify', $apk)
$tree = Invoke-TestBuildTool "$tools\aapt2.exe" @('dump', 'xmltree', $apk, '--file', 'AndroidManifest.xml')
$elements = foreach ($line in $tree) { if ($line -cmatch '^\s*E:\s+(\S+)') { $Matches[1] } }
if (($elements -join '|') -cne 'manifest|uses-sdk|application|instrumentation' -or
    !($tree -cmatch 'package="dev\.local\.mobileagent\.test"') -or
    !($tree -cmatch 'android:testOnly\([^)]*\)=true$') -or
    !($tree -cmatch 'android:targetPackage\([^)]*\)="dev\.local\.mobileagent"') -or
    !($tree -cmatch 'android:name\([^)]*\)="\.SafetyChecks"')) {
    throw 'Unexpected test APK identity, target or component surface.'
}
Write-Output 'Verified test-only safety APK for dev.local.mobileagent.'
