#!/bin/bash
# GoldBook pre Mac – inštalácia aj aktualizácia jedným príkazom.
# Stiahne najnovšiu verziu z GitHubu, postaví ju, dá do /Applications a spustí.
#
# Raz v Termináli:
#   echo "alias goldbook-update='curl -fsSL https://raw.githubusercontent.com/freerado-dev/goldbook/main/mac/install.sh | bash'" >> ~/.zshrc
#   source ~/.zshrc
# Potom stačí:  goldbook-update

set -euo pipefail

APP_DEST="/Applications/GoldBook.app"
WORK="$(mktemp -d /tmp/goldbook-update.XXXXXX)"
trap 'rm -rf "$WORK"' EXIT

if ! /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
    echo "✗ Chýba Java 17. Nainštaluj ju napr.:  brew install --cask temurin@17"
    exit 1
fi
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"

echo "▸ Sťahujem najnovšiu verziu…"
curl -fsSL "https://github.com/freerado-dev/goldbook/archive/refs/heads/main.zip" -o "$WORK/src.zip"
unzip -q "$WORK/src.zip" -d "$WORK"
SRC="$(find "$WORK" -mindepth 1 -maxdepth 1 -type d -name 'goldbook-*' | head -1)"
[ -d "$SRC/mac" ] || { echo "✗ V ZIP-e chýba priečinok mac"; exit 1; }

echo "▸ Staviam appku (prvýkrát to trvá pár minút)…"
cd "$SRC/mac"
chmod +x gradlew
./gradlew createDistributable --console=plain -q
BUILT="$SRC/mac/build/compose/binaries/main/app/GoldBook.app"
[ -d "$BUILT" ] || { echo "✗ Build nevytvoril GoldBook.app"; exit 1; }

if pgrep -f "GoldBook.app/Contents/MacOS" >/dev/null; then
    osascript -e 'quit app "GoldBook"' >/dev/null 2>&1 || true
    sleep 2
    pkill -f "GoldBook.app/Contents/MacOS" 2>/dev/null || true
fi

echo "▸ Inštalujem do Aplikácií…"
rm -rf "$APP_DEST"
ditto "$BUILT" "$APP_DEST"
xattr -dr com.apple.quarantine "$APP_DEST" 2>/dev/null || true
echo "✓ GoldBook je nainštalovaný. Spúšťam…"
open "$APP_DEST"
