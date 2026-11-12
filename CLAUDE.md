# TNote — ghid rapid (citește asta primul, NU tot codul)

Aplicație Android de notițe (Kotlin + Compose M3), strict Android, dark, telefon+tabletă, RO+EN, FĂRĂ permisiunea INTERNET.
Specificația completă + harta fișierelor: `docs/FEATURES.md`. Istoric: `CHANGELOG.md`.

## Stack
Kotlin 2.0.21 · AGP 8.7.3 · Gradle 8.9 · Compose BOM 2024.12.01 · Room 2.6.1 (+FTS4) · Hilt 2.52 (KSP) · DataStore · Glance 1.1.1 · WorkManager. minSdk 26, target/compile 35. Pachet `ro.tnote.app`.

## Build (mediu izolat, nimic global)
```
source ./env.sh            # JAVA_HOME, ANDROID_HOME, GRADLE_USER_HOME -> ./.toolchain
./gradlew :app:assembleDebug     # APK: app/build/outputs/apk/debug/
./gradlew :app:assembleRelease   # necesită keystore.properties (gitignored)
```
`.toolchain/` (JDK17, SDK, gradle) și `keystore.properties`/`*.jks` NU intră în git. Cheia de semnare = aceeași mereu, altfel update-ul peste versiunea veche eșuează.

## Structură `app/src/main/java/ro/tnote/app/`
- `data/db/` Entities.kt, Daos.kt, TNoteDatabase.kt (Room v1, schema exportată în `app/schemas`)
- `data/prefs/SettingsRepository.kt` (DataStore: temă, accent; de extins)
- `di/AppModule.kt` Hilt
- `ui/theme/Theme.kt` ThemeVariant + AccentColor + TNoteTheme
- `ui/navigation/TNoteRoot.kt` bară jos (telefon) / rail (tabletă)
- `ui/{notes,todo,calendar,settings}/` ecrane (notes/todo/calendar = placeholder deocamdată)
- viitor: `domain/` (use-case, recurență, formule), `alarm/`, `widget/`, `backup/`

## Convenții
- MVVM: Composable -> @HiltViewModel -> Repository/DAO (Flow). Fără logică în Composable.
- Stringuri doar în `res/values` + `res/values-ro`. Nu hardcoda texte.
- Notificările sunt GENERICE (nu arată titluri). Tap -> deep link la element.
- Fără servicii permanente: se programează doar următoarea apariție (AlarmManager), reprogramare la BOOT/TIME_SET.
- Schimbi schema Room -> bump `version` + Migration + test. Nu folosi `fallbackToDestructiveMigration`.
- Backup automat în folder SAF ales de utilizator, FĂRĂ criptare (decizie utilizator). Format `.tnote` = ZIP(data.json + attachments/).

## Starea curentă
Etapa 1 gata (schelet, temă, navigare, DB). Urmează: 2 Note, 3 Todo+alarme, 4 Calendar, 5 Settings, 6 Backup/export, 7 Widgeturi, 8 Release.
