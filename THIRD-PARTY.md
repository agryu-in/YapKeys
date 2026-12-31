# Credits and licences

YapKeys as a whole is under the [GNU General Public License v3.0](LICENSE). It contains work of other people under their own licences. Their texts are in this repository and inside the app (`app/src/main/assets/licenses`).

## The keyboard

| Work | Licence |
| --- | --- |
| [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.1 and its [contributors](https://github.com/HeliBorg/HeliBoard/graphs/contributors), the base of YapKeys | GPL 3.0 |
| [OpenBoard](https://github.com/openboard-team/openboard), the base of HeliBoard | GPL 3.0 |
| [AOSP Keyboard (LatinIME)](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/), Copyright The Android Open Source Project | [Apache 2.0](LICENSE-Apache-2.0) |
| [LineageOS](https://review.lineageos.org/admin/repos/LineageOS/android_packages_inputmethods_LatinIME), [Simple Keyboard](https://github.com/rkkr/simple-keyboard), [Indic Keyboard](https://gitlab.com/indicproject/indic-keyboard), [FlorisBoard](https://github.com/florisboard/florisboard/), from which HeliBoard took parts | see there |
| App icon by [Fabian OvrWrt](https://github.com/FabianOvrWrt) with contributions from The Eclectic Dyslexic | [CC BY-SA 4.0](LICENSE-CC-BY-SA-4.0) |

## Speech recognition

`libsherpa-onnx-jni.so` and `sherpa-onnx-2.0.4.jar` are the unchanged files of sherpa-onnx 2.0.4. The library contains:

| Work | Licence |
| --- | --- |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx), kaldi-native-fbank, kaldi-decoder, kaldifst, simple-sentencepiece | Apache 2.0 |
| [ONNX Runtime](https://github.com/microsoft/onnxruntime), Copyright Microsoft Corporation, with its [third-party notices](app/src/main/assets/licenses/onnxruntime-third-party.txt) | MIT |
| [OpenFst](https://www.openfst.org/), Copyright Google LLC | Apache 2.0 |
| [eSpeak NG](https://github.com/espeak-ng/espeak-ng) and [piper-phonemize](https://github.com/csukuangfj/piper-phonemize) | GPL 3.0 |
| [Eigen](https://eigen.tuxfamily.org/) | MPL 2.0 |
| [JSON for Modern C++](https://github.com/nlohmann/json), [utf8proc](https://github.com/JuliaStrings/utf8proc) | MIT |
| [KISS FFT](https://github.com/mborgerding/kissfft), [hclust-cpp](https://github.com/csukuangfj/hclust-cpp) | BSD |

The speech model is not part of the app: [Parakeet TDT 0.6B v3](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v3) by NVIDIA, CC BY 4.0.

## Android libraries

AndroidX, Jetpack Compose, Kotlin and kotlinx.serialization by Google and JetBrains, [Reorderable](https://github.com/Calvin-LL/Reorderable) by Calvin Liang, Material icons by Google: all Apache 2.0.
