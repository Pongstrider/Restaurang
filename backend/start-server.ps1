param(
    [string]$Asadmin = "asadmin",
    [string]$PayaraHost = "localhost",
    [int]$AdminPort = 4848
)

$ErrorActionPreference = "Stop"
$war = Join-Path $PSScriptRoot "target\restaurang-1.0-SNAPSHOT.war"
$asadminCommand = Get-Command -Name $Asadmin -ErrorAction SilentlyContinue

if (-not $asadminCommand) {
    throw "Hittar inte Payara 7 asadmin. Lägg Payara 7:s glassfish\bin i PATH eller ange -Asadmin med sökvägen till asadmin.bat."
}
if (-not (Test-Path -LiteralPath $war -PathType Leaf)) {
    throw "WAR-filen saknas. Bygg först backend med: mvn package"
}

$asadminPath = if ($asadminCommand.Source) { $asadminCommand.Source } else { $Asadmin }

Write-Host "Kontrollerar MySQL JDBC-pool i Payara 7..."
& $asadminPath --host $PayaraHost --port $AdminPort ping-connection-pool MySQLPool
if ($LASTEXITCODE -ne 0) {
    throw "MySQLPool svarar inte. Kontrollera att MySQL kör och att Payara 7 har jdbc/database konfigurerad."
}

Write-Host "Driftsätter restaurang på Payara 7..."
& $asadminPath --host $PayaraHost --port $AdminPort deploy --force=true $war
if ($LASTEXITCODE -ne 0) {
    throw "Driftsättningen misslyckades. Kontrollera Payara 7:s administrationskonsol."
}

Write-Host "Klart: http://localhost:8080/restaurang/"
