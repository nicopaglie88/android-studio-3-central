# Read-only H24 V6 local runner preflight. Does not read credentials or change service settings.
# RUNNING_NOT_ATTESTED does not prove that the service can claim or finish a late-arriving job.
function Get-H24RunnerVerdict {
    param([bool]$Registered,[bool]$AutoStart,[bool]$ImageVerified,[string]$ServiceState,[int]$Processes)
    if (!$Registered) { return 'REGISTRATION_UNVERIFIED' }
    if (!$ImageVerified) { return 'BINARY_UNVERIFIED' }
    if ($ServiceState -eq 'STOPPED') { return 'STOPPED' }
    if ($ServiceState -ne 'RUNNING') { return 'STATUS_UNVERIFIED' }
    if (!$AutoStart) { return 'AUTOSTART_UNVERIFIED' }
    if ($Processes -lt 1) { return 'RUNNING_PROCESS_UNVERIFIED' }
    return 'RUNNING_NOT_ATTESTED'
}
function Get-H24RunnerPreflight {
    $name = 'EufemioV6RunnerSvc'
    $key = 'HKLM:\SYSTEM\CurrentControlSet\Services\' + $name
    $registered = $false
    $automatic = $false
    $imageVerified = $false
    $processCount = 0
    $serviceState = 'UNVERIFIED'
    try {
        $entry = Get-ItemProperty -LiteralPath $key -ErrorAction Stop
        $registered = $true
        $automatic = ($entry.Start -eq 2)
        $image = [Environment]::ExpandEnvironmentVariables([string]$entry.ImagePath)
        $exe = if ($image -match '^"([^"]+)"') { $Matches[1] }
               elseif ($image -match '^(.+?\.exe)(?:\s|$)') { $Matches[1] }
        if ($exe -and [IO.Path]::IsPathRooted($exe)) {
            $imageVerified = Test-Path -LiteralPath $exe -PathType Leaf -ErrorAction Stop
            if ($imageVerified) {
                $processCount = @(Get-Process -Name ([IO.Path]::GetFileNameWithoutExtension($exe)) -ErrorAction SilentlyContinue).Count
            }
        }
    } catch { }
    try {
        $serviceState = ([string](Get-Service -Name $name -ErrorAction Stop).Status).ToUpperInvariant()
    } catch { }
    [pscustomobject]@{
        service = $name
        observed_at_utc = [DateTime]::UtcNow.ToString('o')
        registration_verified = $registered
        automatic_start_configured = $automatic
        executable_present = $imageVerified
        matching_processes = $processCount
        scm_state = $serviceState
        verdict = Get-H24RunnerVerdict $registered $automatic $imageVerified $serviceState $processCount
        dispatch_proven = $false
    }
}
Get-H24RunnerPreflight | ConvertTo-Json -Compress
