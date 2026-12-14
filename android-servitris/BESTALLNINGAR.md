# Beställningar, besök och kökskö

Servitrisappen sparar varje skickning som en egen beställning för ett bord och ett besök. Raderna lagrar rättens id, namn, kategori, enhetspris i kronor, antal och val vid skickningstillfället. En nota summerar alla sparade rader för besöket, inklusive dryck.

## Lokal uppsättning

Kör den gemensamma filen `backend/src/main/resources/SQL/init.sql` enligt [MENY.md](MENY.md). Filen skapar eller uppgraderar schemat för både meny och beställningar och läser in menyn i samma körning. Använd befintlig MariaDB-instans och Payara-domän.

Migreringen kompletterar databasgruppens `bestallningar`. Äldre orderhuvuden behålls och kan sakna besök. `bord` innehåller 12 bord, `bordsbesok` har en unik nyckel för aktivt bord, `bestallningsrader` lagrar historiska priser och `kokslappar` lagrar kökets status per rättgång. `bestallningsanrop` låser varje request-id under transaktionen och sparar dess koppling till ordern. Samma SQL kan köras igen.

Bygg WAR-filen med `mvnw.cmd package` i `backend`. Distribuera `target/weather_app-1.0-SNAPSHOT.war` i befintlig Payara med `deploy --force=true --contextroot restaurang`. Resursen `jdbc/database` använder samma pool och lösenordsalias `restaurant-db` som menyn. Bygg Android med `:app:assembleDebug`.

## REST-API

Basadress på värddatorn är `http://localhost:8080/restaurang/api/`. På emulatorn är den `http://10.0.2.2:8080/restaurang/api/`.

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

Vid uteblivet svar sparar Android varukorgen och begäran lokalt. **Försök skicka igen** skickar samma request-id och innehåll även efter appomstart. Vid `VISIT_CLOSED` avslutas återförsöksläget och de oskickade raderna ligger kvar på sitt gamla besök tills användaren tar bort dem. **Avsluta besök** kontrollerar lokala oskickade och osäkra rader. Payara kontrollerar öppna kökslappar. Avslutet frigör bordet och behåller notan i besökets historik.

## Anpassa köksappens repository

- Hämta `GET tickets` i köksappens befintliga `OrderRepository`. Lapparna kommer äldst först enligt orderns skapandetid, order-id och lapp-id. Filtrera på status utan att sortera om kön.
- Mappa `id`, `orderId`, `table`, `course`, `state`, `orderedAt`, `firedAt` och `doneAt` till `Ticket`. Tidpunkterna anges i millisekunder sedan Unix-epoken. Visa `orderedAt` som beställningstid.
- Mappa `dishes` från `namn`, `antal`, `stekgrad`, `tillbehor` och `kommentar` till `Dish` och dess portionsval. Ett valt alternativ på raden gäller radens alla exemplar.
- Anropa `POST tickets/{ticketId}/done` för att markera en lapp `KLAR`. Serverlappar börjar i `LAGA`. Låt mockens hantering av `KOMMANDE` och automatisk aktivering av nästa rättgång stanna i mocken.
- Dryck finns i den sparade beställningen och notan. Köksflödet får endast matrader, även när mat och dryck ingår i samma skickning.
