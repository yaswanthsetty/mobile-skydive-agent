# Offline build only. A separate test-only sender and receiver share the disposable emulator key.
param([string]$Jdk = $env:JAVA_HOME, [string]$Sdk = $env:ANDROID_HOME, [string]$Kotlin = $env:KOTLIN_HOME,
    [switch]$ReceiverOnly, [switch]$VerifyExisting)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (!$Jdk -or !$Sdk -or !$Kotlin) { throw 'Specify the installed JDK, Android SDK and Kotlin compiler.' }
$tools = Join-Path $Sdk 'build-tools\36.0.0'
$android = Join-Path $Sdk 'platforms\android-36\android.jar'
$java = Join-Path $Jdk 'bin\java.exe'
$stdlib = Join-Path $Kotlin 'lib\kotlin-stdlib.jar'
$signer = Join-Path $tools 'lib\apksigner.jar'
$output = Join-Path $PSScriptRoot '..\build\emulator-check'
$store = Join-Path $output 'disposable.p12'
if (!(Test-Path -LiteralPath $store)) { throw 'Use sign-emulator.ps1 first.' }
$work = Join-Path $output ('pair-' + [guid]::NewGuid().ToString('N'))
$source = Join-Path $PSScriptRoot '..\app\src\fixture'
$main = Join-Path $PSScriptRoot '..\app\src\main\kotlin\dev\local\packlist'
$prefix = 'dev.local.dayplan'
$permission = "$prefix.receiver.permission.DRAFT"

function Invoke-FixtureTool([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE) { throw "Fixture build failed with $Program" }
}

function Assert-FixtureSurface([string]$Role, [string[]]$tree) {
    $elements = foreach ($line in $tree) { if ($line -cmatch '^\s*E:\s+(\S+)') { $Matches[1] } }
    $expected = if ($Role -eq 'sender') {
        'manifest|uses-sdk|uses-permission|queries|package|application|activity|activity|intent-filter|action|category'
    } else { 'manifest|uses-sdk|permission|queries|package|application|activity|activity' }
    $names = foreach ($line in $tree) { if ($line -cmatch 'android:name\([^)]+\)="([^"]+)"') { $Matches[1] } }
    $allowed = if ($Role -eq 'sender') {
        "$permission|$prefix.receiver|dev.local.packlist.MainActivity|dev.local.packlist.PlannerActivity|android.intent.action.MAIN|android.intent.category.LAUNCHER"
    } else { "$permission|$prefix.sender|.DraftActivity|.SafetyDialog" }
    $controls = foreach ($line in $tree) {
        if ($line -cmatch 'android:permission\([^)]+\)="([^"]+)"') { $Matches[1] }
        if ($line -cmatch 'android:exported\([^)]+\)=(true|false)$') { $Matches[1] }
    }
    $expectedControls = if ($Role -eq 'sender') { 'false|true' } else { "$permission|true|android.permission.DUMP|true" }
    if (($elements -join '|') -cne $expected -or ($names -join '|') -cne $allowed -or
        !($tree -cmatch ('A: package="' + [regex]::Escape("$prefix.$Role") + '"')) -or
        !($tree -cmatch 'android:minSdkVersion\([^)]+\)=34$') -or
        !($tree -cmatch 'android:targetSdkVersion\([^)]+\)=36$') -or
        !($tree -cmatch 'android:testOnly\([^)]+\)=true$') -or
        !($tree -cmatch 'android:allowBackup\([^)]+\)=false$') -or
        !($tree -cmatch 'android:usesCleartextTraffic\([^)]+\)=false$') -or
        ($controls -join '|') -cne $expectedControls) {
        throw "Unexpected $Role package surface"
    }
    if ($Role -eq 'receiver' -and
        (!($tree -cmatch 'android:protectionLevel\([^)]+\)=0x0*2$') -or
         !($tree -cmatch ('android:permission\([^)]+\)="' + [regex]::Escape($permission) + '"')))) {
        throw 'Missing signature protection'
    }
}

function Assert-FixtureManifest([string]$Role, [string]$Apk) {
    $tree = Invoke-FixtureTool "$tools\aapt2.exe" @('dump','xmltree',$Apk,'--file','AndroidManifest.xml')
    Assert-FixtureSurface $Role $tree
    # Alter the compiled description in memory. No altered APK is written.
    $mutations = [ordered]@{
        'android:testOnly' = 'android:other'
        'android:allowBackup' = 'android:other'
        'android:usesCleartextTraffic' = 'android:other'
        'android:targetSdkVersion' = 'android:other'
        'android:minSdkVersion' = 'android:other'
        'android:exported' = 'android:other'
        'E: queries' = 'E: uses-permission'
        'permission.DRAFT' = 'permission.OTHER'
    }
    if ($Role -eq 'receiver') {
        $mutations['android:protectionLevel'] = 'android:other'
        $mutations['android.permission.DUMP'] = 'android.permission.OTHER'
        $mutations['.SafetyDialog'] = '.Other'
        $mutations['.DraftActivity'] = '.Other'
    }
    foreach ($key in $mutations.Keys) {
        $changed = foreach ($line in $tree) { $line.Replace($key, $mutations[$key]) }
        try {
            Assert-FixtureSurface $Role $changed
        } catch {
            if ($_.Exception.Message -in @("Unexpected $Role package surface", 'Missing signature protection')) {
                continue
            }
            throw
        }
        throw "Fixture guard missed $Role change to $key"
    }
    Write-Output "PASS $Role manifest and $($mutations.Count) negative checks"
}

if ($VerifyExisting) {
    if ($ReceiverOnly) { throw 'Use one build mode at a time.' }
    foreach ($role in 'sender','receiver') {
        $apk = "$output\fixture-$role.apk"
        Invoke-FixtureTool $java @('-jar',$signer,'verify',$apk)
        Assert-FixtureManifest $role $apk
    }
    return
}

function New-FixtureApk([string]$Role, [string[]]$Inputs) {
    $dir = Join-Path $work $Role
    New-Item -ItemType Directory -Path $dir | Out-Null
    Invoke-FixtureTool $java (@('-cp', "$tools\lib\d8.jar", 'com.android.tools.r8.D8',
        '--min-api', '34', '--lib', $android, '--output', $dir) + $Inputs)
    $dex = [Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes("$dir\classes.dex"))
    if ($dex -match 'com\.google\.android\.(calendar|apps\.maps)|com\.samsung\.android\.calendar|com\.android\.vending') {
        throw "Ordinary destination or resolver in $Role"
    }
    Invoke-FixtureTool "$tools\aapt2.exe" @('link','-I',$android,'--manifest',
        "$source\$Role\AndroidManifest.xml",'-o',"$dir\base.apk")
    Invoke-FixtureTool "$Jdk\bin\jar.exe" @('uf',"$dir\base.apk",'-C',$dir,'classes.dex')
    Invoke-FixtureTool "$tools\zipalign.exe" @('4',"$dir\base.apk","$dir\aligned.apk")
    $apk = "$dir\$Role.apk"
    $env:DAYPLAN_TEST_STORE_PASS = 'android'
    try {
        Invoke-FixtureTool $java @('-jar',$signer,'sign','--ks',$store,'--ks-key-alias','emulator',
            '--ks-pass','env:DAYPLAN_TEST_STORE_PASS','--out',$apk,"$dir\aligned.apk")
    } finally { $env:DAYPLAN_TEST_STORE_PASS = $null }
    Invoke-FixtureTool $java @('-jar',$signer,'verify',$apk)
    Invoke-FixtureTool "$tools\zipalign.exe" @('-c','4',$apk)
    Assert-FixtureManifest $Role $apk
}

New-Item -ItemType Directory -Path "$work\classes","$work\tests" | Out-Null
Invoke-FixtureTool "$Jdk\bin\javac.exe" @('--release','11','-encoding','UTF-8','-classpath',$android,
    '-d',"$work\classes","$source\receiver\DraftFields.java","$source\receiver\DraftActivity.java",
    "$source\receiver\SafetyDialog.java")
Invoke-FixtureTool "$Jdk\bin\javac.exe" @('--release','11','-encoding','UTF-8','-classpath',"$work\classes",
    '-d',"$work\tests","$source\tests\DraftFieldsTest.java")
Invoke-FixtureTool $java @('-cp',"$work\classes;$work\tests",'dev.local.dayplan.receiver.DraftFieldsTest')
Invoke-FixtureTool "$Jdk\bin\jar.exe" @('cf',"$work\receiver.jar",'-C',"$work\classes",'.')
New-FixtureApk 'receiver' @("$work\receiver.jar")
if ($ReceiverOnly) {
    Copy-Item -LiteralPath "$work\receiver\receiver.apk" -Destination "$output\fixture-receiver.apk" -Force
    Write-Output 'Verified test-only receiver. Sender untouched. Nothing installed.'
    return
}

# Closed source list. No runtime destination override, string rewriting or ordinary resolver.
$shared = 'Session','GrantWindow','BackStop','GuardedActivity','Handoff','IntentGateway','Itinerary','TimeBudget',
    'MainActivity','PlannerActivity','ConnectionChecks','LocalCommands' | ForEach-Object { "$main\$_.kt" }
$compiler = @('-cp',"$Kotlin\lib\*",'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler',
    '-no-stdlib','-no-reflect','-jvm-target','1.8')
Invoke-FixtureTool $java ($compiler + @('-classpath',"$stdlib;$android",'-d',"$work\sender.jar",
    "$source\sender\FixtureCatalog.kt","$source\sender\FixturePolicy.kt") + $shared)
Invoke-FixtureTool $java ($compiler + @('-classpath',"$stdlib;$work\sender.jar",
    "-Xfriend-paths=$work\sender.jar",'-d',"$work\tests","$source\tests\SenderTest.kt"))
Invoke-FixtureTool $java @('-cp',"$work\tests;$work\sender.jar;$stdlib",'dev.local.packlist.SenderTestKt')
New-FixtureApk 'sender' @("$work\sender.jar",$stdlib)
foreach ($role in 'sender','receiver') {
    Copy-Item -LiteralPath "$work\$role\$role.apk" -Destination "$output\fixture-$role.apk" -Force
}
Write-Output 'Verified both test-only APKs. Nothing installed.'
