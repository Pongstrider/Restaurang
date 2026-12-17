# Beställningar, besök och kökskö

Servitrisappen sparar varje skickning som en egen beställning för ett bord och ett besök. Raderna lagrar rättens id, namn, kategori, enhetspris i kronor, antal och val vid skickningstillfället. En nota summerar alla sparade rader för besöket, inklusive dryck.

## Lokal uppsättning

Kör den gemensamma filen `backend/src/main/resources/SQL/init.sql` enligt [MENY.md](MENY.md). Filen skapar eller uppgraderar schemat för både meny och beställningar och läser in menyn i samma körning. Använd befintlig MariaDB-instans och Payara-domän.

Migreringen kompletterar databasgruppens `bestallningar`. Äldre orderhuvuden behålls och kan sakna besök. `bord` innehåller 12 bord, `bordsbesok` har en unik nyckel för aktivt bord, `bestallningsrader` lagrar historiska priser och `kokslappar` lagrar kökets status per rättgång. `bestallningsanrop` låser varje request-id under transaktionen och sparar dess koppling till ordern. Samma SQL kan köras igen.

Bygg WAR-filen med `mvnw.cmd package` i `backend`. Distribuera `target/weather_app-1.0-SNAPSHOT.war` i befintlig Payara med `deploy --force=true --contextroot restaurang`. Resursen `jdbc/database` använder samma pool och lösenordsalias `restaurant-db` som menyn. Bygg Android med `:app:assembleDebug`.

## REST-API

Standardadressen är `http://127.0.0.1:8080/restaurang/api/`. Gradle kör `setupRestaurantApiTunnel` före appbygget och försöker skapa `adb reverse tcp:8080 tcp:8080` för varje ADB-enhet som är ansluten just då. Det fungerar för en Android Studio-AVD eller surfplatta när enhetens ADB stöder reverse och Payara är åtkomlig från datorn. En surfplatta utan aktiv ADB-tunnel behöver i stället datorns LAN-adress, till exempel `-PrestaurantApiUrl=http://192.168.1.20:8080/restaurang/api/`; Windows-brandväggen måste tillåta port 8080 från surfplattan.

Waydroid i WSL är ett separat nätverksfall. I den kontrollerade miljön hade Android endast rutten `192.168.240.0/24`, medan WSL når Payara via Windows-gatewayen. Appen känner igen Waydroid och använder då `http://192.168.240.1:8080/restaurang/api/`. Starta relayen i en WSL-terminal och låt den vara igång medan appen används:

```sh
python3 "/mnt/c/Users/adamo/OneDrive - Mittuniversitetet/Dokument/IG028G/Restaurang/android-servitris/wsl-payara-relay.py"
```

Relayn lyssnar bara på Waydroid-bryggan och vidarebefordrar till WSL:s standard-gateway på port 8080. Den kräver inte root. Android Studio-AVD och surfplatta använder standardadressen med ADB reverse när de är anslutna via ADB. En surfplatta utan ADB-tunnel behöver datorns LAN-adress enligt exemplet ovan. En explicit `restaurantApiUrl` Gradle-egenskap åsidosätter den automatiska Waydroid-adressen.

Den aktuella Waydroid-installationen rapporterar dessutom `Restricted networking mode: true` och `REJECT_ALL` för appens UID i `dumpsys netpolicy`, trots att `android.permission.INTERNET` är beviljad. WSL-relayn och Payara svarar med HTTP 200 från WSL och ett direkt Android-shellprov, men appens process får timeout. Waydroid måste tillåta nätverk för appens UID innan appens egna API-anrop kan lyckas.

| Metod och väg | Svar |
| --- | --- |
| `GET bord` | 200 med bord och aktivt `besok` eller `null` |
| `GET bord/{bordNr}/aktivt-besok` | 200 med besöket eller 204 om bordet är ledigt |
| `POST bord/{bordNr}/besok` | 201 för nytt besök eller 200 med redan aktivt besök. Valfria fält är `gastnamn` och `gastantal` |
| `POST besok/{besokId}/bestallningar` | 201 med sparad order eller 200 vid identiskt återförsök |
| `GET besok/{besokId}/bestallningar` | 200 med `besok`, `bestallningar`, `total` i kronor och `oppnaKokslappar`. Kan även läsa avslutade besök |
| `POST besok/{besokId}/avsluta` | 204 när besöket är avslutat. Oklara kökslappar ger 409 |
| `GET tickets` | 200 med kökslappar i köordning |
| `POST tickets/{ticketId}/done` | 204 när lappen är klar, även vid upprepad klarmarkering |

Exempel på en beställning. Använd id från `GET meny`.

```json
{
  "requestId": "e6cb57d8-6fa8-4210-8dff-45110db746b8",
  "rader": [
    {"rattId": 2, "antal": 2},
    {"rattId": 8, "antal": 1, "stekgrad": "Medium", "tillbehor": "Pommes frites", "kommentar": "Sås vid sidan"}
  ]
}
```

Servern läser namn och pris från menyn, sätter `skapadTid` och returnerar orderns `id`, `besokId`, `bordNr`, `status` och de sparade `rader`. Varje rad innehåller bland annat `rattId`, `namn`, `kategori`, `antal` och `enhetspris`. En skickning kan ha 1–25 rader med 1–99 exemplar per rad. Servern jämför besök och innehåll för tidigare använda request-id före radvalideringen. Identiska återförsök får den sparade ordern, även efter besökets avslut. Ogiltiga rader i nya anrop ger 400 och okända resurser 404. Beställningen, raderna och kökslapparna sparas tillsammans.

Svar med HTTP 409 har fälten `code` och `message`. `REQUEST_ID_CONFLICT` betyder att samma request-id redan har sparats med annat innehåll, även om de ändrade raderna är ogiltiga. `VISIT_CLOSED` betyder att skickningen till det avslutade besöket definitivt avvisades. `OPEN_KITCHEN_TICKETS` betyder att ett avslut blockerades av återstående kökslappar.

Bekräftade beställningar, rader och kökslappar ligger i Payara-databasen och läses in när bordet öppnas igen. Oskickade varor ligger endast i appens minne tills de skickas. Varje skickning får ett request-id; Payara använder det för att undvika dubbletter när samma anrop återförsöks. **Avsluta besök** kontrollerar öppna kökslappar. Avslutet frigör bordet och behåller notan i besökets historik.

## Anpassa köksappens repository

- Hämta `GET tickets` i köksappens befintliga `OrderRepository`. Lapparna kommer äldst först enligt orderns skapandetid, order-id och lapp-id. Filtrera på status utan att sortera om kön.
- Mappa `id`, `orderId`, `table`, `course`, `state`, `orderedAt`, `firedAt` och `doneAt` till `Ticket`. Tidpunkterna anges i millisekunder sedan Unix-epoken. Visa `orderedAt` som beställningstid.
- Mappa `dishes` från `namn`, `antal`, `stekgrad`, `tillbehor` och `kommentar` till `Dish` och dess portionsval. Ett valt alternativ på raden gäller radens alla exemplar.
- Anropa `POST tickets/{ticketId}/done` för att markera en lapp `KLAR`. Serverlappar börjar i `LAGA`. Låt mockens hantering av `KOMMANDE` och automatisk aktivering av nästa rättgång stanna i mocken.
- Dryck finns i den sparade beställningen och notan. Köksflödet får endast matrader, även när mat och dryck ingår i samma skickning.
