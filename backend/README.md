# Backend – Restaurang Storgatan

REST-API (Jakarta EE / Payara 7) för personalschema-appen.

## Teknik

- **Java 17** · Jakarta EE 11 · JAX-RS + JSON-B
- **Payara 7** applikationsserver
- **MariaDB** via JDBC (`@Resource(lookup = "jdbc/database")`)
- **Maven** byggsystem

## Bygga

```bash
mvn package
```

WAR-filen hamnar i `target/restaurang-1.0-SNAPSHOT.war`.

## Databas

Kör `src/main/resources/SQL/schema.sql` mot MariaDB för att skapa tabeller och testdata:

```bash
mysql -u root -p < src/main/resources/SQL/schema.sql
```

## JDBC-pool i Payara

### 1. MariaDB-drivrutin

Ladda ner MariaDB JDBC-drivrutin (t.ex. `mariadb-java-client-3.x.x.jar`) och placera den i:

```
<payara-installation>/glassfish/domains/domain1/lib/
```

Starta om Payara efter detta.

### 2. Skapa JDBC Connection Pool

```bash
asadmin create-jdbc-connection-pool \
  --datasourceclassname org.mariadb.jdbc.MariaDbDataSource \
  --restype javax.sql.DataSource \
  --property "url=jdbc\:mariadb\://localhost\:3306/restaurant_db:user=root:password=dittlösenord" \
  MariaDBPool
```

### 3. Skapa JDBC Resource

```bash
asadmin create-jdbc-resource --connectionpoolid MariaDBPool jdbc/database
```

### 4. Verifiera

```bash
asadmin ping-connection-pool MariaDBPool
```

## Deploy

```bash
asadmin deploy target/restaurang-1.0-SNAPSHOT.war
```

Appen nås på `http://localhost:8080/restaurang/api/`.

## API-endpoints

Alla endpoints utom `POST /auth/login` kräver headern `Authorization: Bearer <token>`.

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
| e-anders | Anders | anders@storgatan.se | MANAGER |
