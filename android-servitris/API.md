# Datalager för servitrisappen

Androids Compose-vyer har egna visningsmodeller och hårdkodade listor i
`MainActivity.kt`. Backend har `GET /hello-servlet` (HTML), en JSF-böna för
meddelanden (`MessageLister`) och JPA-exempelmodellerna `Message` och `TableName`.
Det finns inga REST-endpoints eller backendmodeller för restaurangbord, meny
eller beställningar i den undersökta koden.

## Anslut vyerna

Skapa en `FakeRestaurantRepository` och behåll samma instans för de vyer som
delar beställningar, exempelvis genom att injicera den som
`RestaurantRepository` i en ViewModel. All data i den implementationen är
testdata. Nya beställningar sparas i minnet under instansens livstid.

Använd till exempel `dataRequest { repository.getTables() }` för att få
`Loading` följt av `Success` eller `Error`. Samla flödet från en livscykelbunden
korutin och mappa datamodellerna till befintliga visningsmodeller. För att
skicka en beställning, samla `dataRequest { repository.createOrder(order) }`
en gång per användarhändelse. En ny insamling kör operationen igen.

När backendgruppen har fastställt kontraktet implementerar ni
`RestaurantRepository` med `PayaraHttpClient(baseUrl)` och mappar JSON i den
implementationen. Byt sedan vilken repository-instans som injiceras.
Basadressen sätts där klienten skapas och ska inkludera Payaras
applikationskontext och eventuellt API-prefix. Exempel för HTTPS:
`https://payara.example/antons-skafferi/api/v1/`. För lokal Payara med HTTP
behöver en utvecklingsvariant tillåta klartexttrafik eftersom Android annars
blockerar den som standard för appens målversion.

## Förslag till API-kontrakt att diskutera

Sökvägarna är relativa till Payaras applikationskontext. Föreslagna svar
och POST-data använder `application/json` i UTF-8.

| Metod och sökväg | Lyckat svar |
| --- | --- |
| `GET /api/v1/tables` | `200 OK` med en lista över bord |
| `GET /api/v1/menu` | `200 OK` med en lista över menyrätter |
| `GET /api/v1/tables/{tableId}/orders` | `200 OK` med beställningar för bordet |
| `POST /api/v1/orders` | `201 Created` med den skapade beställningen inklusive serverns id |

Bord, svar från GET:

```json
[{"id":2,"name":"Bord 02","seats":4,"status":"OCCUPIED"}]
```

Statusvärden: `AVAILABLE`, `OCCUPIED`, `ATTENTION`.

Meny, svar från GET. `priceOre` är priset i svenska ören:

```json
[{"id":1,"name":"Husets lemonad","description":"Citron och mynta","category":"DRINK","priceOre":4500}]
```

Kategorier: `DRINK`, `STARTER`, `MAIN`, `DESSERT`.

Beställning, begäran vid POST:

```json
{"tableId":2,"lines":[{"menuItemId":1,"quantity":2}]}
```

Beställning, svar vid POST:

```json
{"id":12,"tableId":2,"lines":[{"menuItemId":1,"quantity":2}]}
```

GET för beställningar returnerar en lista av samma objekt. Tomma listor
returneras som `[]`. Föreslagna felsvar är `400 Bad Request` för ogiltig JSON,
tomma beställningar eller ogiltiga orderrader och `404 Not Found` för
ett okänt bord. Servern validerar meny-id och kräver positivt antal.

```json
{"code":"INVALID_ORDER","message":"Antal måste vara större än noll."}
```
