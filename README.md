# YapKeys

An Android keyboard with **offline voice typing**. You talk, it types, and nothing leaves your device: the app has no internet permission at all.

YapKeys is based on [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.1. The changes were made in December 2026. It is a separate project and not made or supported by the HeliBoard team, so please report problems [here](https://github.com/agryu-in/YapKeys/issues), not there.

<p>
<img src="docs/theme-honey.png" width="49%" alt="Floating keyboard in yellow and red, the Honey design">
<img src="docs/theme-night-cat.png" width="49%" alt="Floating keyboard in dark grey and pink, the Night cat design">
<img src="docs/theme-black-mint.png" width="49%" alt="Floating keyboard in black with a mint enter key">
<img src="docs/theme-brown.png" width="49%" alt="Floating keyboard in brown with a blue enter key">
</p>

The Design page, where all of this is made:

<p>
<img src="docs/design-colours.png" width="49%" alt="Colouring the letter keys with a grid of shades beside the live keyboard">
<img src="docs/design-web.png" width="49%" alt="Ready-made designs, and a spider web on the pressed space bar">
</p>

## Download

Both versions are on the [releases page](https://github.com/agryu-in/YapKeys/releases/latest).

| File | For whom |
| --- | --- |
| **YapKeys-1.1-android.apk** | Everyone. The complete keyboard for phones and tablets. |
| **YapKeys-1.1-termux.apk** | People who run Linux programs on their device with [Termux:X11](https://github.com/termux/termux-x11). The same keyboard, plus the part that works with the Linux desktop. |

They need Android 8 or newer and a 64-bit ARM device (arm64-v8a), which most phones of the last years are. They have different app IDs, so they can be installed next to each other.

## Set up

1. Install the APK. Android asks you to allow installing from your browser or file app.
2. Open YapKeys and follow the steps: turn the keyboard on, then select it.
3. For voice typing, add the speech model (next section).

Everything except voice typing works without the model.

## The speech model

The model is **not** included, because it is about 640 MB. YapKeys uses **NVIDIA Parakeet TDT 0.6B v3**, in the int8 version converted for [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx). **We did not change or train it.** Everyone can download exactly the same file:

- **Download (488 MB):** [sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2](https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2)
- SHA-256: `45894326b0394a80b928be7f80dad937e94275acd0ebbd8de356c95f4d539f9d`
- Original model: [nvidia/parakeet-tdt-0.6b-v3](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v3), licence CC BY 4.0

To install it:

1. Download the file and unpack it with a file manager that can open `.tar.bz2`, for example ZArchiver.
2. In YapKeys open **Voice**, allow the microphone, tap **Speech model** and pick the unpacked folder (the one with `tokens.txt`, `encoder…`, `decoder…` and `joiner…`).
3. Wait until it says that the model is ready. Then you can delete the download.

Voice typing needs roughly 800 MB of free memory while it works. On a OnePlus Pad 3, a sentence of 6 seconds takes about 0.23 seconds. In our small test with Indian English (60 clips, 6 speakers, only 10 different sentences) it got 4.7 % of the words wrong. That is too small a test to be a general promise.

## What it can do

**On top of HeliBoard**

- Offline voice typing from the top bar or next to the space bar
- Floating keyboard with one size for portrait and landscape, to move and resize
- Design page with a live keyboard: tap a part to recolour it, with a grid of 77 shades or the full spectrum, for groups or single keys, eight ready-made designs, themes from your own pictures with matching colours, see-through keys, saved styles
- Press effects (spider web, ripple, glow, border, sparks) and key motion
- Space bar as a touchpad: the swipe starts wherever you touch it
- Two and three finger swipes for undo, redo, copy, paste and more
- Learns your words: names, short forms and your own spellings are saved after three uses, or at once if you tap them above the keys. Never in password or incognito fields.
- Emoji search inside the keyboard
- Typing statistics, off by default and only on your device

**From HeliBoard:** many languages and layouts, suggestions, clipboard history, one-handed and split mode, number pad, backup and more. Swipe typing is left out.

Emoji search and emoji suggestions need an [emoji dictionary](https://codeberg.org/Helium314/aosp-dictionaries), which you add under **Dictionaries**.

## With Termux:X11

Android sees a Linux desktop as one picture and does not know where its text boxes are. The Termux version solves this together with a small add-on for GTK 3 programs, which include the Brave browser and the Claude desktop app:

- The keyboard opens when you click into a text box, and closes when you click outside.
- Text with several lines is pasted as one block. Otherwise chat programs would send every line as its own message.

Install the APK, then in your Linux system (Debian or Ubuntu):

```bash
sudo apt install gcc pkg-config libgtk-3-dev libxi-dev libxfixes-dev
```

```bash
git clone https://github.com/agryu-in/YapKeys && cd YapKeys/linux && ./install.sh
```

Restart the Linux programs afterwards. `./install.sh remove` takes the add-on out again. Programs that do not use GTK 3 still need the KEYBOARD button of Termux:X11. This was tested on one device, a OnePlus Pad 3 with Debian under PRoot.

## How it was made

The goal was a keyboard with really good voice typing that runs completely on the device and understands Indian English.

1. **The base:** HeliBoard, because it is open source, light and works offline.
2. **The speech part:** sherpa-onnx runs the model on the processor of the device. We tried four models on the tablet, scored two of them with Indian English clips and took Parakeet v3, the more accurate and faster of the two.
3. **The app around it:** voice typing, floating mode, Design page, effects, gestures and word learning were added step by step, tried on a tablet and changed when something did not feel right.
4. **The tools:** the code was written with [Claude Code](https://claude.com/claude-code), an AI assistant, directed and tested by the owner of this project. It was built on the tablet itself, in Linux under Termux.

## Build it yourself

You need JDK 17 or newer and the Android SDK 36.

```bash
./gradlew assembleAndroid
```

```bash
./gradlew assembleNouserlib
```

The first builds the Android version, the second the Termux version. The APKs are in `app/build/outputs/apk/`. Without a signing key of your own they are unsigned. `build.sh` does the same on an ARM Linux computer.

`app/src/main/jniLibs` contains two ready-made libraries: `libjni_latinime.so` from the official HeliBoard 4.1 release (its source is in `app/src/main/jni`) and `libsherpa-onnx-jni.so` from sherpa-onnx 2.0.4.

## Licence and credits

YapKeys is free software under the [GNU General Public License v3.0](LICENSE). You may use, change and share it, also commercially. If you share a changed version, you have to publish its source code under the same licence and keep the notices.

It stands on the work of others, above all [HeliBoard](https://github.com/HeliBorg/HeliBoard), [OpenBoard](https://github.com/openboard-team/openboard) and the [Android Open Source Project](https://source.android.com/) for the keyboard, [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) for speech recognition and NVIDIA for the Parakeet model. The complete list with all licences is in [THIRD-PARTY.md](THIRD-PARTY.md), and in the app under **About → Credits**.
