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

## Note
| Funcție | Status | Unde |
|---|---|---|
| Schema DB notițe, FTS4, coș (deletedAt) | ✅ | data/db/Entities.kt, Daos.kt (NoteDao) |
| Editor pe blocuri (paragraf+format, H1-3, bule, numerotat, checkbox, imagine, document, separator, tabel, indentare) | ⬜ | ui/notes/ + domain/blocks |
| Tabel cu formule (=A1+B2*3, SUM/AVG/MIN/MAX) | ⬜ | domain/formula |
| Undo/Redo, autosave | ⬜ | ui/notes |
| Pin max 15 | ⬜ | NoteDao.pinnedCount |
| Sortare (modificare/creare/titlu/manual) | ⬜ | NoteDao + ui |
| Coș 30 zile + ștergere definitivă (cere auth) | ⬜ | NoteDao.purgeTrashBefore + WorkManager |
| Căutare titlu+conținut (fără diacritice) | 🚧 | NoteDao.search |
| Memento (notificare generică, icon, expirat altă culoare, deep link) | ⬜ | alarm/ |
| Categorii, culoare/etichetă, arhivă, blocare per notiță, șabloane | ⬜ | |
| Partajare către TNote (text/poze) | ⬜ | manifest intent-filter |
| Export notiță: clipboard, .md, PDF, .tnote | ⬜ | backup/export |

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
1 ✅ schelet · 2 Note · 3 Todo+alarme · 4 Calendar · 5 Settings · 6 Backup/export · 7 Widgeturi · 8 Optimizare+release semnat
