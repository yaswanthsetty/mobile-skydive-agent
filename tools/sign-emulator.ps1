# Only signs local emulator copies. Does not start a device or install anything.
param([string]$Jdk = $env:JAVA_HOME, [string]$Sdk = $env:ANDROID_HOME, [switch]$AgentPreview,
    [switch]$Assistant)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (!$Jdk -or !$Sdk) { throw 'Specify -Jdk and -Sdk.' }
if ($Assistant -and $AgentPreview) { throw 'Choose one test variant.' }
$signer = Join-Path $Sdk 'build-tools\36.0.0\lib\apksigner.jar'
$output = Join-Path $PSScriptRoot '..\build\emulator-check'
New-Item -ItemType Directory -Path $output -Force | Out-Null
$store = Join-Path $output 'disposable.p12'
if ($Assistant) { $store = Join-Path $output 'assistant-disposable.p12' }
# Disposable test identity. Never sign a release with this key.
$env:DAYPLAN_TEST_STORE_PASS = 'android'
try {
    if (!(Test-Path -LiteralPath $store)) {
        $params = @('-genkeypair', '-alias', 'emulator', '-keystore', $store,
            '-storepass:env', 'DAYPLAN_TEST_STORE_PASS', '-keypass:env', 'DAYPLAN_TEST_STORE_PASS',
            '-storetype', 'PKCS12', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '30',
            '-dname', 'CN=Dayplan Emulator Only')
        & "$Jdk\bin\keytool.exe" @params
        if ($LASTEXITCODE) { throw 'Could not create the emulator signing key.' }
    }
    $variants = if ($Assistant) { @('assistant') } elseif ($AgentPreview) { @('agent-preview') } else { @('packlist','voice-preview') }
    foreach ($name in $variants) {
        $source = Join-Path $PSScriptRoot "..\build\$name-unsigned.apk"
        $target = Join-Path $output "$name-emulator.apk"
        $params = @('-jar', $signer, 'sign', '--ks', $store, '--ks-key-alias', 'emulator',
            '--ks-pass', 'env:DAYPLAN_TEST_STORE_PASS', '--out', $target, $source)
        & "$Jdk\bin\java.exe" @params
        if ($LASTEXITCODE) { throw "Signing failed for $name" }
        & "$Jdk\bin\java.exe" -jar $signer verify --verbose $target
        if ($LASTEXITCODE) { throw "Signature verification failed for $name" }
        Write-Output "Verified $name emulator APK."
    }
} finally {
    $env:DAYPLAN_TEST_STORE_PASS = $null
}
