#!/bin/bash
# Builds im-voicekeyboard.c and makes it the input method of GTK 3 programs started from now on. Usage: ./install.sh [remove]
# Needs libgtk-3-dev, and sudo to copy the module into GTK's folder.
set -euo pipefail
cd "$(dirname "$0")"; DIR=$(pkg-config --variable=libdir gtk+-3.0)/gtk-3.0/3.0.0/immodules; NAME=im-voicekeyboard.so
INI=${XDG_CONFIG_HOME:-$HOME/.config}/gtk-3.0/settings.ini
QUERY=$(pkg-config --variable=libdir gtk+-3.0)/libgtk-3-0t64/gtk-query-immodules-3.0
if [ "${1:-}" = remove ]; then
  sed -i '/^gtk-im-module=voicekeyboard$/d' "$INI"
  sudo rm -f "$DIR/$NAME"; sudo "$QUERY" --update-cache
  echo "Removed. Programs that are open keep it until they are restarted."; exit
fi
mkdir -p build
gcc -O2 -Wall -Wextra -Wno-unused-parameter -shared -fPIC -o build/$NAME im-voicekeyboard.c $(pkg-config --cflags --libs gtk+-3.0 x11 xi xfixes)
sudo install -m 644 build/$NAME "$DIR/$NAME"; sudo "$QUERY" --update-cache
# in GTK's own file rather than in Xfce's settings, which programs only see while xfsettingsd runs
mkdir -p "$(dirname "$INI")"; touch "$INI"
if grep -q '^gtk-im-module=' "$INI"; then sed -i 's/^gtk-im-module=.*/gtk-im-module=voicekeyboard/' "$INI"
elif grep -q '^\[Settings\]' "$INI"; then sed -i 's/^\[Settings\]$/&\ngtk-im-module=voicekeyboard/' "$INI"
else printf '[Settings]\ngtk-im-module=voicekeyboard\n' >> "$INI"; fi
echo "Installed. Restart a program to use it there."
