param(
    [switch]$TestOnly,
    [switch]$VoicePreview,
    [switch]$AgentPreview,
    [switch]$Assistant,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Kotlin = $env:KOTLIN_HOME,
    [string]$Sdk = $env:ANDROID_HOME,
    [ValidateSet(35, 36)][int]$CompileSdk = 36,
    [string]$BuildTools = "36.0.0"
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (($VoicePreview -and $AgentPreview) -or ($Assistant -and ($VoicePreview -or $AgentPreview))) {
    throw 'Choose one variant only.'
}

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
    $core = @("$main/AppCatalog.kt", "$main/Session.kt", "$main/GrantWindow.kt", "$main/Itinerary.kt", "$main/Handoff.kt",
        "$main/TimeBudget.kt", "$main/LocalCommands.kt")
    $agent = 'app/src/agent/kotlin/dev/local/packlist/agent'
    Compile-Kotlin ($core + $tests + "$agent/AgentSession.kt") 'build/tests.jar' $stdlib
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.SessionTestKt')
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.PlannerTestKt')
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.VoiceTestKt')
    Invoke-Checked $java @('-cp', "build/tests.jar;$stdlib", 'dev.local.packlist.agent.AgentSessionTestKt')
    # Compile the same guards against the assistant's isolated package identity.
    $assistantRoot = 'app/src/assistant/kotlin/dev/local'
    $assistantCore = @("$main/Session.kt", "$main/GrantWindow.kt", "$assistantRoot/packlist/Owner.kt", "$assistantRoot/assistant/core")
    Compile-Kotlin ($assistantCore + 'app/src/assistantTest/kotlin') 'build/assistant-tests.jar' $stdlib
    Invoke-Checked $java @('-cp', "build/assistant-tests.jar;$stdlib", 'dev.local.assistant.TaskSessionTestKt')
    if ($TestOnly) { return }

    if (!$Sdk) { throw 'Provide -Sdk or set ANDROID_HOME.' }
    $tools = Join-Path $Sdk "build-tools\$BuildTools"
    $android = Join-Path $Sdk "platforms\android-$CompileSdk\android.jar"
    if (!(Test-Path -LiteralPath $android)) { throw "Missing SDK Platform $CompileSdk. No download attempted." }
    $aapt = Join-Path $tools 'aapt2.exe'
    $sources = @($main)
    $manifestPath = 'app/src/main/AndroidManifest.xml'
    $apk = 'build/packlist-unsigned.apk'
    $launcher = 'dev.local.packlist.PlannerActivity'
    if ($Assistant) {
        $sources = @("$main/Session.kt", "$main/GrantWindow.kt", "$main/BackStop.kt",
            "$main/GuardedActivity.kt", 'app/src/assistant/kotlin')
        $apk = 'build/assistant-unsigned.apk'
        $manifestPath = 'app/src/assistant/AndroidManifest.xml'
        $launcher = 'dev.local.assistant.AssistantActivity'
    }
    if ($AgentPreview) {
        $sources = @("$main/Session.kt", "$main/GrantWindow.kt", "$main/BackStop.kt",
            "$main/GuardedActivity.kt", 'app/src/agent/kotlin')
        $apk = 'build/agent-preview-unsigned.apk'
        $manifestPath = 'app/src/agent/AndroidManifest.xml'
        $launcher = 'dev.local.packlist.agent.PreviewLauncher'
    }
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
    $platformClasses = "build/app.jar;$stdlib;$android"
    $platform = 'app/src/platformTest/kotlin/dev/local/packlist'
    $checks = @("$platform/BackStopTest.kt")
    if ($AgentPreview) { $checks += "$platform/ReadBackFrameTest.kt" }
    elseif (!$Assistant) { $checks += "$platform/ConnectionChecksTest.kt" }
    Compile-Kotlin $checks 'build/platform-tests.jar' $platformClasses
    Invoke-Checked $java @('-cp', "build/platform-tests.jar;$platformClasses", 'dev.local.packlist.BackStopTestKt')
    if ($AgentPreview) {
        Invoke-Checked $java @('-cp', "build/platform-tests.jar;$platformClasses", 'dev.local.packlist.agent.ReadBackFrameTestKt')
    } elseif (!$Assistant) {
        Invoke-Checked $java @('-cp', "build/platform-tests.jar;$platformClasses", 'dev.local.packlist.ConnectionChecksTestKt', "$CompileSdk")
    }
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
    $tree = Invoke-Checked $aapt @('dump', 'xmltree', $apk, '--file', 'AndroidManifest.xml')
    & .\tools\check-manifest.ps1 -Tree $tree -Voice:$VoicePreview -Agent:$AgentPreview -Assistant:$Assistant -CompileSdk $CompileSdk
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
                if ($Assistant) {
                    foreach ($class in 'AssistantActivity','ReviewActivity','core/TaskSession','core/LocalPlanner') {
                        if (!$content.Contains("Ldev/local/assistant/$class;")) { throw "Missing $class" }
                    }
                    if ($content -match 'Ldev/local/packlist/(PlannerActivity|VoiceActivity|MainActivity|IntentGateway|Handoff|Destination);|com\.google\.android\.|com\.samsung\.android\.|Landroid/(speech/|media/projection/|accessibilityservice/)') {
                        throw 'Unexpected integration in offline assistant.'
                    }
                } elseif ($content -match 'dev[./]local[./]assistant[./]') {
                    throw 'Assistant code leaked into another variant.'
                }
                if ($AgentPreview) {
                    foreach ($class in 'AgentPreviewActivity','PreviewLauncher','SessionController','ReadBackFrame') {
                        if (!$content.Contains("Ldev/local/packlist/agent/$class;")) { throw "Missing $class" }
                    }
                    if ($content -match 'Ldev/local/packlist/(PlannerActivity|VoiceActivity|MainActivity|IntentGateway|Handoff|Destination);|com\.google\.android\.|com\.samsung\.android\.') {
                        throw 'Unexpected app integration in Agent Preview.'
                    }
                } elseif ($content -match 'dev[./]local[./]packlist[./]agent[./]') {
                    throw 'Agent Preview code leaked into another variant.'
                }
                if ([Text.Encoding]::ASCII.GetString($memory.ToArray()) -match 'dev[./]local[./]dayplan[./](sender|receiver)') {
                    throw 'Isolated fixture leaked into the ordinary build.'
                }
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
