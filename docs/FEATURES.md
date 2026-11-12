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
| Memento (notificare generică, icon, expirat altă culoare, deep link) | ⬜ etapa 3 (infrastructura de alarme). Iconița din card există deja (reminderAt) | alarm/ |
| Categorii/etichete pe notițe, filtrare | ⬜ etapa 5 (categoryId în DB) | |
| Arhivă, blocare per notiță, șabloane, partajare către TNote | ⬜ | |
| Export PDF, .tnote per notiță | ⬜ etapa 6 | |

Limitări cunoscute etapa 2: nu e testat pe dispozitiv; Backspace la început de bloc depinde de tastatură (există și Enter pe element gol pentru a ieși din listă); formatarea fără selecție se aplică pe tot blocul.

## Todo
| Funcție | Status | Unde |
|---|---|---|
| Schema liste + itemi (+ sub-taskuri parentId) | ✅ | Entities.kt, TodoDao |
| UI liste, bifat=tăiat, reorder, șterge bifate | ⬜ | ui/todo/ |
| Memento pe listă | ⬜ | alarm/ |
| Alarmă (sonerie, vibrație, volum, zile/dată, oră) full-screen | ⬜ | alarm/ |
| Export listă (text/md/clipboard/share) | ⬜ | |

## Calendar
| Funcție | Status | Unde |
|---|---|---|
| Schema task + recurență + ocurențe | ✅ | Entities.kt, CalendarDao |
| Vedere lună (indicatori nr. taskuri), swipe, alegere lună/an | ⬜ | ui/calendar/ |
| Vedere zi 00–23, mai multe taskuri/oră, all-day, durată, bifat | ⬜ | |
| Recurență: zilnic/săptămânal/lunar/anual/N zile, până la dată sau infinit | ⬜ | domain/recurrence |
| Notificare (implicit pe, la ora taskului sau oră aleasă) + alarmă cu offset | ⬜ | alarm/ |
| Vedere agendă + săptămână, sărbători RO (Paște ortodox), import .ics, export .ics | ⬜ | |

## Settings
| Funcție | Status | Unde |
|---|---|---|
| Teme dark (Graphite/AMOLED/Midnight/Forest/Plum) + 7 accente | ✅ | ui/theme/Theme.kt, ui/settings/ |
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
1 ✅ schelet · 2 ✅ Note · 3 Todo+alarme · 4 Calendar · 5 Settings · 6 Backup/export · 7 Widgeturi · 8 Optimizare+release semnat
