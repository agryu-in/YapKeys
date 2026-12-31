#!/bin/bash
# Tests im-voicekeyboard.c on an invisible screen. Needs libgtk-3-dev, xvfb, xdotool. Nothing is sent to Android.
set -euo pipefail
cd "$(dirname "$0")"; B=$PWD/build; mkdir -p "$B"; LOG=$B/shown; Q=$(dirname "$(readlink -f "$(ldconfig -p | awk '/libgtk-3.so.0 /{print $NF; exit}')")")
F="$(pkg-config --cflags --libs gtk+-3.0 x11 xi xfixes)"
printf '#define COMMAND(action) "/bin/sh", "-c", "echo " action " >> %s"\n' "$LOG" > "$B/test-command.h"
gcc -Wall -Wextra -Wno-unused-parameter -shared -fPIC -include "$B/test-command.h" -o "$B/im-test.so" im-voicekeyboard.c $F
gcc -o "$B/test-app" test-app.c $F
"$Q/libgtk-3-0t64/gtk-query-immodules-3.0" "$B/im-test.so" > "$B/test.cache"
export DISPLAY=:97 GTK_IM_MODULE=voicekeyboard GTK_IM_MODULE_FILE=$B/test.cache; unset GTK_THEME
Xvfb :97 -screen 0 800x400x24 > /dev/null 2>&1 & X=$!; trap 'kill $A $C $X 2>/dev/null' EXIT; A=; C=
app() { "$B/test-app" $1 2>> "$B/test-app.log" & }
: > "$B/test-app.log"; sleep 1; app 0; A=$!; sleep 1.5; app 400; C=$!; sleep 1.5; : > "$LOG"   # two programs side by side
window() { for w in $(xdotool search --onlyvisible --class test-app); do if [ "$(xdotool getwindowgeometry --shell "$w" | sed -n 's/^X=//p')" = "$1" ]; then echo "$w"; fi; done; }
LEFT=$(window 0); RIGHT=$(window 400)
# there is no window manager here, so give the clicked window the focus as one would
click() { : > "$LOG"; if [ "$1" -lt 400 ]; then w=$LEFT; else w=$RIGHT; fi; xdotool mousemove "$1" "$2" mousedown 1; xdotool windowfocus "$w"; xdotool mouseup 1; sleep 1.1; }
expect() { got=$(sed 's/_IN_X11//' "$LOG" | tr '\n' ' '); if [ "$got" = "$1" ]; then echo "ok: $2"; else echo "FAIL: $2 (got '$got', not '$1')"; exit 1; fi; }
xdotool windowfocus "$LEFT"; sleep 0.8; expect "" "focus without a click does nothing"
click 200 150; expect "SHOW " "click into a text box opens it"
click 200 150; expect "SHOW " "second click into the same box opens it again"
click 200 50;  expect "SHOW " "click into another box opens it"
click 200 250; expect "HIDE " "click outside closes it"
click 200 250; expect "" "another click outside does nothing"
click 200 150; expect "SHOW " "back into the text box opens it"
click 600 150; expect "SHOW " "text box of another program: opens, and the first program does not close it"
click 200 150; expect "SHOW " "and back"
click 600 250; expect "HIDE " "click outside in another program closes it"
click 200 350; expect "" "new page that focuses its text box by itself: stays closed"
click 200 50;  expect "SHOW " "click into that text box, which already has the focus, opens it"
click 200 350; expect "" "new page while the keyboard is open: left as it is"
click 200 150; : > "$LOG"; xdotool type hello; sleep 0.8; expect "" "typing does nothing"
