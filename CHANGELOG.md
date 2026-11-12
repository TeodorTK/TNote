# Changelog

## 1.2.0
- Redesign complet după mockup-ul aprobat: temă Grafit + accent, font de titluri Space Grotesk (inclus, offline), bară de navigare plutitoare ascunsă în editoare și când e deschisă tastatura, antete mari cu data, carduri noi pentru notițe (etichetă categorie, memento „Mâine 09:00”, secțiuni Fixate/Recente), editor cu etichete și bară de formatare plutitoare, Todo cu progres circular, bife rotunde și „Terminate” pliabil, calendar cu selector Lună/Săptămână/Agendă și panou al zilei, Setări pe sub-pagini, ecran de deblocare nou.
- Fix: textul fără culoare explicită apărea negru; iconițele barei de stare erau închise pe fundal închis; conținutul intra sub bara de stare.
- Testat pe emulator (release, R8): 13.000 de evenimente aleatorii fără crash.

## 1.1.1
- Fix crash la pornire când blocarea (PIN/amprentă) e activă: EditorViewModel folosea starea înainte de inițializare (verificat pe emulator Android 15, release build).
- Fix: scurtăturile de pe iconiță nu mai sunt tratate ca import de backup.
- Nou: verificare „Alarmă pe tot ecranul permisă” (Android 14+) în Alarme sigure; permisiunea de notificări se cere la prima pornire.
- Testat pe emulator: 19.000 de evenimente aleatorii fără crash; notificare calendar, alarmă (sunet USAGE_ALARM, amânare 5 min, ecran peste lockscreen, oprire).

## 1.1.0
- Pachet extra: arhivă, blocare pe notiță, șabloane, partajare către TNote (text/imagini/.tnote), scurtături + tile, calendar săptămână/agendă, import .ics, GitHub Actions.

## 1.0.0
- Etapa 8: build release semnat (R8, ~3,1 MB), reguli keep pentru Glance/WorkManager, lint curat. Fix: starea setărilor în dialogul de alarmă todo, permisiunea REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, deschiderea ecranelor OEM pe Android 11+, BootReceiver filtrează acțiunile.

## 0.x (etapele 1-7)
- Etapa 7: widgeturi Glance (Notiță, Todo cu bifare directă, Azi, Calendar lunar), redimensionabile, cu ascundere conținut, deep link spre aplicație.
- Etapa 6: format .tnote, backup automat în folder (WorkManager, 7 versiuni), restaurare/import (înlocuire sau îmbinare), prompt la prima pornire, export tot/PC/PDF/.tnote per notiță.
- Etapa 5: Setări complete (teme/accente, limbă, PIN + amprentă, blocare 5 min, coș protejat, ascundere în recents, sonerie/vibrație implicite, categorii cu filtru pe notițe, ecran alarme sigure pe producători).
- Etapa 4: calendar (lună cu swipe, zi cu axă de ore, taskuri toată ziua/cu durată, recurență zilnic/săptămânal/lunar/anual/N zile, notificare la oră aleasă, alarmă cu offset, bifare, categorii rapide, sărbători RO, export .ics).
- Etapa 3: liste Todo cu sub-taskuri, memento (notițe + liste, notificare generică, deep link), alarme (zile/dată, sonerie, vibrație, volum crescător, snooze 5 min, full-screen), reprogramare după boot. Fix: autosave-ul notițelor nu mai suprascrie pin/memento.
- Etapa 2: editor de notițe pe blocuri (format inline, liste, bife, imagini, documente, tabel cu formule), undo/redo, autosave, pin(15), sortare, căutare FTS, coș 30 zile, export text/MD, layout 2 panouri pe tabletă.
- Etapa 1: schelet Gradle/Compose/Hilt/Room, teme dark (5 variante + 7 accente), navigare adaptivă telefon/tabletă, schema DB, RO+EN.
