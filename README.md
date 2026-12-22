<div align="center">

# Islet

**A living island around the front camera – for Android.**
Built and tuned for the Pixel 10, in Material 3 Expressive.

![Calls, navigation and subway rides in the island](docs/images/preview.gif)

[Download v0.5](../../releases) · [Devices](docs/devices.md) · [Gallery](docs/gallery.md) · [Examples](docs/examples.md) · [Languages](docs/languages.md) · [Privacy](PRIVACY.md) · [**Feedback**](#-feedback)

</div>

> [!IMPORTANT]
> **This is a preview (v0.5), not the finished app.** Expect rough edges.
>
> 📱 **Tested on a Pixel 10.** It can't be promised that Islet works on other devices – see the [device list](#devices).

## 🔒 Your data stays on your phone

**Islet transmits no data. Everything it sees stays on your smartphone.**

- It has **no internet permission**, so Android doesn't let it send anything, anywhere
- No account, no analytics, no ads, no cloud
- Notifications, calls, music and location are only used to draw the island and are never saved
- Only your settings are stored – on the phone, and not in the cloud backup

What each permission is for: [PRIVACY.md](PRIVACY.md)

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

1. Download `Islet.apk` from the [releases](../../releases) and open it on your phone.
2. Allow **Accessibility** and **Notification access**. The app walks you through both.
3. If the switches are grayed out: open *App info* of Islet, tap ⋮ at the top right and choose *Allow restricted settings*. Android asks for this with every app that does not come from the Play Store.
4. Tap the buttons under **Try it** to see everything without waiting for a call.

> [!NOTE]
> **Play Protect blocks the app?** Google does that on some phones with apps from outside the Play Store that use accessibility and notification access. Here is [what it means and what you can do](docs/install.md#play-protect-blocks-the-app).

**You need** Android 12 or newer. Light and 3D objects need Android 13.

## Devices

| | Devices |
| --- | --- |
| ✅ **Works** (tested) | Pixel 10 |
| 🟢 **Very likely** | Pixel 6 to 9 · Pixel 10 Pro, 10 Pro XL, 10a · Pixel 11, 11 Pro, 11 Pro XL |
| 🟡 **Probably**, with limits | Samsung Galaxy S21 to S26 · OnePlus 12 and newer · Nothing Phone (2) and newer · foldables · phones with the camera in the corner · Android 12 |
| ❌ **Not at all** | Android 11 or older · iPhone and iPad · watches and TVs |

Only ✅ has really been tested, the rest is an estimate. Reasons and details are in the [full list](docs/devices.md).

## Languages

Islet follows the language of your phone.

| Language | Regions |
| --- | --- |
| English | United States, United Kingdom, Canada |
| German | Germany, Austria, Switzerland |
| Chinese | Simplified, Traditional |

Regions differ in more than spelling: *Track 2* in New York is *Platform 2* in London and *Bahnsteig 2* in Vienna, and speed is shown in mph or km/h. More in [docs/languages.md](docs/languages.md).

## 💬 Feedback

Islet is a preview, so every report helps. Pick what fits:

| | |
| --- | --- |
| 🐞 **Something doesn't work** | [Report a bug](../../issues/new?template=bug_report.yml) |
| 📱 **Tried it on your phone?** | [Tell how it went](../../issues/new?template=device.yml) – this is how the [device list](docs/devices.md) grows |
| 🚆 **A line, stop or time is missing** | [Report a ride](../../issues/new?template=navigation.yml) |
| 💡 **You have an idea** | [Suggest it](../../issues/new?template=idea.yml) |

You need a free GitHub account. Everything you write there is **public**, so please leave out names, addresses and your real stops.

## Documentation

- [Installing](docs/install.md) – step by step, and what to do if something gets in the way
- [Devices](docs/devices.md) – where Islet works, and where it doesn't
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
