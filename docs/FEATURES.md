# TNote — specificație + harta funcțiilor

Legendă status: ✅ gata · 🚧 parțial · ⬜ de făcut. „Unde" = fișierul/clasa de modificat.

## Decizii (de la utilizator)
- Doar Android (min 8.0/API 26), telefon + tabletă, dark. Fără Google Play Services (merge pe Huawei).
- Backup automat în folder ales (SAF), NECRIPTAT. Export `.tnote` (ZIP: data.json + attachments/).
- Notificări GENERICE peste tot (memento, alarmă todo, task calendar). Tap = deschide elementul.
- Repo privat: github.com/TeodorTK/TNote. Cheia de semnare nu intră în git.
- Limbi: RO + EN (implicit limba telefonului, schimbabil din Setări).
- Un task calendar: 1 categorie, 1 alarmă (atunci/5/10/15 min/1h/2h/1z/2z înainte), 1 notificare (la ora taskului sau la oră aleasă).
- Alarmă: amânare 5 min, volum crescător opțional, sună și pe silențios. Blocare auto după 5 min; conținut ascuns în recents. Widgeturile NU cer amprenta.

## Arhitectură
MVVM + Clean (ui/domain/data), 1 Activity, Compose M3, Room+FTS4, DataStore, Hilt, Glance, WorkManager, AlarmManager.setAlarmClock. WindowSizeClass: bară jos (compact) / rail (medium+).

## Note (etapa 2)
| Funcție | Status | Unde |
|---|---|---|
| Schema DB notițe + FTS4 + coș (deletedAt), proiecție `NoteListItem` (fără JSON greu) | ✅ | data/db/Entities.kt, Daos.kt (NoteDao) |
| Model blocuri + JSON | ✅ | domain/blocks/Block.kt, BlockCodec.kt |
| Format inline (B/I/U/S, culoare, evidențiere) pe span-uri | ✅ | domain/blocks/Spans.kt, ui/notes/RichText.kt. Fără selecție = tot blocul |
| Editor: paragraf, H1-3, buline, numerotat, checkbox (tăiat), indentare, Enter/Backspace ca în liste | ✅ | ui/notes/NoteEditor.kt, EditorViewModel.kt |
| Imagini + documente (copiate în filesDir/attachments, deschise via FileProvider) | ✅ | data/AttachmentStore.kt, NoteEditor.kt |
| Tabel + formule (=A1+B2*3, SUM/AVG/MIN/MAX/COUNT, intervale, #DIV/0 #CYCLE) | ✅ | domain/formula/SheetEvaluator.kt, ui/notes/TableBlock.kt (+teste) |
| Undo/Redo (100 pași, tastarea grupată 1s), autosave 600ms + la ieșire | ✅ | EditorViewModel |
| Pin max 15 | ✅ | NotesRepository.togglePin |
| Sortare: modificare/creare/titlu/manual (manual = mută sus/jos din meniu long-press) | ✅ | NotesViewModel, DataStore `notes_sort`. Drag&drop NU e făcut |
| Coș: 30 zile (purge la pornire + la deschiderea coșului), restaurare, ștergere definitivă, golire; cere PIN/amprentă | ✅ | NotesRepository, TrashScreen.kt |
| Căutare titlu+conținut, prefix, fără diacritice | ✅ | NotesRepository.observe, NoteText.searchText |
| Export notiță: copiază text/Markdown, partajează text, fișier .md | ✅ | domain/blocks/NoteText.kt, ui/common/Share.kt |
| Tabletă: listă + editor pe 2 panouri | ✅ | NotesScreen(twoPane) |
| Memento (notificare generică, icon, expirat altă culoare, deep link) | ✅ | EditorViewModel.setReminder, NoteEditor (clopoțel), NotesScreen card |
| Categorii pe notițe + filtrare | ✅ | NotesViewModel, NoteEditor |
| Arhivă, blocare per notiță, șabloane, partajare către TNote, scurtături/tile | ⬜ pachet „extra” | |
| Export PDF și .tnote per notiță | ✅ | PdfExporter, EditorViewModel |

Limitări cunoscute etapa 2: nu e testat pe dispozitiv; Backspace la început de bloc depinde de tastatură (există și Enter pe element gol pentru a ieși din listă); formatarea fără selecție se aplică pe tot blocul.

## Todo (etapa 3)
| Funcție | Status | Unde |
|---|---|---|
| Liste + itemi, sub-taskuri (parentId), bifat=tăiat, bifatele jos | ✅ | data/TodoRepository.kt, ui/todo/TodoViewModel.kt, TodoScreen.kt |
| Reordonare (mută sus/jos între frați din meniul item), indent/outdent, șterge bifate | ✅ | TodoRepository.move/indent/outdent/clearDone. Fără drag&drop |
| Memento pe listă (notificare generică, iconiță, expirat roșu, deep link) | ✅ | ui/common/Dialogs.kt (ReminderDialog), alarm/ |
| Alarmă pe listă: oră, zile săptămână sau dată, sonerie, vibrație (5 tipare), volum, volum crescător, snooze 5 min, ecran full-screen generic | ✅ | ui/todo/AlarmDialog.kt, alarm/AlarmService.kt, AlarmActivity.kt, domain/alarm/AlarmTime.kt |
| Export listă (Markdown clipboard, text, fișier .md) | ✅ | TodoRepository.export |
| Tabletă 2 panouri | ✅ | TodoScreen(twoPane) |

## Alarme / memento (infrastructură, etapa 3)
- `alarm/AlarmScheduler.kt`: programează DOAR următoarea apariție. Alarmă = `setAlarmClock`, memento = `setExactAndAllowWhileIdle` (fallback inexact). PendingIntent unic prin data URI `tnote://alarm/<kind>/<id>`.
- `alarm/AlarmReceiver.kt` (declanșare) + `BootReceiver` (boot, TIME_SET, TIMEZONE, MY_PACKAGE_REPLACED -> `rescheduleAll`).
- `alarm/AlarmService.kt`: foreground (mediaPlayback) doar cât sună, max 5 min; MediaPlayer pe USAGE_ALARM (sună și pe silențios), vibrație, volum crescător. La declanșare reprogramează următoarea apariție (zile) sau dezactivează alarma unică.
- `alarm/Notifications.kt`: canale `reminders`/`alarm`, texte generice. `alarm/DeepLink.kt`: tap pe notificare -> tab + element.
- Memento notițe: `NotesRepository.setReminder`, buton clopoțel în editor; coșul anulează mementoul.
- Android 13+: POST_NOTIFICATIONS cerut la deschiderea dialogului de memento/alarmă.
- ⬜ Ecran per producător pentru optimizare baterie (etapa 5). ⬜ Sonerie/vibrație implicite din Setări (etapa 5; acum default = alarma sistemului, vibrație Standard).

## Calendar (etapa 4)
| Funcție | Status | Unde |
|---|---|---|
| Schema task + recurență + ocurențe (bifat/sărit per zi în `task_occurrence`) | ✅ | Entities.kt, CalendarDao |
| Vedere lună: swipe (pager ±100 ani), alegere lună/an, „Azi”, indicatori puncte sau `n/total`, prima zi a săptămânii după locale | ✅ | ui/calendar/MonthView.kt, CalendarScreen.kt |
| Vedere zi: secțiune „toată ziua” + axă 00–23, mai multe taskuri/oră, tap pe oră = task nou la ora aceea, bifare, iconițe repetare/alarmă/notificare | ✅ | ui/calendar/DayView.kt |
| Editor task: titlu, descriere, dată, toată ziua, start/sfârșit, categorie (o singură), repetare, notificare, alarmă | ✅ | ui/calendar/TaskEditor.kt |
| Recurență: zilnic, săptămânal (zile), lunar (clamp la ultima zi), anual (29 feb -> 28), la N zile; până la dată sau la nesfârșit; ștergere „doar această apariție” / toate | ✅ | domain/calendar/Recurrence.kt (+teste) |
| Notificare (implicit pornită, setare globală; la ora taskului sau la o oră aleasă în ziua respectivă; toată ziua = 09:00 dacă nu e oră aleasă) | ✅ | domain/calendar/CalendarSchedule, AlarmScheduler.scheduleCalendarTask |
| Alarmă cu offset: atunci/5/10/15 min/1h/2h/1 zi/2 zile înainte (sonerie și vibrație implicite) | ✅ | AlarmService (EXTRA_CAL_ID), Kind.CAL_ALARM/CAL_SNOOZE |
| Bifat = nu mai notifică acea apariție; se reprogramează următoarea | ✅ | CalendarRepository.setDone |
| Sărbători legale RO (Paște ortodox calculat offline), vizibile doar când limba e română | ✅ | domain/calendar/RoHolidays |
| Export: ziua ca text, ziua/taskul ca .ics (cu RRULE) | ✅ | domain/calendar/Ics, CalendarScreen |
| Tabletă: lună + zi alăturat | ✅ | CalendarScreen(twoPane) |
| Vedere agendă și săptămână, import .ics | ⬜ (rămase din ideile extra) | |
| Gestionare categorii (editare/ștergere/culori) | ⬜ etapa 5 (acum: creare rapidă din editorul de task) | |
| Sonerie/vibrație implicite din Setări pentru alarmele calendarului | ⬜ etapa 5 | |

## Settings (etapa 5)
| Funcție | Status | Unde |
|---|---|---|
| Teme dark (Graphite/AMOLED/Midnight/Forest/Plum) + 7 accente | ✅ | ui/theme/Theme.kt, ui/settings/SettingsScreen.kt |
| Blocare PIN 4–8 cifre (hash PBKDF2+sare), amprentă opțională, blocare la pornire și după 5 min în fundal, 5 greșeli => 30 s pauză | ✅ | security/AppLock.kt, domain/security/PinHasher.kt, ui/security/LockScreen.kt |
| Coșul cere PIN/amprentă de fiecare dată când se deschide (dacă blocarea e activă) | ✅ | NotesScreen (showTrash) |
| Ascunde conținutul în recents (API 33+: setRecentsScreenshotEnabled; sub 33: FLAG_SECURE, blochează și capturile) | ✅ | MainActivity.applyRecentsPrivacy |
| Limbă: telefon / RO / EN (AppCompatDelegate.setApplicationLocales, persistat prin AppLocalesMetadataHolderService) | ✅ | SettingsScreen, AndroidManifest |
| Sonerie + vibrație implicite (folosite la liste noi și la alarmele din calendar) | ✅ | SettingsRepository, AlarmService, AlarmDialog |
| Notificare implicită calendar | ✅ | SettingsRepository.calendarNotifyDefault |
| Categorii (creare/redenumire/culoare/ștergere), pe notițe (meniu editor, filtru în listă, punct colorat pe card) și pe taskuri calendar | ✅ | data/CategoryRepository.kt, NotesViewModel.categoryFilter |
| Ecran „Alarme sigure”: stare notificări / alarme exacte / optimizare baterie + deschide pornirea automată a producătorului (Xiaomi, Huawei, Samsung, OnePlus, Oppo, Vivo) | ✅ | alarm/OemSettings.kt |
| Format `.tnote` = ZIP (`manifest.json`, `data.json` versionat, `attachments/`), necriptat (decizie utilizator) | ✅ | data/backup/BackupCodec.kt, BackupService.kt (+teste codec) |
| Backup automat în folder ales (SAF, rămâne după dezinstalare): la prima modificare peste 2 min (grupat) + zilnic; ultimele 7 versiuni `tnote-backup-<data>.tnote` | ✅ | backup/BackupScheduler.kt (InvalidationTracker + WorkManager), BackupWorker.kt, BackupService.backupToFolder |
| Restaurare: din folder (listă backupuri) sau din fișier; „Înlocuiește tot” (păstrează id-urile) sau „Adaugă la cele curente” (id-uri noi, categorii îmbinate după nume); reprogramează alarmele; reset UI | ✅ | BackupService.restoreReplace/importMerge, ui/backup/ |
| Prompt la prima pornire cu baza goală („Restaurezi datele?”) | ✅ | ui/backup/BackupUi.kt (FirstRunPrompt), AppViewModel |
| Export tot (.tnote), partajare backup, export pentru PC (ZIP: notes/*.md cu atașamente, todo/*.md, calendar.ics, data.json) | ✅ | BackupService.exportForPc |
| Setările (temă, accent, sortare, notificare calendar, vibrație) intră în backup; PIN și amprenta NU | ✅ | SettingsRepository.exportable/applyExported |
| Notiță: partajare .tnote (import în alt TNote) și PDF | ✅ | EditorViewModel.exportTnote/exportPdf, data/backup/PdfExporter.kt |
| Deschidere directă a fișierelor .tnote din alte aplicații (intent-filter) | ⬜ | |

## Widgeturi (etapa 7, Jetpack Glance)
Toate: redimensionabile pe orizontală și verticală (fără limită maximă; minimul e dat de `minResize*` din `res/xml/widget_*_info.xml`, aprox. 2x2 celule, calendarul 3x3, iar lansatorul limitează maximul după ecran), temă și accent luate din aplicație, fără actualizări periodice. Se reîmprospătează doar când se schimbă datele (`WidgetUpdater` + InvalidationTracker, debounce 0,8 s) și la miezul nopții (o alarmă inexactă/zi, doar dacă există widgeturile Azi/Lună). Ochiul 👁 din antet ascunde conținutul (inclusiv titlul) și rămâne salvat per widget; nu cere amprenta.
| Widget | Funcții | Unde |
|---|---|---|
| Notiță | alegi notița la adăugare (reconfigurabil), conținut derulabil (titluri, liste, bife, tabele evaluate), ochi, tap -> notița în aplicație | widget/NoteWidget.kt, WidgetConfig.kt |
| Todo | alegi lista, derulabil, bifezi/debifezi direct, sub-taskuri, ochi, tap pe titlu -> lista | widget/TodoWidget.kt |
| Azi | taskurile zilei curente, derulabil, bifare directă, culoare categorie, ochi, tap -> ziua în calendar | widget/TodayWidget.kt |
| Calendar lunar | grila lunii cu nr. de taskuri nebifate/zi (sau ✓), ◀ ▶ pentru luni, tap pe titlu = luna curentă, tap pe zi -> ziua în aplicație, dimensiuni text adaptate la mărime, sărbători RO | widget/MonthWidget.kt |
Infrastructură: `widget/WidgetCommon.kt` (WTheme, WKeys, acțiuni, WidgetUpdater, MidnightReceiver, EntryPoint Hilt), `DeepLink.TYPE_DAY` (id = epochDay).
Verificarea pe dispozitiv a layoutului pe diferite dimensiuni e încă de făcut.

## Etape
1 ✅ schelet · 2 ✅ Note · 3 ✅ Todo+alarme+mementouri · 4 ✅ Calendar · 5 ✅ Settings · 6 ✅ Backup/export · 7 ✅ Widgeturi · 8 ✅ Optimizare+release semnat (v1.0.0, vezi docs/RELEASE.md)

## Etapa 8 – release
APK semnat (v2 scheme), R8 + shrink resources, ~3,1 MB, lint curat (0 erori). Detalii în `docs/RELEASE.md`.

## Pachetul „extra” (v1.1.0)
| Funcție | Unde |
|---|---|
| Arhivă (meniu card/editor, ecran Arhivă din listă, dezarhivare) | NotesRepository.setArchived, ui/notes/ArchiveScreen.kt |
| Blocare pe notiță: cere PIN/amprentă la deschidere (necesită PIN activ), fără previzualizare/conținut în listă și căutare (doar titlul), widget-ul o ascunde | EditorViewModel.toggleLock/needsAuth, NotesRepository.setLocked, NotesScreen (poartă LockScreen) |
| Șabloane (Goală, Ședință, Listă de cumpărături, Jurnal) la „Notiță nouă” | ui/notes/Templates.kt |
| Partajare către TNote: text (cu subiect ca titlu), imagini (una/mai multe); fișiere .tnote (SEND octet-stream sau VIEW) -> dialog de import | share/ShareIntake.kt, AndroidManifest (intent-filters), MainActivity |
| Scurtături pe iconiță (Notiță/Listă/Task nou) și tile Quick Settings „Notiță nouă” | res/xml/shortcuts.xml, tile/NewNoteTileService.kt, DeepLink.TYPE_NEW_* |
| Calendar: vedere Lună / Săptămână / Agendă (120 zile) | ui/calendar/WeekAgenda.kt, CalendarScreen (mode) |
| Import .ics (SUMMARY, DESCRIPTION, DTSTART/DTEND, UTC->local, toată ziua, RRULE zilnic/săptămânal/lunar/anual/INTERVAL/UNTIL/COUNT) | domain/calendar/IcsParser.kt (+teste), BackupViewModel.importIcs |
| GitHub Actions: teste + APK debug; release semnat doar dacă există secretele `KEYSTORE_BASE64` și `KEYSTORE_PASSWORD` | docs/ci/build.yml (de copiat manual în .github/workflows/) |

## Încă nefăcut
Drag & drop pentru ordinea manuală a notițelor/itemilor (există „Mută sus/jos” din meniu). Vedere săptămână cu coloane pe tabletă (acum lista de zile).

## Design (v1.2.0)
Mockup aprobat: https://claude.ai/artifact/CuqpYpeYmfJfnBPLto2Cxt (7 ecrane).
| Element | Unde |
|---|---|
| Tokeni: culori (`T.colors`: border, muted, faint, onAccent, reminder, sheet), font titluri `Display` (Space Grotesk, res/font), forme rotunjite | ui/theme/Theme.kt |
| Componente comune: ScreenHeader, SquareIconButton, TCard, SectionLabel, Pill, Tag, RoundCheck, SearchField, ProgressRing, reminderLabel, `Chrome.hideNav` | ui/common/Components.kt |
| Bară de navigare plutitoare + `LocalNavInset` (spațiu jos pentru liste/FAB) | ui/navigation/TNoteRoot.kt |
| Calendar: panou al zilei = listă (oră + card colorat), nu axă 00–23 | ui/calendar/DayView.kt (DayList, TaskChip) |
| Setări pe sub-pagini (security, language, alarms, categories, backup, reliable) | ui/settings/SettingsScreen.kt (`page`) |
