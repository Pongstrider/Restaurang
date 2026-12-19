# Backend – Restaurang Storgatan

REST-API (Jakarta EE / Payara 7) för personalschema-appen.

## Teknik

- **Java 17** · Jakarta EE 11 · JAX-RS + JSON-B
- **Payara 7** applikationsserver
- **MySQL 8** via MySQL Connector/J (`@Resource(lookup = "jdbc/database")`)
- **Maven** byggsystem

## Bygga

```bash
mvn package
```

WAR-filen hamnar i `target/restaurang-1.0-SNAPSHOT.war`.

## Databas

Kör först `schema.sql` (personal, schema och recensioner) och sedan `init.sql` (meny, lunch, bord, beställningar och lager) mot MySQL 8. Ange alltid `--default-character-set=utf8mb4`, annars blir å, ä och ö fel. I PowerShell fungerar inte `<`, så använd `source`:

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source src/main/resources/SQL/schema.sql"
mysql -u root -p --default-character-set=utf8mb4 -e "source src/main/resources/SQL/init.sql"
```

`init.sql` uppgraderar befintliga tabeller på plats och kan köras flera gånger.

På en befintlig databas ska kolumnen för aktiva konton läggas till en gång före deploy:

```bash
mysql -u root -p < src/main/resources/SQL/upgrade_employee_active.sql
```

Konton som tas bort från adminwebben avaktiveras så att historiska pass och notiser bevaras. Konton med framtida pass behöver få passen omplanerade först.

## JDBC-pool i Payara

### 1. MySQL Connector/J

Installera MySQL Connector/J 8.3.0 i Payara 7:s domain-lib. Den lokala `mysql-connector-j-8.3.0.jar`-filen kan kopieras dit; om den saknas, hämta Connector/J 8.3.0 från MySQL:

```
<payara-installation>/glassfish/domains/domain1/lib/
```

Starta om Payara efter detta.

### 2. Skapa JDBC Connection Pool

```bash
asadmin create-jdbc-connection-pool \
  --datasourceclassname com.mysql.cj.jdbc.MysqlDataSource \
  --restype javax.sql.DataSource \
  --property "user=root:password=DITT_LÖSENORD:serverName=localhost:portNumber=3306:databaseName=restaurant_db:useSSL=false:allowPublicKeyRetrieval=true:characterEncoding=UTF-8:connectionCollation=utf8mb4_unicode_ci" \
  MySQLPool
```

### 3. Skapa JDBC Resource

```bash
asadmin create-jdbc-resource --connectionpoolid MySQLPool jdbc/database
```

### 4. Verifiera

```bash
asadmin ping-connection-pool MySQLPool
```

## Driftsätta på Payara 7

Starta MySQL och Payara 7, konfigurera JDBC-poolen ovan och bygg sedan WAR-filen:

```powershell
mvn package
.\start-server.ps1 -Asadmin "C:\Payara7\glassfish\bin\asadmin.bat"
```

Byt sökvägen till `asadmin.bat` om Payara 7 är installerat på en annan plats. Skriptet kontrollerar `MySQLPool` och driftsätter WAR-filen på den redan körande Payara-domänen.

Appen nås på `http://localhost:8080/restaurang/api/`.

## Bokningsbekräftelser för Antons Skafferi

Efter en lyckad `POST /api/bokningar` startar Payara bekräftelsen i bakgrunden.
Om Brevo saknar konfiguration eller svarar med ett fel gäller bokningen ändå.
Jobben sparas inte vid omstart och misslyckade utskick skickas inte om automatiskt.

Använd kundsidans vanliga formulär på `/restaurang/#booking`. Bekräftelsen kräver
ingen egen databasändring. Ordinarie bokning måste redan fungera med den
befintliga tabellen `bokningar`. Med Brevo konfigurerat skickas mejlet automatiskt
till adressen i formuläret. Telefonvalet ger endast ett simulerat SMS.

### Demonstrera utan att skicka meddelanden

Öppna `BookingConfirmationServiceTest` i IntelliJ och kör
`demonstratesSimulatedSmsWithFictionalBooking`. Konsolen visar ett fiktivt SMS.
Testet kräver varken Payara, databas eller Brevo. Med `SMS_DEMO=true` i Payaras
miljö visas även SMS-texten i `glassfish/domains/domain1/logs/server.log` vid
telefonbokningar. Använd bara demoläget lokalt. Namn och telefonnummer utelämnas.
En bokning via hemsidan sparas alltid som en vanlig bokning, även i demoläget.

### Prova hela bekräftelseflödet lokalt utan utskick

`BookingConfirmationIT` kör Java-koden för bokningar med fiktiva uppgifter.
Testet använder H2 i arbetsminnet och fångar mejlet innan något skickas.
Det ansluter varken till MySQL eller Brevo. Payara behöver bara vara installerat.
Kör i PowerShell från `backend` med sökvägen till din lokala Payara-installation.

```powershell
$env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent (Get-Command javac).Source)
$payara = 'C:\Payara\payara7'
$m = "$payara\glassfish\modules"
$testLibs = "$payara\h2db\bin\h2.jar,$m\jakarta.json.jar,$m\jersey-common.jar,$m\osgi-resource-locator.jar"
.\mvnw.cmd "-Dmaven.compiler.release=17" "-Dmaven.test.additionalClasspath=$testLibs" "-Dtest=*Test,BookingConfirmationIT" test
```

Öppna `target/provbokning-mejl.html` och `target/provbokning-sms.txt` efter testet.
Testerna simulerar också en saknad bokningstabell, en avvisad kö och ett nätverksfel.
Felmeddelanden från de fallen är väntade. Kontrollera att Maven visar `BUILD SUCCESS`.

### Aktivera riktiga mejl i lokal Payara 7

1. I Brevo, öppna **Settings → Senders, Domains, IPs → Senders → Add a sender**.
   Ange **Antons Skafferi** och verifiera din avsändaradress.
2. Under **Settings → SMTP & API → API Keys & MCP → Generate API key**, välj
   **Restricted** och **Transactional email → All**. Lämna övriga behörigheter på
   **None**. Använd en API-nyckel, inte en SMTP-nyckel.
3. Stoppa den lokala domänen `domain1` om den körs. Öppna **Terminal** i IntelliJ
   och kör följande i PowerShell från `backend`. Anpassa sökvägen till Payara vid behov.
   JDK 21 används för Payara 7 och Maven kompilerar appen för Java 17.

```powershell
$env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent (Get-Command javac).Source)
.\mvnw.cmd "-Dmaven.compiler.release=17" package
```

När bygget visar `BUILD SUCCESS`, starta domänen med följande kommandon.
Nyckeln läses in med dold inmatning. Den sparas inte i kommandot eller i projektet.

```powershell
$asadmin = 'C:\Payara\payara7\glassfish\bin\asadmin.bat'
$env:BREVO_SENDER_EMAIL = Read-Host 'Verifierad avsändaradress'
$env:SMS_DEMO = 'true'
$key = Read-Host 'Brevo API-nyckel' -AsSecureString
try {
    $env:BREVO_API_KEY = [System.Net.NetworkCredential]::new('', $key).Password
    & $asadmin start-domain domain1
} finally {
    Remove-Item Env:BREVO_API_KEY -ErrorAction SilentlyContinue
    $key.Dispose()
}
```

När domänen har startat, driftsätt WAR-filen på gruppens vanliga sätt.
Om poolen heter `MySQLPool` kan du köra `.\start-server.ps1 -Asadmin $asadmin`.
Starta inte en andra server med **Run**. Miljövariablerna måste finnas när
Payara startar. Upprepa startkommandona vid nästa start från en ny terminal.

**Med giltig konfiguration skickar bokningar med mejladress riktiga mejl.**
`SMS_DEMO` styr bara loggningen av simulerade SMS. Saknas en Brevo-variabel
loggas en varning och inget mejl skickas.

## API-endpoints

Inloggning sker utan token. `POST /auth/login` är endast för personalappen och `POST /auth/admin-login` endast för adminwebben. `GET /meny` och allt under `/public/` är publikt. Övriga endpoints kräver headern `Authorization: Bearer <token>`; allt under `/admin/` kräver dessutom ett aktivt konto med rollen `ADMIN`.

Adminwebben hanterar personal via `GET/POST /admin/employees` och `DELETE /admin/employees/{id}`. Nya konton får rollen `SERVITOR`; borttagning avaktiverar kontot och bevarar historiken.

### Testa med curl

**Logga in:**
```bash
curl -s -X POST http://localhost:8080/restaurang/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"erik@storgatan.se","password":"storgatan"}'
```

Spara token från svaret:
```bash
TOKEN="<token från svaret>"
```

**Mina pass:**
```bash
curl -s http://localhost:8080/restaurang/api/me/shifts \
  -H "Authorization: Bearer $TOKEN"
```

**Passdetalj:**
```bash
curl -s http://localhost:8080/restaurang/api/shifts/p-101 \
  -H "Authorization: Bearer $TOKEN"
```

**Lediga pass:**
```bash
curl -s http://localhost:8080/restaurang/api/shifts/released \
  -H "Authorization: Bearer $TOKEN"
```

**Ta ett pass:**
```bash
curl -s -X POST http://localhost:8080/restaurang/api/shifts/p-403/claim \
  -H "Authorization: Bearer $TOKEN"
```

**Kollegor:**
```bash
curl -s http://localhost:8080/restaurang/api/colleagues \
  -H "Authorization: Bearer $TOKEN"
```

**Lägg ut pass:**
```bash
curl -s -X POST http://localhost:8080/restaurang/api/shifts/p-101/release \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"visibleTo":"ALL","reason":"Sjuk"}'
```

**Bytesförfrågningar:**
```bash
curl -s http://localhost:8080/restaurang/api/swaps/incoming \
  -H "Authorization: Bearer $TOKEN"
```

**Notiser:**
```bash
curl -s http://localhost:8080/restaurang/api/me/notifications \
  -H "Authorization: Bearer $TOKEN"
```

## Testdata

Alla anställda loggar in med lösenord **storgatan** (`<förnamn>@storgatan.se`):

| ID | Namn | E-post | Roll |
|----|------|--------|------|
| e-erik | Erik | erik@storgatan.se | SERVITOR |
| e-sara | Sara | sara@storgatan.se | SERVITOR |
| e-lina | Lina | lina@storgatan.se | SERVITOR |
| e-omar | Omar | omar@storgatan.se | SERVITOR |
| e-maja | Maja | maja@storgatan.se | SERVITOR |
| e-johan | Johan | johan@storgatan.se | SERVITOR |
| e-elin | Elin | elin@storgatan.se | SERVITOR |
| e-anders | Anders | anders@storgatan.se | ADMIN |

## Mat- och musikrecensioner med QR-kod

### Uppgradera databasen

På en ny databas innehåller src/main/resources/SQL/schema.sql redan recensionstabellerna och testdata. På en befintlig restaurant_db kör du migrationsfilen en gång från backend-mappen:

    mysql -u root -p
    mysql> SOURCE src/main/resources/SQL/upgrade_reviews.sql;

Scriptet lägger till uppträdanden, recensioner och inställningar, lägger in tre testuppträdanden och fyra recensioner samt gör Anders (e-anders) till ADMIN. Det skapar inga extra personalkonton. Vid första backendstart skapas qr_key_food, qr_key_music och review_ip_salt om de saknas.

### Payara 7-inställningar

Starta Payara 7 och kör följande i PowerShell. Ändra sökvägen till asadmin.bat om Payara ligger någon annanstans:

    $asadmin = "C:\Payara7\glassfish\bin\asadmin.bat"
    & $asadmin create-system-properties 'restaurang.publicUrl=http\://localhost\:8080/restaurang'
    & $asadmin create-system-properties 'restaurang.imageDir=C\:\dev\restaurang-bilder'
    & $asadmin restart-domain

restaurang.publicUrl ska vara appens publika basadress utan avslutande snedstreck. QR-länkarna byggs då som publicUrl/recension.xhtml?type=FOOD|MUSIC&k=nyckel. restaurang.imageDir är mappen utanför WAR-filen där band- och gästbilder sparas. Standardvärdet är C:\dev\restaurang-bilder. Payaras asadmin använder kolon som avgränsare i egenskapsvärden; därför är kolonen i URL och Windows-sökväg escape-markerade. Se Payaras dokumentation för asadmin-escaping: https://docs.payara.fish/community/docs/7.2025.7/Technical%20Documentation/Payara%20Server%20Documentation/Command%20Reference/asadmin.html

### Prova publika API:er i PowerShell 7

Invoke-RestMethod -Form finns i PowerShell 7. Starta från appens basadress:

    $base = "http://localhost:8080/restaurang"
    $today = Get-Date -Format "yyyy-MM-dd"
    $to = (Get-Date).AddDays(30).ToString("yyyy-MM-dd")

    # Menyn och recensions-API:erna är publika och ska svara utan token.
    Invoke-RestMethod "$base/api/meny"
    $performances = Invoke-RestMethod "$base/api/public/performances?from=$today&to=$to"
    $foodReviews = Invoke-RestMethod "$base/api/public/reviews?type=FOOD"

Hämta en uppträdandes synliga recensioner med dess id:

    $performanceId = $performances[0].id
    Invoke-RestMethod "$base/api/public/performances/$performanceId/reviews"

Kopiera QR-nyckeln från adressen som visas under rätt QR-kod i adminwebben. Använd FOOD för att prova matrecensioner:

    $foodKey = "NYCKEL_FRAN_FOOD_QR"
    Invoke-RestMethod "$base/api/public/review-target?type=FOOD&k=$foodKey"

    $payload = @{
        type = "FOOD"
        k = $foodKey
        rating = "5"
        comment = "Mycket gott."
        name = "Testgäst"
        website = ""
    }
    # Valfri JPEG- eller PNG-fil:
    # $payload["image"] = Get-Item .\matbild.jpg
    Invoke-RestMethod -Method Post -Uri "$base/api/public/reviews" -Form $payload

För MUSIC används nyckeln från musikens QR-kod. Skicka recensionen inom en timme före till 24 timmar efter uppträdandets start. Gränsen är tre recensioner per IP-adress och dygn.

### Prova admin-API:erna

Anders loggar in med anders@storgatan.se och testlösenordet storgatan. Uppgradera databasen innan du använder befintlig restaurant_db; på en ny installation är Anders redan ADMIN.

    $login = Invoke-RestMethod -Method Post -Uri "$base/api/auth/admin-login" -ContentType "application/json" -Body (@{ email = "anders@storgatan.se"; password = "storgatan" } | ConvertTo-Json)
    $headers = @{ Authorization = "Bearer " + $login.token }

    Invoke-RestMethod "$base/api/admin/reviews?type=FOOD" -Headers $headers
    Invoke-RestMethod -Uri "$base/api/admin/review-qr.png?type=FOOD" -Headers $headers -OutFile ".\review-qr-food.png"

Byt QR-nyckel med:

    Invoke-RestMethod -Method Post -Uri "$base/api/admin/review-qr/rotate?type=FOOD" -Headers $headers

## Bokningar, köket och inventariet

Kör `init.sql` igen efter uppdatering. Den lägger till tabellen `bokningar` och kolumnen `kokslappar.hamtad_tid` utan att ta bort data.

| Endpoint | Används av | Vad |
|---|---|---|
| `POST /api/bokningar` | Kundsidan | Skapar en bokning (`namn`, `epost` eller `telefon`, `datum`, `tid`, `antal` 1–10) |
| `GET /api/bokningar?datum=YYYY-MM-DD` | Servitrisappen | Dagens bokningar (utan mejl/telefon) |
| `POST /api/bokningar/{id}/placera` | Servitrisappen | Bokningen placeras vid bord (`bordNr`, `besokId`) |
| `GET /api/bord` | Servitrisappen | Varje bord har `klarMat`: rätter köket tryckt klar som inte hämtats → "Needs attention" |
| `POST /api/besok/{id}/hamtat` | Servitrisappen | Maten är hämtad, bordet blir Upptaget igen |

När köket har tryckt klar på alla rättgångar i en beställning sätts beställningen till `GENOMFORD`, och databastriggern drar av receptens ingredienser från inventariet. Saknar en rätt recept, eller räcker inte lagret, loggas en varning i Payara-loggen och köket fortsätter som vanligt.
