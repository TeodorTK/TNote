# TNote – release, instalare, actualizare

## Build release semnat
```
source ./env.sh
./gradlew :app:assembleRelease      # -> app/build/outputs/apk/release/app-release.apk (semnat, R8)
```
Cheia de semnare: `keystore/tnote-release.jks` + parolele în `keystore.properties` (ambele în `.gitignore`, NU intră în git).
**Fă copie a acestor două fișiere într-un loc sigur (stick, manager de parole).** Fără aceeași cheie, o versiune nouă NU se instalează peste cea veche (Android refuză), iar datele s-ar pierde la dezinstalare. Amprenta certificatului (SHA-256): `c0acc4a49196357f6be77fd3dad8e19e5a4478e0ae0ff29ceceb2ecbdef31fc5`.

## Instalare pe telefon (fără magazin de aplicații)
1. Copiază `dist/TNote-1.1.1.apk` pe telefon (cablu, AirDrop-alternativă, cloud).
2. Deschide fișierul și permite „Instalare din surse necunoscute” pentru aplicația cu care îl deschizi.
3. La prima pornire acceptă notificările. Din Setări → „Alarme sigure” permite alarmele exacte și dezactivează optimizarea bateriei (important pe Xiaomi/Huawei/Samsung/OnePlus).
Prin ADB: `adb install -r dist/TNote-1.1.1.apk`.

## Actualizare
Crește `versionCode` (și `versionName`) în `app/build.gradle.kts`, rulează `assembleRelease` cu **aceeași cheie**, instalează peste versiunea veche. Datele rămân. Dacă schimbi schema Room: bump `version` + Migration (nu există fallbackToDestructiveMigration).

## Reinstalare / telefon nou
Setări → Backup: alege un folder (ex. `Documents/TNote`); backupurile (`tnote-backup-*.tnote`) rămân acolo și după dezinstalare. La prima pornire aplicația propune restaurarea.

## R8 / depanare
`dist/mapping-1.1.1.txt` descifrează stack trace-urile din release (`retrace`). Regulile proprii: `app/proguard-rules.pro`.

## Mărime
APK ~3,1 MB. Fără permisiunea INTERNET.

## Nevalidat pe dispozitiv
Până acum totul a fost doar compilat și testat unitar (domeniu: formule, recurență, alarme, backup codec, PIN). Lista de verificat manual pe telefon/tabletă: alarme și mementouri (inclusiv după restart), ecran de alarmă pe ecran blocat, amprentă, backup+restaurare, cele 4 widgeturi pe mai multe dimensiuni, layout 2 panouri pe tabletă.

## CI (GitHub Actions)
`docs/ci/build.yml` (copiază-l în `.github/workflows/build.yml` din interfața GitHub; un token fără scope-ul `workflow` nu îl poate urca) rulează testele și construiește APK debug la fiecare push. Pentru release semnat în CI adaugă secretele repo `KEYSTORE_BASE64` (`base64 -i keystore/tnote-release.jks`) și `KEYSTORE_PASSWORD` (parola din keystore.properties). Nevalidat încă.

## Emulator local (testare)
`source ./env.sh` apoi `$ANDROID_HOME/emulator/emulator -avd tnote -no-window` (AVD în `.toolchain/avd`, Android 15 arm64). `.toolchain/tap.sh "Text"` atinge un element după text/content-desc. Ceasul se poate muta cu `adb root; adb shell date MMDDhhmmYYYY.ss` pentru a declanșa alarmele.
