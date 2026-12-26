# HIIT Trainer

Native Android-App (Kotlin, Jetpack Compose) für HIIT mit drei Runden. Jede Runde hat eigene Übungs- und Pausenzeiten und eine eigene Übungsliste. Der Katalog enthält 39 kniefreundliche Übungen mit Fotos, Muskelkarte und Kniebewertung. Die App sagt die Position der nächsten Übung an (Rücken, Vierfüßler, Stütz und so weiter).

Keine Google-Dienste, kein Spotify-SDK, keine Tracker. Alle Bibliotheken sind AndroidX und Material3 (Apache-2.0).

## Funktionen

- 3 Runden, je Runde Übungszeit, Pausenzeit und Übungsliste einstellbar
- Eine Runde läuft ohne Unterbrechung durch. Die nächste Runde startest du von Hand.
- Großer Timer, nächste Übung und Startposition im Blick
- Signaltöne und Sprachansage über den Alarm-Kanal, damit sie bei leiser Musik laut bleiben
- Musik: Playlist startest du selbst in Spotify (Überblendung dort einstellen). Die App senkt in den Pausen die Medienlautstärke und hebt sie wieder an.
- Feedback pro Runde (Belastung, Knie) zum Kopieren

## Bauen

Voraussetzungen: JDK 17 und Android SDK (API 35). Gradle-Wrapper liegt bei.

```
./gradlew assembleDebug      # Debug-APK: app/build/outputs/apk/debug/
./gradlew assembleRelease    # signierte Release-APK (siehe unten)
```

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

1. Release auf GitHub anlegen (Tag zum Beispiel `v1.0`) und die APK anhängen.
2. In `app/build.gradle.kts` `versionCode` und `versionName` erhöhen, bevor du taggst.
3. F-Droid-Metadaten liegen unter `fastlane/metadata/android/de-DE/`.
4. Für ein eigenes F-Droid-Repo: `fdroid` Server-Tools nutzen und die APK dort ablegen. Für das offizielle F-Droid-Repo braucht es eine freie Lizenz (siehe unten) und einen Metadaten-Merge-Request.

## Lizenz

Noch nicht festgelegt. Für F-Droid brauchst du eine freie Lizenz, zum Beispiel GPL-3.0-or-later oder Apache-2.0. Lege eine `LICENSE`-Datei an.

## Bildquellen

Die Übungsfotos stammen aus der Datenbank free-exercise-db (Unlicense, gemeinfrei). Die Zeichnungen in `app/src/main/assets/img/` sind selbst erstellt.

## Bekannte Grenzen

- Der Timer läuft in der App, nicht in einem Vordergrunddienst. Bleibt die App lange im Hintergrund, kann Android sie anhalten. Bildschirm während des Trainings anlassen.
- Die Oberfläche wurde ohne Gerätetest geschrieben. Die Logik (Ablauf, Zeiten, Lautstärke, Speicher) hat Tests auf der JVM.
