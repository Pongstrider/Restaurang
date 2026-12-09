param(
    [string]$DbPassword = $env:DB_PASSWORD,
    [string]$DbUser = "root",
    [string]$DbHost = "localhost",
    [string]$DbPort = "3306",
    [string]$DbName = "restaurant_db"
)

if (-not $DbPassword) {
    $DbPassword = Read-Host "MySQL password"
}

$postBoot = Join-Path $PSScriptRoot "post-boot-commands.txt"
@"
create-jdbc-connection-pool --datasourceclassname com.mysql.cj.jdbc.MysqlDataSource --restype javax.sql.DataSource --property url=jdbc\:mysql\://${DbHost}\:${DbPort}/${DbName}:user=${DbUser}:password=${DbPassword} MySQLPool
create-jdbc-resource --connectionpoolid MySQLPool jdbc/database
"@ | Set-Content $postBoot

$war = Join-Path $PSScriptRoot "target\restaurang-1.0-SNAPSHOT.war"
$payara = Join-Path $PSScriptRoot "payara-micro-6.2024.12.jar"
$driver = Join-Path $PSScriptRoot "mysql-connector-j-8.3.0.jar"

Write-Host "Starting Payara Micro..."
java -jar $payara --deploy $war --addlibs $driver --postbootcommandfile $postBoot --port 8080
