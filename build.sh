#!/bin/bash
# Builds the app on arm64 Linux. Usage: ./build.sh [gradle tasks]   (default: assembleNouserlib)
# .tools/ (not in git): sdk/platforms/android-36, gradle-8.14, bin/aapt2 (Termux's, as Google ships none for arm64 Linux).
set -euo pipefail
cd "$(dirname "$0")"; T=$PWD/.tools; KEY=$HOME/.config/voice-keyboard/key.jks   # losing this key means reinstalling the app to update it
if [ ! -f "$KEY" ]; then
  mkdir -p "$(dirname "$KEY")"; chmod 700 "$(dirname "$KEY")"; (umask 077; head -c 24 /dev/urandom | base64 > "$(dirname "$KEY")/pass")
  keytool -genkeypair -keystore "$KEY" -storepass:file "$(dirname "$KEY")/pass" -keyalg RSA -keysize 2048 -validity 10000 -alias voicekeyboard -dname CN=VoiceKeyboard 2>/dev/null; chmod 600 "$KEY"
fi
export ANDROID_HOME=$T/sdk
exec "$T/gradle-8.14/bin/gradle" -Pandroid.aapt2FromMavenOverride="$T/bin/aapt2" -Pkotlin.compiler.execution.strategy=in-process \
  -Dorg.gradle.jvmargs="-Xmx1800m -XX:+UseSerialGC" --max-workers=3 --console=plain "${@:-assembleNouserlib}"
