param([int]$Port = 47821)
$ErrorActionPreference = "Stop"
$ip = Get-NetIPAddress -AddressFamily IPv4 |
    Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" } |
    Select-Object -First 1 -ExpandProperty IPAddress
if (-not $ip) { Write-Host "No LAN IPv4 address found." -ForegroundColor Red; exit 1 }

$token = (Get-Random -Minimum 100000 -Maximum 999999).ToString()
$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Parse($ip), $Port)
Write-Host ""
Write-Host "NR Windows Terminal Bridge" -ForegroundColor Cyan
Write-Host "PC address : $ip"
Write-Host "Port       : $Port"
Write-Host "Pair token : $token" -ForegroundColor Yellow
Write-Host "Read-only commands only. Keep this window open; Ctrl+C stops it."
try {
    $listener.Start()
    while ($true) {
        $client = $listener.AcceptTcpClient()
        $reader = $null; $writer = $null
        try {
            $client.ReceiveTimeout = 5000
            $stream = $client.GetStream()
            $reader = [System.IO.StreamReader]::new($stream)
            $writer = [System.IO.StreamWriter]::new($stream)
            $writer.AutoFlush = $true
            $line = $reader.ReadLine()
            $parts = $line -split '\|', 2
            if ($parts.Count -ne 2 -or $parts[0] -cne $token) {
                $writer.WriteLine("Pairing rejected: invalid token.")
                continue
            }
            $response = switch ($parts[1]) {
                "PING" { "Connected to $env:COMPUTERNAME. Pairing successful." }
                "HOSTNAME" { $env:COMPUTERNAME }
                "WHOAMI" { [System.Security.Principal.WindowsIdentity]::GetCurrent().Name }
                "IPCONFIG" { (Get-NetIPConfiguration | Format-List InterfaceAlias,IPv4Address,IPv4DefaultGateway | Out-String).Trim() }
                "LIST_DOWNLOADS" {
                    $p = Join-Path $HOME "Downloads"
                    "Location: $p" + [Environment]::NewLine + ((Get-ChildItem -LiteralPath $p -Force -ErrorAction SilentlyContinue | Select-Object -First 40 Name,Length,LastWriteTime | Format-Table -AutoSize | Out-String).Trim())
                }
                "LIST_DESKTOP" {
                    $p = [Environment]::GetFolderPath("Desktop")
                    "Location: $p" + [Environment]::NewLine + ((Get-ChildItem -LiteralPath $p -Force -ErrorAction SilentlyContinue | Select-Object -First 40 Name,Length,LastWriteTime | Format-Table -AutoSize | Out-String).Trim())
                }
                "LIST_DOCUMENTS" {
                    $p = [Environment]::GetFolderPath("MyDocuments")
                    "Location: $p" + [Environment]::NewLine + ((Get-ChildItem -LiteralPath $p -Force -ErrorAction SilentlyContinue | Select-Object -First 40 Name,Length,LastWriteTime | Format-Table -AutoSize | Out-String).Trim())
                }
                default { "Command not allowed. Only built-in read-only commands are supported." }
            }
            $writer.WriteLine($response)
        } catch {
            try { $writer.WriteLine("Bridge error: $($_.Exception.Message)") } catch {}
        } finally {
            if ($reader) { $reader.Dispose() }
            if ($writer) { $writer.Dispose() }
            $client.Dispose()
        }
    }
} finally { $listener.Stop() }
