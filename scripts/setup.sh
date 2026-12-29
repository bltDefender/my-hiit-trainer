#!/usr/bin/env bash
# Holt die statischen Dateien, die nicht im Repo liegen, und legt sie im Projekt ab:
#   - gradle/wrapper/gradle-wrapper.jar   (offizielle Gradle-Quelle, SHA-256 geprüft)
#   - app/src/main/assets/img/*.jpg       (Fotos aus free-exercise-db, fester Commit, SHA-256 geprüft)
#   - app/src/main/assets/img/pic-*.png   (Zeichnungen, erzeugt aus scripts/make_drawings.py)
# Mehrfaches Ausführen ist unkritisch: vorhandene, gültige Dateien werden übersprungen.
# Mit --force wird alles neu geladen. Benötigt: bash, curl, python3, rsvg-convert oder ImageMagick.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
IMG="$ROOT/app/src/main/assets/img"
WRAPPER="$ROOT/gradle/wrapper/gradle-wrapper.jar"

GRADLE_TAG="v8.10.2"
WRAPPER_SHA256="2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046"
WRAPPER_URL="https://raw.githubusercontent.com/gradle/gradle/${GRADLE_TAG}/gradle/wrapper/gradle-wrapper.jar"

PHOTO_COMMIT="a304abf2afcf2d2e89db658431f2a1ae52b5ebf1"
PHOTO_BASE="https://raw.githubusercontent.com/yuhonas/free-exercise-db/${PHOTO_COMMIT}"

FORCE=0
[ "${1:-}" = "--force" ] && FORCE=1

die() { echo "Fehler: $*" >&2; exit 1; }

command -v curl >/dev/null || die "curl fehlt"
command -v python3 >/dev/null || die "python3 fehlt"

sha256() {
  if command -v sha256sum >/dev/null; then sha256sum "$1" | cut -d' ' -f1
  else shasum -a 256 "$1" | cut -d' ' -f1; fi
}

# fetch URL ZIEL ERWARTETER_HASH: lädt in eine Temp-Datei, prüft den Hash, verschiebt erst dann.
fetch() {
  local url="$1" dest="$2" want="$3" tmp
  if [ "$FORCE" = 0 ] && [ -f "$dest" ] && [ "$(sha256 "$dest")" = "$want" ]; then return 0; fi
  mkdir -p "$(dirname "$dest")"
  tmp="$(mktemp)"
  curl -fsSL --retry 3 --retry-delay 2 -o "$tmp" "$url" || { rm -f "$tmp"; die "Download fehlgeschlagen: $url"; }
  if [ "$(sha256 "$tmp")" != "$want" ]; then
    rm -f "$tmp"
    die "Prüfsumme stimmt nicht für $url"
  fi
  chmod 644 "$tmp"
  mv "$tmp" "$dest"
}

echo "1/3 Gradle-Wrapper"
fetch "$WRAPPER_URL" "$WRAPPER" "$WRAPPER_SHA256"
chmod +x "$ROOT/gradlew" 2>/dev/null || true

echo "2/3 Übungsfotos"
count=0
while read -r hash name path; do
  [ -z "${hash:-}" ] && continue
  fetch "$PHOTO_BASE/$path" "$IMG/$name" "$hash"
  count=$((count + 1))
done < "$ROOT/scripts/photos.lock"
echo "    $count Fotos vorhanden"

echo "3/3 Zeichnungen"
# Prüfsumme des Zeichenskripts: ändert es sich, werden die Zeichnungen neu erzeugt.
# Dateien mit führendem Punkt landen nicht im APK.
stamp="$IMG/.drawings.sha256"
draw_hash="$(sha256 "$ROOT/scripts/make_drawings.py")"
if [ "$FORCE" = 0 ] && [ "$(cat "$stamp" 2>/dev/null)" = "$draw_hash" ] && [ "$(ls "$IMG"/pic-*.png 2>/dev/null | wc -l)" -ge 34 ]; then
  echo "    bereits vorhanden"
else
  svg_dir="$(mktemp -d)"
  trap 'rm -rf "$svg_dir"' EXIT
  python3 -I "$ROOT/scripts/make_drawings.py" "$svg_dir" >/dev/null
  mkdir -p "$IMG"
  for svg in "$svg_dir"/*.svg; do
    png="$IMG/$(basename "${svg%.svg}").png"
    if command -v rsvg-convert >/dev/null; then
      rsvg-convert -w 600 -h 400 -o "$png" "$svg"
    elif command -v magick >/dev/null; then
      magick -background none -density 384 "$svg" -resize 600x400 "$png"
    elif command -v convert >/dev/null; then
      convert -background none -density 384 "$svg" -resize 600x400 "$png"
    else
      die "Kein SVG-Konverter gefunden. Installiere librsvg (rsvg-convert) oder ImageMagick."
    fi
  done
  echo "$draw_hash" > "$stamp"
  echo "    $(ls "$IMG"/pic-*.png | wc -l) Zeichnungen erzeugt"
fi

echo "Fertig. Bauen mit: ./gradlew assembleRelease"
