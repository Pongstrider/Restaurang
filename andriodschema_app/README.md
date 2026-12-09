# Schemaappen – Storgatan

Android-app för personalens schemahantering på restaurang Storgatan.
Personalen kan se sina pass, lägga ut pass till kollegor och ta lediga pass – utan att chefen behöver godkänna.

## Teknik

- **Java** · Views (XML) · Material 3
- **MVVM**: ViewModel + LiveData
- **Hilt** för dependency injection
- **Retrofit** + Gson (REST)
- **SharedPreferences** för inloggningstoken
- minSdk 26 · targetSdk 35

## Köra appen

1. Öppna projektet i Android Studio.
2. Synka Gradle (File → Sync Project with Gradle Files).
3. Kör `app`-modulen på en emulator eller enhet (minst API 26).
4. Logga in med **erik@storgatan.se** / **storgatan** (alla anställda funkar, `<förnamn>@storgatan.se`).

Debug-appen använder REST-API:t som standard. Starta Payara och MariaDB innan du kör appen.

## API i emulatorn

1. `BASE_URL` är `http://10.0.2.2:8080/restaurang/api/`; adressen når datorns lokala Payara från Android-emulatorn.
2. Starta Payara med databasen ansluten till `jdbc/database`.
3. Synka Gradle och kör appen.
4. Logga in med en personals användarkonto. API-kontraktet finns i `docs/openapi.yaml`.

Appen kan växlas till FakeRepository genom att sätta `USE_FAKE_BACKEND` till `true` i debug-buildtypen.

## Projektstruktur

```
app/src/main/java/se/storgatan/schema/
├── di/              Hilt-moduler
├── data/
│   ├── fake/        FakeRepository med testdata
│   ├── remote/      Retrofit API, DTOs, interceptor, RemoteRepository
│   └── session/     SessionStore (SharedPreferences)
├── domain/          Modeller, repository-interfaces, felklasser, formatering
└── ui/
    └── screens/     login, myshifts, detail, release, available, confirmation, notifications
```

## Tester

```bash
./gradlew app:test
```

Enhetstester för FakeRepository, ShiftConflicts och ViewModels (Login, MyShifts, AvailableShifts).
