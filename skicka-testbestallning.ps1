# Skickar en testbeställning till bord 4 så att kökslapparna syns i Köksvy-appen.
# Kör:  powershell -ExecutionPolicy Bypass -File .\skicka-testbestallning.ps1
# Kräver att backend kör på Payara (http://localhost:8080/restaurang).

param(
    [string]$BaseUrl = "http://localhost:8080/restaurang/api",
    [int]$Bord = 4
)

$ErrorActionPreference = "Stop"

function Get-Json([string]$Url) {
    # Windows PowerShell 5.1 tolkar svaret som Latin-1 om charset saknas – avkoda själv som UTF-8.
    $r = Invoke-WebRequest -Uri $Url -UseBasicParsing
    [System.Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray()) | ConvertFrom-Json
}
function Send-Json([string]$Url, $Body) {
    # Skicka som UTF-8-bytes så att å, ä och ö kommer fram rätt (Windows PowerShell 5.1).
    $bytes = [System.Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 6))
    Invoke-RestMethod -Method Post -Uri $Url -Body $bytes -ContentType "application/json; charset=utf-8"
}

# 1. Hämta menyn och välj en rätt per rättgång (id:n sätts av databasen).
$meny = Get-Json "$BaseUrl/meny"
$forratt   = $meny | Where-Object { $_.kategori -eq "Förrätt" }   | Select-Object -First 1
$varmratt  = $meny | Where-Object { $_.kategori -eq "Varmrätt" -and $_.stekgrader.Count -gt 0 } | Select-Object -First 1
if (-not $varmratt) { $varmratt = $meny | Where-Object { $_.kategori -eq "Varmrätt" } | Select-Object -First 1 }
$efterratt = $meny | Where-Object { $_.kategori -eq "Efterrätt" } | Select-Object -First 1
if (-not ($forratt -and $varmratt -and $efterratt)) { throw "Menyn saknar förrätt, varmrätt eller efterrätt." }

# 2. Öppna (eller återanvänd) besöket vid bordet.
$besok = Send-Json "$BaseUrl/bord/$Bord/besok" @{ gastantal = 2 }
Write-Host "Besök $($besok.id) vid bord $Bord"

# 3. Skicka beställningen. requestId måste vara ett nytt UUID för varje ny beställning.
$varmrad = @{ rattId = $varmratt.id; antal = 2; kommentar = "Utan lök" }
if ($varmratt.stekgrader.Count -gt 0) { $varmrad.stekgrad  = @($varmratt.stekgrader)[0] }
if ($varmratt.tillbehor.Count -gt 0)  { $varmrad.tillbehor = @($varmratt.tillbehor)[0] }

$order = Send-Json "$BaseUrl/besok/$($besok.id)/bestallningar" @{
    requestId = [guid]::NewGuid().ToString()
    rader = @(
        @{ rattId = $forratt.id; antal = 2; kommentar = "Allergi: nötter" },
        $varmrad,
        @{ rattId = $efterratt.id; antal = 2 }
    )
}
Write-Host "Beställning #$($order.id) skickad: $($forratt.namn), $($varmratt.namn), $($efterratt.namn)"

# 4. Visa kökslapparna som Köksvy hämtar.
Get-Json "$BaseUrl/tickets" |
    Where-Object { $_.orderId -eq $order.id } |
    ForEach-Object { Write-Host ("  {0}  bord {1}  {2}" -f $_.id, $_.table, $_.state) }
