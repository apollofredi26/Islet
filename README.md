<div align="center">

# Islet

**A living island around the front camera – for Android.**
Built and tuned for the Pixel 10, in Material 3 Expressive.

![Islet 0.6.Christmas: Santa's sleigh for airplane mode, a snow globe, a candle and presents, snow and lights on the island](docs/images/v0.6.Christmas/banner.png)

[Download v0.6.Christmas](../../releases) · [Devices](docs/devices.md) · [Gallery](docs/gallery.md) · [Examples](docs/examples.md) · [Languages](docs/languages.md) · [Privacy](PRIVACY.md) · [**Feedback**](#-feedback)

</div>

> [!IMPORTANT]
> **This is a preview (v0.6.Christmas), not the finished app.** Expect rough edges.
>
> 📱 **Tested on a Pixel 10.** It can't be promised that Islet works on other devices – see the [device list](#devices).

## 🎄 Merry Christmas

Turn on airplane mode and Santa takes off. The battery is a candle that burns down, wireless charging is a snow globe, received files are presents, and the island wears snow and a string of lights. From December 1 to January 3, after that everything looks as usual. Two switches under *Design* turn it off.

<p align="center"><img src="docs/images/v0.6.Christmas/objects.png" alt="Snow globe with a string of lights, candle in a wreath, present, bell with a bow, moon with a hat"></p>

Also new: **search for updates automatically**, [off until you turn it on](#updates), and Islet speaks **French**.

## ✨ New in 0.6

Built from your wishes on Reddit. The first two are off until you turn them on.

<p align="center">
<img src="docs/images/v0.6/song.png" width="49%" alt="Opens on a new song: the island grows for a moment and shows what's playing">
<img src="docs/images/v0.6/battery.png" width="49%" alt="Battery while charging: a small island with the percentage, and a large one with the time left, power and temperature">
<img src="docs/images/v0.6/timing.png" width="49%" alt="Your own timing: the large view closes after 5, 9 or 15 seconds or never, a new song stays for 3, 4, 6 or 10 seconds">
<img src="docs/images/v0.6/updates.png" width="49%" alt="Check for updates: a button opens the download page in the browser, with an optional reminder every three weeks">
</p>

8 bugs are gone too, and **0.6.5** fixes play and pause in more music apps and hanging up from the island. Everything in detail: [changelog](CHANGELOG.md).

## 🔒 Your data stays on your phone

**Islet transmits no data. Everything it sees stays on your smartphone.**

- **The internet stays off until you turn it on.** Only the search for updates uses it, only to ask GitHub for new versions. [One file](app/src/main/java/app/islet/update/Github.kt) does that, and a test makes sure that no other one can
- No account, no analytics, no ads, no cloud
- Notifications, calls, music and location are only used to draw the island and are never saved
- Only your settings are stored – on the phone, and not in the cloud backup

What each permission is for: [PRIVACY.md](PRIVACY.md)

## What it does

<p align="center"><img src="docs/images/preview.gif" alt="Calls, navigation and subway rides in the island"></p>

| | |
| --- | --- |
| **Music** | Cover, wavy progress, controls, audio output. If you like, the island opens for a moment on every new song |
| **Calls** | The caller's picture leaps out as a coin and floats in liquid light. Answer, decline, mute, speaker |
| **Navigation** | Each way of getting around has its own view: a 3D road with your speed, bus and train with line, stops, platform and delay, taxis with waiting time and plate, and a quiet path when you walk |
| **Clock** | Timer, stopwatch and alarm |
| **Live updates** | Deliveries, rides, recordings – any ongoing notification with progress |
| **Brief alerts** | Charging, wireless charging, low battery, headphones, silent, Do Not Disturb, airplane mode, internet, payments, unlock, notifications |
| **Charging** | If you like, a small island with the battery level. Press it for time, power and temperature |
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
| ✅ **Works** (tested) | Pixel 10<sup>0, 2</sup> · Pixel 11 Pro XL<sup>1</sup> · Moto G84<sup>1</sup> · Samsung Galaxy A55 5G<sup>1</sup> · Nothing Phone (3a)<sup>1</sup> · OnePlus Nord 5<sup>1</sup> · Samsung Galaxy Z Fold7<sup>1</sup> · Samsung Galaxy S25<sup>1</sup> · Samsung Galaxy S25 Ultra<sup>1</sup> · Pixel 8 Pro<sup>1</sup> · Samsung Galaxy A56 5G<sup>1</sup> · Redmi 12 5G<sup>1</sup> · Tecno Pova Neo<sup>1</sup> · vivo V70 Elite<sup>1</sup> · Pixel 8a<sup>1</sup> |
| 🟢 **Very likely** | Other Pixel 6 to 9 · Pixel 10 Pro, 10 Pro XL, 10a · Pixel 11, 11 Pro |
| 🟡 **Probably**, with limits | Other Samsung Galaxy S21 to S26 · OnePlus 12 and newer · Nothing Phone (2) and newer · other foldables · phones with the camera in the corner · Android 12 |
| ❌ **Not at all** | Android 11 or older · iPhone and iPad · watches and TVs |

<sup>0</sup> Initial build · <sup>1</sup> Tested by a user · <sup>2</sup> Tested on an emulated device

Only ✅ has really been tested, the rest is an estimate. Reasons and details are in the [full list](docs/devices.md).

## Updates

Pick what suits you:

- **Automatically** (from v0.6.Christmas): turn on *Search for updates automatically* at the bottom of the start page. Islet tells you when there is something new, shows what it is and installs it if you want. It is off until you turn it on, because it needs the internet
- **By hand** (from v0.6): *Check for updates* in the same place opens the releases in your browser, with a reminder every three weeks
- **On GitHub:** *Watch → Custom → Releases* sends you a message with every new version
- **With [Obtainium](https://github.com/ImranR98/Obtainium):** add `https://github.com/apollofredi26/Islet` and turn on *Include prereleases*

New versions install over the old one and keep your settings. What the numbers mean: [docs/versions.md](docs/versions.md).

## Languages

Islet follows the language of your phone.

| Language | Regions |
| --- | --- |
| English | United States, United Kingdom, Canada |
| German | Germany, Austria, Switzerland |
| French | One version for all regions |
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
- [Version numbers](docs/versions.md) – what the three digits stand for
- [Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md)

## Using the code

> [!CAUTION]
> **Important:** Please don't sell Islet or publish it as your own app. It has no open source license, so all rights stay with me (apollofredi26).
>
> You're welcome to read the code, build Islet for yourself and try things out.

## Credits

- Typeface: Google Sans Flex, [SIL Open Font License 1.1](app/src/main/assets/licenses/GoogleSansFlex-OFL.txt)
- Icons: Material Icons, Apache License 2.0

Islet is a private project and not affiliated with Apple or Google. Trademarks belong to their owners. People, places and companies in the pictures are examples.
