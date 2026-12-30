# Installing Islet

1. Download `Islet.apk` from the [releases](../../../releases) and open it on your phone.
2. Allow **Accessibility** and **Notification access** in the app.
3. If the switches are grayed out: open *App info* of Islet, tap ⋮ at the top right and choose *Allow restricted settings*.

## Android warns about your personal and financial info

*"App was denied access – Access to this permission can put your personal and financial info at risk."*

Android shows this when an app was installed from a downloaded file and asks for accessibility or notification access. It depends on where the app came from and what it asks for, not on something that was found in it. The warning makes sense, because a bad app could do a lot with these permissions.

Islet uses accessibility to draw the island on top of other apps and to end a call when you press the red button. Reading the screen is switched off. What it does with each permission is in [PRIVACY.md](../PRIVACY.md), and the code is public. If you want to go on, step 3 above shows how.

## Play Protect asks for a scan

*"App scan recommended – Play Protect hasn't seen this app before."*

That is normal for a new app from outside the Play Store. Tap **Scan app** to let Google check it.

## Play Protect blocks the app

*"App blocked to protect your device – This app can request access to sensitive data."*

Some phones show this, others don't. In [many countries](https://developers.google.com/android/play-protect/warning-dev-guidance) Google blocks apps that were downloaded with a browser, file manager or messenger if they use accessibility, notification access or SMS – no matter what they do with it. Islet needs the first two to draw the island and to know what to show in it. It never reads your screen, and it stays offline unless you turn on the search for updates; see [PRIVACY.md](../PRIVACY.md).

**Please don't switch off Play Protect for Islet.** It protects you from other apps too. If you trust Islet, you can install it from a computer instead:

1. On the phone, open *Settings → About phone* and tap *Build number* seven times.
2. Open *Settings → System → Developer options* and turn on *USB debugging*.
3. Get Google's [platform tools](https://developer.android.com/tools/releases/platform-tools) on your computer, connect the phone and confirm the question on its screen.
4. In the folder with the APK, run:

```bash
adb install Islet.apk
```

5. Turn *USB debugging* off again.

This worked on an emulated Pixel 10 with Android 17. Tell us [how it went on your phone](../../../issues/new?template=device.yml).

## "App not installed" or a package conflict

Early builds, and those you build yourself, carry a different signature. Uninstall Islet once, then install it again. Your settings in Islet are lost.

## Getting updates

Download the new `Islet.apk` and open it. It installs over the old version and keeps your settings. How to hear about new versions: [Updates](../README.md#updates).

## Is this the real Islet?

Compare the SHA-256 in the release notes with your file, or check the [certificate](building.md).
