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
| Coș: 30 zile (purge la pornire + la deschiderea coșului), restaurare, ștergere definitivă, golire | ✅ | NotesRepository, TrashScreen.kt. Cere auth la etapa 5 |
| Căutare titlu+conținut, prefix, fără diacritice | ✅ | NotesRepository.observe, NoteText.searchText |
| Export notiță: copiază text/Markdown, partajează text, fișier .md | ✅ | domain/blocks/NoteText.kt, ui/common/Share.kt |
| Tabletă: listă + editor pe 2 panouri | ✅ | NotesScreen(twoPane) |
| Memento (notificare generică, icon, expirat altă culoare, deep link) | ✅ | EditorViewModel.setReminder, NoteEditor (clopoțel), NotesScreen card |
| Categorii/etichete pe notițe, filtrare | ⬜ etapa 5 (categoryId în DB) | |
| Arhivă, blocare per notiță, șabloane, partajare către TNote | ⬜ | |
| Export PDF, .tnote per notiță | ⬜ etapa 6 | |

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

## Settings
| Funcție | Status | Unde |
|---|---|---|
| Teme dark (Graphite/AMOLED/Midnight/Forest/Plum) + 7 accente | ✅ | ui/theme/Theme.kt, ui/settings/ |
| Notificare implicită calendar (comutator) | ✅ | SettingsRepository.calendarNotifyDefault |
| Amprentă/PIN (app + coș), blocare 5 min, ascunde în recents | ⬜ | security/ |
| Limbă (sistem / RO / EN) | 🚧 locales_config.xml există, UI lipsă | |
| Sonerie + vibrație implicite, notificare calendar implicită | ⬜ | |
| Categorii personalizate (nume+culoare) | ⬜ | |
| Backup auto în folder, restaurare la prima pornire, export/import tot | ⬜ | backup/ |
| Ecran optimizare baterie per producător (Xiaomi/Huawei/Samsung/OnePlus) | ⬜ | alarm/OemSettings |

## Widgeturi (Glance, redimensionabile, fără update periodic)
| Widget | Status |
|---|---|
| Notiță (alege notița, scroll, 👁 ascunde, tap deschide) | ⬜ |
| Todo (alege lista, scroll, bifează direct, 👁) | ⬜ |
| Azi din calendar (scroll, 👁, tap -> ziua) | ⬜ |
| Calendar lunar (nr. taskuri/zi, ◀ ▶, tap zi) | ⬜ |

## Etape
1 ✅ schelet · 2 ✅ Note · 3 ✅ Todo+alarme+mementouri · 4 ✅ Calendar · 5 Settings · 6 Backup/export · 7 Widgeturi · 8 Optimizare+release semnat
