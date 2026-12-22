# Building

You need JDK 21 and the Android SDK with platform 37.1. Android Studio brings both.

```bash
./gradlew :app:assembleRelease
```

The APK is in `app/build/outputs/apk/release/`. It is signed with the debug key of your own computer, so it can't be installed over the APK from the releases – uninstall that one first.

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
| `ExamplesTest` | The code in [`examples`](../examples) |
| `StretchTest` | The camera stays covered while the island stretches |

The pictures end up in `app/build/shots`. To render only some of them:

```bash
./gradlew -Dislet.shots=call,transit :app:testDebugUnitTest --tests app.islet.RenderTest
```
