param(
  [Parameter(Mandatory=$true)][string]$BaseUrl,
  [Parameter(Mandatory=$true)][string]$DeviceId,
  [Parameter(Mandatory=$true)][string]$Token
)
$ErrorActionPreference = "Stop"
$BaseUrl = $BaseUrl.TrimEnd("/")
$Headers = @{ Authorization = "Bearer $Token" }
function Invoke-NR([hashtable]$Body) {
  $Body.deviceId = $DeviceId
  Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/relay" -Headers $Headers -ContentType "application/json" -Body ($Body | ConvertTo-Json -Compress)
}
Write-Host "NR Windows Client - paired device only" -ForegroundColor Cyan
Write-Host "Commands: ping, status, location, files, exit"
while ($true) {
  $choice = (Read-Host "NR").Trim().ToLowerInvariant()
  if ($choice -eq "exit") { break }
  $action = switch ($choice) {
    "ping" { "PING" }
    "status" { "DEVICE_STATUS" }
    "location" { "REQUEST_LOCATION" }
    "files" { "LIST_PICKED_FILES" }
    default { $null }
  }
  if (-not $action) { Write-Host "Unknown command."; continue }
  try {
    $job = Invoke-NR @{ mode="enqueue"; action=$action }
    Write-Host "Request $($job.requestId) sent. Approve it on the unlocked Android app." -ForegroundColor Yellow
    $deadline = (Get-Date).AddSeconds(90)
    do {
      Start-Sleep -Seconds 2
      $reply = Invoke-NR @{ mode="get_result"; requestId=$job.requestId }
      if ($reply.result) { break }
    } while ((Get-Date) -lt $deadline)
    if ($reply.result) {
      Write-Host "Status: $($reply.result.status)"
      if ($reply.result.result) { Write-Host $reply.result.result }
    } else { Write-Host "Timed out. Keep the Android app open." -ForegroundColor Yellow }
  } catch { Write-Host "Connection error: $($_.Exception.Message)" -ForegroundColor Red }
}
