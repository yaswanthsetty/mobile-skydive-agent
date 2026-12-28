param([Parameter(Mandatory)][string[]]$Tree, [int]$CompileSdk = 36)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$packageId = 'dev.local.mobileagent'
$label = 'Mobile Agent'
$launcher = '.ui.AgentActivity'

function Assert-AgentManifest([string[]]$Lines) {
    $expected = @('manifest', 'uses-sdk', 'application',
        'activity=.ui.ReviewActivity', 'exported=false',
        'activity=.ui.AgentActivity', 'exported=true', 'intent-filter',
        'action=android.intent.action.MAIN', 'category=android.intent.category.LAUNCHER')
    # A matching activity list alone does not rule out task, lock-screen,
    # process or visibility changes. Admit only reviewed attributes per element.
    $allowed = @{
        manifest = @('versionCode', 'versionName', 'compileSdkVersion', 'compileSdkVersionCodename',
            'package', 'platformBuildVersionCode', 'platformBuildVersionName')
        'uses-sdk' = @('minSdkVersion', 'targetSdkVersion')
        'uses-permission' = @('name')
        action = @('name')
        category = @('name')
        package = @('name')
        application = @('theme', 'label', 'allowBackup', 'usesCleartextTraffic', 'enableOnBackInvokedCallback')
        activity = @('name', 'exported')
    }
    $element = ''
    $actual = @()
    foreach ($line in $Lines) {
        if ($line -cmatch '^\s*E:\s+(\S+)') {
            $element = $Matches[1]
            $actual += $element
            continue
        }
        if ($line -cnotmatch '^\s*A:') { continue }
        if ($line -cnotmatch '^\s*A:\s+(?:http://schemas\.android\.com/apk/res/android:)?(\w+)(?:\(0x[0-9a-f]+\))?=' -or
            $Matches[1] -cnotin $allowed[$element]) {
            throw "Unexpected attribute on $element."
        }
        if ($line -cmatch 'android:name\([^)]*\)="([^"]+)"') {
            $actual[-1] += '=' + $Matches[1]
        } elseif ($line -cmatch 'android:exported\([^)]*\)=(\S+)') {
            $actual += 'exported=' + $Matches[1]
        }
    }
    if (($actual -join '|') -cne ($expected -join '|') -or
        !($Lines -cmatch ('^\s*A:\s+package="' + [regex]::Escape($packageId) + '"')) -or
        !($Lines -cmatch ('android:label\([^)]*\)="' + $label + '"')) -or
        !($Lines -cmatch 'android:enableOnBackInvokedCallback\([^)]*\)=true$') -or
        !($Lines -cmatch ('android:compileSdkVersion\([^)]*\)=' + $CompileSdk + '$')) -or
        !($Lines -cmatch 'android:minSdkVersion\([^)]*\)=34$') -or
        !($Lines -cmatch 'android:targetSdkVersion\([^)]*\)=36$') -or
        !($Lines -cmatch 'android:allowBackup\([^)]*\)=false$') -or
        !($Lines -cmatch 'android:usesCleartextTraffic\([^)]*\)=false$')) {
        throw 'Unexpected packaged manifest surface.'
    }
}

Assert-AgentManifest $Tree
$mutations = @(
    @{ Match = 'android:compileSdkVersion('; Value = 'missingCompileSdk(' }
    @{ Match = 'android:targetSdkVersion('; Value = 'missingTargetSdk(' }
    @{ Match = 'android:minSdkVersion('; Value = 'missingMinSdk(' }
    @{ Match = 'android:exported(0x01010010)=false'; Value = 'android:exported(0x01010010)=true' }
    @{ Match = 'android:allowBackup(0x01010280)=false'; Value = 'android:allowBackup(0x01010280)=true' }
    @{ Match = 'android:usesCleartextTraffic(0x010104ec)=false'; Value = 'android:usesCleartextTraffic(0x010104ec)=true' }
    @{ Match = ('package="' + $packageId + '"'); Value = 'package="dev.other.app"' }
    @{ Match = ('android:label(0x01010001)="' + $label + '"'); Value = 'android:label(0x01010001)=""' }
    @{ Match = 'android:enableOnBackInvokedCallback('; Value = 'missingCallback(' }
)

$mutations += @(
    @{ Match = '.ui.ReviewActivity'; Value = '.ui.Unknown' }
    @{ Match = '.ui.AgentActivity'; Value = '.ui.OtherActivity' }
    @{ Match = 'E: application '; Value = 'E: queries ' }
    @{ Match = 'E: activity '; Value = 'E: service ' }
    @{ Match = 'android:exported(0x01010010)=true'; Value = 'android:exported(0x01010010)=false' }
)
foreach ($mutation in $mutations) {
    $altered = $Tree | ForEach-Object { $_.Replace($mutation.Match, $mutation.Value) }
    $rejected = $false
    try { Assert-AgentManifest $altered } catch { $rejected = $true }
    if (!$rejected) { throw "Guard missed a change to $($mutation.Match)" }
}
$rejected = $false
try { Assert-AgentManifest ($Tree + 'E: uses-permission (line=999)') } catch { $rejected = $true }
if (!$rejected) { throw 'Guard missed an additional permission.' }
$unexpected = @('excludeFromRecents=true', 'showWhenLocked=true', 'allowTaskReparenting=true',
    'taskAffinity="another.task"', 'enableOnBackInvokedCallback=false', 'debuggable=true')
foreach ($attribute in $unexpected) {
    $altered = foreach ($line in $Tree) {
        $line
        if (($attribute -eq 'debuggable=true' -and $line -cmatch '^\s*E: application ') -or
            ($attribute -ne 'debuggable=true' -and $line -cmatch ('android:name\([^)]*\)="' + [regex]::Escape($launcher) + '"'))) {
            $key, $value = $attribute.Split('=')
            "            A: http://schemas.android.com/apk/res/android:${key}(0x0101ffff)=$value"
        }
    }
    $rejected = $false
    try { Assert-AgentManifest $altered } catch { $rejected = $true }
    if (!$rejected) { throw "Guard missed an unexpected $attribute" }
}
Write-Output "Verified packaged manifest and $($mutations.Count + $unexpected.Count + 1) negative checks."
