param(
    [Parameter(Mandatory)][string[]]$Tree,
    [ValidateSet(35, 36)][int]$CompileSdk = 36,
    [switch]$Voice
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

# Compare the compiled component, visibility and permission surface to a closed list.
# Changing a source manifest alone must never silently expand the build's privileges.
function Assert-DayplanManifest([string[]]$Lines) {
    $expected = @('manifest', 'uses-sdk')
    if ($Voice) { $expected += 'uses-permission=android.permission.RECORD_AUDIO' }
    $expected += 'queries'
    if ($Voice) { $expected += @('intent', 'action=android.speech.RecognitionService') }
    $expected += @(
        'package=com.google.android.apps.maps',
        'package=com.google.android.calendar',
        'package=com.samsung.android.calendar',
        'application', 'activity=.MainActivity', 'exported=false',
        'activity=.PlannerActivity', 'exported=true', 'intent-filter',
        'action=android.intent.action.MAIN', 'category=android.intent.category.LAUNCHER'
    )
    if ($Voice) { $expected += @('activity=.VoiceActivity', 'exported=false') }
    $actual = @()
    foreach ($line in $Lines) {
        if ($line -cmatch '^\s*E:\s+(\S+)') { $actual += $Matches[1] }
        elseif ($line -cmatch 'android:name\([^)]*\)="([^"]+)"') {
            $actual[-1] += '=' + $Matches[1]
        } elseif ($line -cmatch 'android:exported\([^)]*\)=(\S+)') {
            $actual += 'exported=' + $Matches[1]
        }
    }
    if (($actual -join '|') -cne ($expected -join '|') -or
        !($Lines -cmatch ('android:compileSdkVersion\([^)]*\)=' + $CompileSdk + '$')) -or
        !($Lines -cmatch 'android:minSdkVersion\([^)]*\)=34$') -or
        !($Lines -cmatch 'android:targetSdkVersion\([^)]*\)=36$') -or
        !($Lines -cmatch 'android:allowBackup\([^)]*\)=false') -or
        !($Lines -cmatch 'android:usesCleartextTraffic\([^)]*\)=false') -or
        ($Lines -match 'android:debuggable.*=true')) {
        throw 'Unexpected packaged manifest surface.'
    }
}

Assert-DayplanManifest $Tree
$mutations = @(
    @{ Match = 'android:compileSdkVersion('; Value = 'missingCompileSdk(' }
    @{ Match = 'android:targetSdkVersion('; Value = 'missingTargetSdk(' }
    @{ Match = 'android:minSdkVersion('; Value = 'missingMinSdk(' }
    @{ Match = 'com.google.android.apps.maps'; Value = 'com.example.other' }
    @{ Match = 'android:exported(0x01010010)=false'; Value = 'android:exported(0x01010010)=true' }
    @{ Match = 'android:allowBackup(0x01010280)=false'; Value = 'android:allowBackup(0x01010280)=true' }
    @{ Match = 'E: queries '; Value = 'E: provider ' }
)
if ($Voice) {
    $mutations += @{ Match = 'android.permission.RECORD_AUDIO'; Value = 'android.permission.INTERNET' }
}
foreach ($mutation in $mutations) {
    $altered = $Tree | ForEach-Object { $_.Replace($mutation.Match, $mutation.Value) }
    $rejected = $false
    try { Assert-DayplanManifest $altered } catch { $rejected = $true }
    if (!$rejected) { throw "Guard missed a change to $($mutation.Match)" }
}
$rejected = $false
try { Assert-DayplanManifest ($Tree + 'E: uses-permission (line=999)') } catch { $rejected = $true }
if (!$rejected) { throw 'Guard missed an additional permission.' }
Write-Output "Verified packaged manifest and $($mutations.Count + 1) negative checks."
