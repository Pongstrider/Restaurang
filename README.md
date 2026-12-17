# Restaurang – Storgatan

Personalschema med Android-app, REST-API och administrationswebb.

## Backend

Backend körs som en WAR på **Payara 7** och använder **MySQL 8**. JDBC-resursen ska heta `jdbc/database`.

Följ [backend/README.md](backend/README.md) för MySQL-schema, JDBC-pool och driftsättning.

## Android-app

Android-appen använder REST-API:t i backend. Emulatorn når den lokala Payara-instansen via `http://10.0.2.2:8080/restaurang/api/`.

Se [andriodschema_app/README.md](andriodschema_app/README.md) för instruktioner.

## Övriga appar

| Mapp | App | Inloggning |
| --- | --- | --- |
| `andriodschema_app/` | Personalens schemaapp | Ja, personalkonto |
| `android-servitris/` | Servitrisappen: bord, beställningar och nota | Nej |
| `koksvy-app/` | Köksvyn: inkommande beställningar och "klar"-knapp | Nej |

Alla appar använder samma backend på `http://10.0.2.2:8080/restaurang/api/` i emulatorn. Servitris- och köksapparnas
endpoints (`bord`, `besok`, `tickets`) och `meny` kräver ingen inloggning. Allt under `admin/` kräver rollen ADMIN.
