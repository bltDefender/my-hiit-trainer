# HIIT Trainer

Native Android-App (Kotlin, Jetpack Compose) für HIIT mit drei Runden. Ein Plan hat eine Übungsliste für alle Runden und je Runde eigene Übungs- und Pausenzeiten. Der Katalog enthält 39 kniefreundliche Übungen mit Fotos, Muskelkarte und Kniebewertung. Die App sagt die Position der nächsten Übung an (Rücken, Vierfüßler, Stütz und so weiter).

Keine Google-Dienste, kein Spotify-SDK, keine Tracker. Alle Bibliotheken sind AndroidX und Material3 (Apache-2.0).

## Funktionen

- Pläne mit Datum und Uhrzeit (anlegen, kopieren). Ein Plan hat eine Übungsliste für alle 3 Runden, je Runde eigene Übungs- und Pausenzeit
- Katalog-Haken folgen dem aktiven Plan, "In Plan übernehmen" schreibt die Auswahl in den Plan
- Eine Runde läuft ohne Unterbrechung durch. Die nächste Runde startest du von Hand.
- Großer Timer, nächste Übung und Startposition im Blick
- Signaltöne und Sprachansage über den Alarm-Kanal, damit sie bei leiser Musik laut bleiben
- Musik: Playlist startest du selbst in Spotify (Überblendung dort einstellen). Die App senkt in den Pausen die Medienlautstärke und hebt sie wieder an.
- Feedback pro Runde (Belastung, Knie) zum Kopieren

## Bauen

Voraussetzungen: JDK 17, Android SDK (API 35), bash, curl, python3 und `rsvg-convert` (librsvg) oder ImageMagick.

Im Repo liegen nur Text und Quellen. Bilder und die Wrapper-JAR werden geladen:

```
bash scripts/setup.sh        # lädt Wrapper-JAR und Fotos, erzeugt die Zeichnungen
./gradlew assembleDebug      # Debug-APK: app/build/outputs/apk/debug/
./gradlew assembleRelease    # signierte Release-APK (siehe unten)
```

`scripts/setup.sh` prüft jede geladene Datei gegen eine feste SHA-256-Summe (`scripts/photos.lock`, Wrapper-Hash im Skript). Die Fotos kommen von einem festen Commit der Datenbank free-exercise-db. Wiederholen ist unkritisch, `--force` lädt alles neu. Der Gradle-Build ruft das Skript selbst auf, wenn die Bilder fehlen. Nur die Wrapper-JAR muss vor dem ersten `./gradlew` da sein, sonst nimmst du ein installiertes `gradle`.

### Release signieren

```
keytool -genkeypair -v -keystore hiit-release.jks -alias hiit -keyalg RSA -keysize 4096 -validity 10000
```

Dann `keystore.properties` im Projektstamm anlegen (steht in `.gitignore`, nicht einchecken):

```
storeFile=/absoluter/pfad/hiit-release.jks
storePassword=...
keyAlias=hiit
keyPassword=...
```

Ohne diese Datei baut `assembleRelease` eine unsignierte APK.

## Veröffentlichen mit F-Droid

0. Für den F-Droid-Build gehört `bash scripts/setup.sh` in den `prebuild`-Schritt der Metadaten. Es sind keine Binärdateien eingecheckt.
1. Release auf GitHub anlegen (Tag zum Beispiel `v1.0`) und die APK anhängen.
2. In `app/build.gradle.kts` `versionCode` und `versionName` erhöhen, bevor du taggst.
3. F-Droid-Metadaten liegen unter `fastlane/metadata/android/de-DE/`.
4. Für ein eigenes F-Droid-Repo: `fdroid` Server-Tools nutzen und die APK dort ablegen. Für das offizielle F-Droid-Repo braucht es eine freie Lizenz (siehe unten) und einen Metadaten-Merge-Request.

## Lizenz

Noch nicht festgelegt. Für F-Droid brauchst du eine freie Lizenz, zum Beispiel GPL-3.0-or-later oder Apache-2.0. Lege eine `LICENSE`-Datei an.

## Bildquellen

Die Übungsfotos stammen aus der Datenbank free-exercise-db (Unlicense, gemeinfrei) und werden beim Setup geladen. Die Zeichnungen sind selbst erstellt und entstehen aus `scripts/make_drawings.py`.

## Bekannte Grenzen

- Der Timer läuft in der App, nicht in einem Vordergrunddienst. Bleibt die App lange im Hintergrund, kann Android sie anhalten. Bildschirm während des Trainings anlassen.
- Die Oberfläche wurde ohne Gerätetest geschrieben. Die Logik (Ablauf, Zeiten, Lautstärke, Speicher) hat Tests auf der JVM.
