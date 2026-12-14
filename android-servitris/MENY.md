# Menyn i servitrisappen

Servitrisappen hämtar menyn från `GET /restaurang/api/meny` på Payara. Payara läser `restaurant_db` via JDBC-resursen `jdbc/database`.

## Skapa eller uppgradera databasen

Kör från `android-servitris` i PowerShell. MariaDB frågar efter lösenordet lokalt.

```powershell
$db = 'C:\Program Files\MariaDB 13.0\bin\mariadb.exe'
$sql = (Resolve-Path ../backend/src/main/resources/SQL/init.sql).Path.Replace('\', '/')
& $db --host=127.0.0.1 --port=3306 --user=root --password --default-character-set=utf8mb4 --abort-source-on-error --execute="SOURCE $sql;"
```

`init.sql` skapar `restaurant_db` vid behov och fungerar även för en befintlig databas. Den skapar menykategorier, kompletterar rätterna med beskrivning och kategori och skapar tabeller för stekgrader och tillbehör. Båda alternativtabellerna använder `(ratt_id, namn)` som primärnyckel. Äldre rätter kan ligga kvar utan kategori tills de kategoriseras. Samma fil innehåller också schemat för bord, besök, beställningar och kökslappar.

Filen läser in de 13 rätterna från `MainActivity.kt` på `layout-framsida`. Tabellen `servitrismeny_import` sparar kopplingen mellan layoutens menykoder och databasens rätt-id. Samma fil kan köras igen. Importen behåller befintliga priser och känner igen tidigare importerade rätter även efter ett namnbyte. Antalet importerade rätter ska vara 13. En databas med egna rätter kan ha fler rader i `meny_ratter`.

## Återskapa Payara-konfigurationen

Den verifierade lokala installationen kör Payara 7.2026.10 från `C:\Users\teodo\AppData\Local\Temp\antons-backend-integration\server\payara7`. Domänen ligger under `glassfish\domains\domain1` i den installationen. Tempkatalogen kan rensas av Windows. Använd en stabil installationssökväg och följ stegen nedan för att återskapa domänen.

1. Lägg `mariadb-java-client-3.5.7.jar` i `<Payara>\glassfish\domains\domain1\lib`. Starta eller starta om domänen så att Payara läser in drivrutinen.
2. Sätt `$admin` till din installations `asadmin.bat`. Skapa lösenordsaliaset `restaurant-db` om det saknas. Kommandot frågar efter databaslösenordet i terminalen.

```powershell
$admin = 'C:\payara7\bin\asadmin.bat'
& $admin start-domain domain1
& $admin create-password-alias restaurant-db
```

3. Skapa poolen och JDBC-resursen på en ny domän. Byt `root` mot ditt lokala databaskonto vid behov. Om `jdbc/database` redan finns, kontrollera vilken pool den pekar på och anpassa den i administrationskonsolen i stället. Den befintliga JPA-konfigurationen i WAR-filen använder även `jdbc/MySqlPool`. Lägg till den resursen på en ny domän om den saknas.

```powershell
& $admin create-jdbc-connection-pool --datasourceclassname org.mariadb.jdbc.MariaDbDataSource --restype javax.sql.DataSource --property 'url=jdbc\:mariadb\://127.0.0.1\:3306/restaurant_db:user=root:password=${ALIAS=restaurant-db}' RestaurantMenuPool
& $admin ping-connection-pool RestaurantMenuPool
& $admin create-jdbc-resource --connectionpoolid RestaurantMenuPool jdbc/database
& $admin create-jdbc-resource --connectionpoolid RestaurantMenuPool jdbc/MySqlPool
```

4. Bygg backend och distribuera med context root `restaurang`. Kör från `android-servitris`.

```powershell
Push-Location ../backend
.\mvnw.cmd package
Pop-Location
& $admin deploy --contextroot restaurang ../backend/target/weather_app-1.0-SNAPSHOT.war
curl.exe --fail http://localhost:8080/restaurang/api/meny
```

Använd `deploy --force=true` med samma context root vid omdistribution. Om Payara har en annan HTTP-port, ändra appens basadress med Gradle-egenskapen `restaurantApiUrl`. Android-emulatorn använder `http://10.0.2.2:8080/restaurang/api/`. Appen väljer den adressen automatiskt på emulatorn.

På en fysisk Android-enhet ansluten via USB eller en Waydroid-enhet använder appen `127.0.0.1`. Skapa en ADB-porttunnel från PowerShell för varje ansluten enhet innan appen startas. Ange enhetens serienummer med `-s` om flera enheter är anslutna:

```powershell
adb -s <enhetens-serienummer> reverse tcp:8080 tcp:8080
```

Exempel för surfplattan och Waydroid:

```powershell
adb -s R52T909ZP7B reverse tcp:8080 tcp:8080
adb -s 127.0.0.1:5555 reverse tcp:8080 tcp:8080
```

Tunneln behöver skapas igen när enheten ansluts på nytt. Om enheten inte är USB-ansluten, sätt `restaurantApiUrl` till datorns nätverksadress i stället, till exempel `http://<datorns-ip>:8080/restaurang/api/`, och tillåt inkommande anslutningar till port 8080 i Windows-brandväggen.

## Kod från database-branchen

`origin/database` vid `bf7bb82` hade ännu inte mergats till `origin/main` när menyn kopplades in. Följande filer hämtades därifrån under `backend/src/main/java/miun/se/restaurang/`.

- `Meny.java` behåller `id`, `namn` och `pris` och utökar modellen med beskrivning, kategori, stekgrader och tillbehör.
- `MenyResource.java` behåller `GET /api/meny` och `jdbc/database`. Frågan läser nu även övriga menyuppgifter.
- `rest/RestConfig.java` behåller REST-prefixet `/api`.

Menyschemat bygger också vidare på definitionen av `meny_ratter` i databasbranchens `backend/src/main/resources/SQL/init.sql`.
