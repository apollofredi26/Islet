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
| `LanguageRenderTest` | The island and all pages of the app in nine languages and regions |
| `EveryFrameTest` | Plays through whole animations frame by frame, looking for crashes |
| `RegionsTest`, `LanguagesTest` | Right words and units per region, and reading other apps in all languages |
| `TripTest`, `DirectionsTest`, `PaymentsTest` | Reading journeys, turns and receipts |
| `SkipTest`, `CallTest`, `GeminiTest` | Buttons of players that ignore commands, hanging up, and opening the assistant |
| `UpdateSearchTest` | Finding new versions, putting them off and skipping them, and that only one file uses the internet |
| `ExamplesTest` | The code in [`examples`](../examples) |
| `AndroidTwelveTest` | Every view without light and 3D, and that the settings say so |
| `SleepTest` | Nothing that happened while the display was off comes up afterwards, and one change gives one alert |
| `TimerKeeperTest` | A running timer stays in the island, even if its notification disappears in the dark |
| `TimerReadTest` | Timers and stopwatches of clock apps that write them down in their own way, such as Samsung's |
| `ScenesTest` | Every single thing that can be turned off really stays away, apps included, and nothing else does |
| `SmallIslandTest` | The empty island covers the camera in every size, and the time never touches it |
| `DownloadsTest` | Progress of apps that write it down in their own way, such as download managers |
| `BoldTextTest` | Even letters when bold text is turned on in the system |
| `ChristmasTest` | Every Christmas object, and that they come and go with the calendar |
| `CameraPlaceTest` | The island stays on the screen, wherever the phone has its camera |
| `StretchTest` | The camera stays covered while the island stretches |

The pictures end up in `app/build/shots`. To render only some of them:

```bash
./gradlew -Dislet.shots=call,transit :app:testDebugUnitTest --tests app.islet.RenderTest
```

## The text of a release

The page that shows an update takes its lists from the release notes: everything below a heading with *New* or *Features*, and below one with *Bug fixes*. Translations stand at the end of the notes in a comment that GitHub doesn't show, `+` for new and `-` for fixed:

```text
<!-- islet:de
+ Neue Funktion
- Fehler behoben, bei dem …
-->
```

The same goes for `fr`, `zh-Hans` and `zh-Hant`. What isn't translated appears in English. The file has to be called `Islet.apk`, and the tag is the version with a `v` in front.
