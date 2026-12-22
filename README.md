<div align="center">

# Islet

**A living island around the front camera – for Android.**
Built and tuned for the Pixel 10, in Material 3 Expressive.

![Calls, navigation and subway rides in the island](docs/images/preview.gif)

[Download the APK](../../releases/latest) · [Gallery](docs/gallery.md) · [Examples](docs/examples.md) · [Languages](docs/languages.md) · [Privacy](PRIVACY.md)

</div>

## What it does

| | |
| --- | --- |
| **Music** | Cover, wavy progress, controls, audio output |
| **Calls** | The caller's picture leaps out as a coin and floats in liquid light. Answer, decline, mute, speaker |
| **Navigation** | Each way of getting around has its own view: a 3D road with your speed, bus and train with line, stops, platform and delay, taxis with waiting time and plate, and a quiet path when you walk |
| **Clock** | Timer, stopwatch and alarm |
| **Live updates** | Deliveries, rides, recordings – any ongoing notification with progress |
| **Brief alerts** | Charging, wireless charging, low battery, headphones, silent, Do Not Disturb, airplane mode, internet, payments, unlock, notifications |
| **Tools** | Flashlight with brightness and beam width, Quick Share, hotspot, screen recording |
| **Gemini** | The island glows when the assistant opens – and calls it when you hold the empty island |

Shape, size, position, speed, bounce and every effect can be adjusted in the app.
None of the 3D objects and lights are images: they are computed live on the GPU with AGSL shaders.

![Six views of the island](docs/images/overview.png)

## Install

1. Download `Islet.apk` from the [latest release](../../releases/latest) and open it on your phone.
2. Allow **Accessibility** and **Notification access**. The app walks you through both.
3. If the switches are grayed out: open *App info* of Islet, tap ⋮ at the top right and choose *Allow restricted settings*. Android asks for this with every app that does not come from the Play Store.
4. Tap the buttons under **Try it** to see everything without waiting for a call.

**You need** Android 12 or newer. Light and 3D objects need Android 13. Islet is developed on a Pixel 10; on other phones it aligns itself with the camera cutout, but that has not been tested.

## Languages

Islet follows the language of your phone.

| Language | Regions |
| --- | --- |
| English | United States, United Kingdom, Canada |
| German | Germany, Austria, Switzerland |
| Chinese | Simplified, Traditional |

Regions differ in more than spelling: *Track 2* in New York is *Platform 2* in London and *Bahnsteig 2* in Vienna, and speed is shown in mph or km/h. More in [docs/languages.md](docs/languages.md).

## Privacy

Islet has **no internet permission**. It cannot send anything anywhere. What each permission is for is explained in [PRIVACY.md](PRIVACY.md).

## Documentation

- [Gallery](docs/gallery.md) – every view at a glance
- [Examples](docs/examples.md) – get your own app into the island
- [How it works](docs/how-it-works.md) – architecture, light and 3D
- [Building](docs/building.md) – build, test and render the pictures yourself
- [Languages](docs/languages.md) – what is translated and how to add a language
- [Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md)

## Credits

- Typeface: Google Sans Flex, [SIL Open Font License 1.1](app/src/main/assets/licenses/GoogleSansFlex-OFL.txt)
- Icons: Material Icons, Apache License 2.0

Islet is a private project and not affiliated with Apple or Google. Trademarks belong to their owners. People, places and companies in the pictures are examples.
