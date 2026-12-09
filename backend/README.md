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

Kör `src/main/resources/SQL/schema.sql` mot MySQL 8 för att skapa tabeller och testdata:

```bash
mysql -u root -p < src/main/resources/SQL/schema.sql
```

På en befintlig databas ska kolumnen för aktiva konton läggas till en gång före deploy:

```bash
mysql -u root -p < src/main/resources/SQL/upgrade_employee_active.sql
```

Konton som tas bort från adminwebben avaktiveras så att historiska pass och notiser bevaras. Konton med framtida pass behöver få passen omplanerade först.

## JDBC-pool i Payara

### 1. MySQL Connector/J

Installera MySQL Connector/J-drivrutinen i Payara, exempelvis `mysql-connector-j-9.x.x.jar`, i:

```
<payara-installation>/glassfish/domains/domain1/lib/
```

Starta om Payara efter detta.

### 2. Skapa JDBC Connection Pool

```bash
asadmin create-jdbc-connection-pool \
  --datasourceclassname com.mysql.cj.jdbc.MysqlDataSource \
  --restype javax.sql.DataSource \
  --property "url=jdbc\:mysql\://localhost\:3306/restaurant_db:user=root:password=dittlösenord" \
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

## Deploy

```bash
asadmin deploy target/restaurang-1.0-SNAPSHOT.war
```

Appen nås på `http://localhost:8080/restaurang/api/`.

## API-endpoints

Inloggning sker utan token. `POST /auth/login` är endast för personalappen och `POST /auth/admin-login` endast för adminwebben. Övriga endpoints kräver headern `Authorization: Bearer <token>`.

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
| e-anders | Anders | anders@storgatan.se | MANAGER |
