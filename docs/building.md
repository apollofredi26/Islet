# Building

You need JDK 21 and the Android SDK with platform 37.1. Android Studio brings both.

```bash
./gradlew :app:assembleRelease
```

The APK is in `app/build/outputs/apk/release/`. It is signed with the debug key of your own computer, so it can't be installed over the APK from the releases – uninstall that one first.

Official releases carry this certificate:

```text
SHA-256 52:36:34:07:A2:F8:37:0A:7D:30:1B:1B:91:7D:B9:1D:D6:C6:8A:66:F7:AD:AF:B3:C6:9F:12:7E:9D:E7:F0:91
```

`apksigner verify --print-certs Islet.apk` shows whether an APK really comes from here.

```bash
./gradlew :app:installRelease
```

installs it on a phone connected by USB.

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

| Test | What it checks |
| --- | --- |
| `RenderTest` | Renders every view with Android's real graphics, on your computer |
| `LanguageRenderTest` | The island and all pages of the app in eight languages and regions |
| `EveryFrameTest` | Plays through whole animations frame by frame, looking for crashes |
| `RegionsTest`, `LanguagesTest` | Right words and units per region, and reading other apps in all languages |
| `TripTest`, `DirectionsTest`, `PaymentsTest` | Reading journeys, turns and receipts |
| `SkipTest`, `CallTest`, `GeminiTest` | Buttons of players that ignore commands, hanging up, and opening the assistant |
| `ExamplesTest` | The code in [`examples`](../examples) |
| `AndroidTwelveTest` | Every view without light and 3D, and that the settings say so |
| `CameraPlaceTest` | The island stays on the screen, wherever the phone has its camera |
| `StretchTest` | The camera stays covered while the island stretches |

The pictures end up in `app/build/shots`. To render only some of them:

```bash
./gradlew -Dislet.shots=call,transit :app:testDebugUnitTest --tests app.islet.RenderTest
```
