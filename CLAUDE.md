# TNote — ghid rapid (citește asta primul, NU tot codul)

Aplicație Android de notițe (Kotlin + Compose M3), strict Android, dark, telefon+tabletă, RO+EN, FĂRĂ permisiunea INTERNET.
Specificația completă + harta fișierelor: `docs/FEATURES.md`. Istoric: `CHANGELOG.md`.

## Stack
Kotlin 2.0.21 · AGP 8.7.3 · Gradle 8.9 · Compose BOM 2024.12.01 · Room 2.6.1 (+FTS4) · Hilt 2.52 (KSP) · DataStore · Glance 1.1.1 · WorkManager. minSdk 26, target/compile 35. Pachet `ro.tnote.app`.

## Build (mediu izolat, nimic global)
```
source ./env.sh            # JAVA_HOME, ANDROID_HOME, GRADLE_USER_HOME -> ./.toolchain
./gradlew :app:assembleDebug     # APK: app/build/outputs/apk/debug/
./gradlew :app:assembleRelease   # semnat; keystore/tnote-release.jks + keystore.properties (gitignored, SALVEAZĂ-LE; vezi docs/RELEASE.md)
```
`.toolchain/` (JDK17, SDK, gradle) și `keystore.properties`/`*.jks` NU intră în git. Cheia de semnare = aceeași mereu, altfel update-ul peste versiunea veche eșuează.

## Structură `app/src/main/java/ro/tnote/app/`
- `data/db/` Entities.kt, Daos.kt, TNoteDatabase.kt (Room v1, schema exportată în `app/schemas`)
- `data/prefs/SettingsRepository.kt` (DataStore: temă, accent; de extins)
- `di/AppModule.kt` Hilt
- `ui/theme/Theme.kt` ThemeVariant + AccentColor + TNoteTheme
- `ui/navigation/TNoteRoot.kt` bară jos (telefon) / rail (tabletă)
- `domain/blocks/` Block, Spans, BlockCodec, NoteText(export/căutare) · `domain/formula/SheetEvaluator.kt`
- `data/NotesRepository.kt`, `data/AttachmentStore.kt`
- `ui/notes/` NotesScreen (listă+2 panouri), NoteEditor, EditorViewModel (undo/autosave), TableBlock, TrashScreen
- `ui/{todo,calendar,settings}/` (todo/calendar = placeholder)
- `alarm/` AlarmScheduler, AlarmReceiver(+BootReceiver), AlarmService, AlarmActivity, Notifications, DeepLink · `domain/alarm/AlarmTime.kt`
- `domain/calendar/` Recurrence, CalendarSchedule, RoHolidays, DayQuery, Ics · `data/CalendarRepository.kt` · `ui/calendar/` (CalendarScreen, MonthView, DayView, TaskEditor, CalendarViewModel)
- `data/TodoRepository.kt`, `ui/todo/` (TodoScreen, TodoViewModel, AlarmDialog), `ui/common/Dialogs.kt` (ReminderDialog)
- `security/AppLock.kt` · `domain/security/PinHasher.kt` · `ui/security/LockScreen.kt` · `ui/settings/` (SettingsScreen, SettingsViewModel) · `alarm/OemSettings.kt` · `data/CategoryRepository.kt`
- `data/backup/` BackupData, BackupCodec, BackupService, PdfExporter, RestoreEvents · `backup/` BackupScheduler, BackupWorker · `ui/backup/` (BackupViewModel, BackupUi)
- `share/ShareIntake.kt` · `tile/NewNoteTileService.kt` · `domain/calendar/IcsParser.kt` · `ui/calendar/WeekAgenda.kt` · `ui/notes/{Templates,ArchiveScreen}.kt`
- `widget/` NoteWidget, TodoWidget, TodayWidget, MonthWidget, WidgetCommon (WTheme, acțiuni, WidgetUpdater), WidgetConfig · `res/xml/widget_*_info.xml`, `backup/`, `security/`

## Convenții
- MVVM: Composable -> @HiltViewModel -> Repository/DAO (Flow). Fără logică în Composable.
- Stringuri doar în `res/values` + `res/values-ro`. Nu hardcoda texte.
- Notificările sunt GENERICE (nu arată titluri). Tap -> deep link la element.
- `NoteDao.updateContent` actualizează doar conținutul (nu pinned/reminderAt): nu folosi `update(entity)` pe notițe din editor.
- Calendar: bifat/sărit se ține în `task_occurrence` (nu în `task.done`). Orice modificare de task/ocurență => `AlarmScheduler.scheduleCalendarTask(id)`.
- Blocare: `AppLock` (singleton) e sursa de adevăr; overlay `LockScreen` peste `TNoteRoot` în MainActivity. Coșul folosește același `LockScreen` ca poartă.
- Backup: orice schimbare de schemă/entități => actualizează `BackupCodec` (+ `FORMAT_VERSION` dacă nu e compatibil) și `BackupCodecTest`. Fișierul e necriptat.
- Widgeturi: datele se încarcă în `provideGlance` (snapshot); actualizarea vine din `WidgetUpdater`. Acțiunile (bifare, ochi, lună) sunt `ActionCallback` în WidgetCommon.kt.
- UI: folosește componentele din `ui/common/Components.kt` și `T.colors`; un ecran de detaliu/editor setează `Chrome.hideNav`; listele lasă jos `LocalNavInset.current`; antetele folosesc `statusBarsPadding()`.
- Fără servicii permanente: se programează doar următoarea apariție (AlarmManager), reprogramare la BOOT/TIME_SET.
- FTS: NU folosi `@Insert(REPLACE)` pe `note` (ocolește trigger-ele). Folosește insert/update.
- Schimbi schema Room -> bump `version` + Migration + test. Nu folosi `fallbackToDestructiveMigration`.
- Backup automat în folder SAF ales de utilizator, FĂRĂ criptare (decizie utilizator). Format `.tnote` = ZIP(data.json + attachments/).

## Starea curentă
Etapele 1-8 + extra + redesign gata (v1.2.0 release semnat, vezi `docs/RELEASE.md`). Rămas doar drag&drop. Anterior: 8 Release semnat + optimizare (R8) + pachet „extra” (arhivă, șabloane, share către TNote, scurtături, vedere săptămână/agendă, import .ics).
