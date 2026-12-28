param([Parameter(Mandatory)][string]$Content)
$ErrorActionPreference = 'Stop'
function Assert-AgentDex([string]$Dex) {
    foreach ($class in 'ui/AgentActivity','ui/ReviewActivity','core/AgentController','core/ApprovalGate',
        'core/SafetyGate','core/ResultVerifier','actions/ActionDispatcher','ui/OwnedPanel',
        'runtime/ResourceGovernor','reasoning/LocalProposalProvider','voice/VoiceSession') {
        if (!$Dex.Contains("Ldev/local/mobileagent/$class;")) { throw "Missing $class" }
    }
    if ($Dex -match 'dev[./]local[./](packlist|assistant|dayplan|fixture)|Ldev/local/mobileagent/(test/|.*TestKt;)|Landroid/(speech/|media/projection/|accessibilityservice/)|com\.google\.android\.|com\.samsung\.android\.') {
        throw 'Unexpected integration, test or legacy code in mobile DEX.'
    }
}
Assert-AgentDex $Content
$bad = 'Ldev/local/packlist/MainActivity;', 'Ldev/local/assistant/ReviewActivity;',
    'Ldev/local/dayplan/receiver/DraftActivity;', 'Ldev/local/packlist/agent/SessionController;',
    'Ldev/local/mobileagent/test/SafetyChecks;', 'Landroid/media/projection/MediaProjection;',
    'Landroid/speech/SpeechRecognizer;', 'Landroid/accessibilityservice/AccessibilityService;'
foreach ($descriptor in $bad) {
    $caught = $false
    try { Assert-AgentDex ($Content + $descriptor) } catch { $caught = $true }
    if (!$caught) { throw 'DEX isolation mutation escaped' }
}
Write-Output "Verified DEX and $($bad.Count) negative checks."
