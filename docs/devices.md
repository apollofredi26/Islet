# Devices

**I tested Islet on a Pixel 10. It can't be promised that it works on any other device.**
Everything below the first section is an estimate, based on the camera, the Android version and how each maker treats apps in the background. Nobody has confirmed those devices yet.

| | Meaning |
| --- | --- |
| ✅ | **Works** – tested on the real device, by me or by a user |
| 🟢 | **Very likely** – same kind of camera and Android, but not tested |
| 🟡 | **Probably** – should run, with limits or some adjusting |
| ❌ | **Not at all** – can't be installed, or has no use there |

## ✅ Works

| Device | Android | Notes |
| --- | --- | --- |
| **Pixel 10<sup>0, 2</sup>** | 17 | The phone Islet is made for |
| **Pixel 11 Pro XL<sup>1</sup>** | – | |
| **Moto G84<sup>1</sup>** | – | |
| **Samsung Galaxy A55 5G<sup>1</sup>** | – | |
| **Nothing Phone (3a)<sup>1</sup>** | – | |
| **OnePlus Nord 5<sup>1</sup>** | ColorOS 17 | |
| **Samsung Galaxy Z Fold7<sup>1</sup>** | – | The first foldable |
| **Samsung Galaxy S25<sup>1</sup>** | 17 | |
| **Samsung Galaxy S25 Ultra<sup>1</sup>** | – | |
| **Pixel 8 Pro<sup>1</sup>** | – | |
| **Samsung Galaxy A56 5G<sup>1</sup>** | – | |
| **Redmi 12 5G<sup>1</sup>** | HyperOS 2 | Works, but stutters a little on the slower chip |
| **Tecno Pova Neo<sup>1</sup>** | 15 | |
| **vivo V70 Elite<sup>1</sup>** | – | The island is gone for about a second when the screen turns off or on |
| **Pixel 8a<sup>1</sup>** | – | |
| **Samsung Galaxy S24+<sup>1</sup>** | 16 | Needs 0.7.1 or newer if bold font is turned on |

<sup>0</sup> Initial build · <sup>1</sup> Tested by a user · <sup>2</sup> Tested on an emulated device

## 🟢 Very likely

Camera hole in the top center and Google's own Android.

| Device | Notes |
| --- | --- |
| Pixel 11, 11 Pro | |
| Pixel 10 Pro, 10 Pro XL, 10a | |
| Pixel 9, 9 Pro, 9 Pro XL, 9a | |
| Pixel 8 | |
| Pixel 7, 7 Pro, 7a | Large effects may stutter. They can be switched off under *Design → Effects* |
| Pixel 6, 6 Pro, 6a | Same as Pixel 7. Needs Android 13 for light and 3D |

## 🟡 Probably

| Device | Why it is less certain |
| --- | --- |
| Other Samsung Galaxy S21 to S26 | Centered camera, but Samsung has its own live notifications and stops background apps sooner. Exempt Islet from battery saving |
| Samsung Galaxy Z Flip and other Z Fold | Same as above, and only the display with a centered camera fits |
| OnePlus 12 and newer, Nothing Phone (2) and newer | Centered camera, but a modified Android |
| Xiaomi, Oppo, Vivo, Honor, other Motorola phones with a centered camera | Often stop background apps very strictly. Some need *Autostart* or similar to be allowed |
| Pixel Fold, 9 Pro Fold, 10 Pro Fold, 11 Pro Fold | The outer display fits. Inside, the camera is in the corner or in the frame, and switching displays is untested |
| Pixel 4a, 4a (5G), 5, 5a | Camera in the top left corner. From 0.6.5 on the island stays in the middle of the screen, before it was cut off |
| OnePlus 11 and older flagships with the camera on the left | Same as above |
| Phones with a notch, or without a camera in the display | The island floats at the top. It has nothing to hide, and position and size need adjusting |
| Any phone with Android 12 | Everything works, with plain symbols and a simple glow. The colorful light and the 3D objects need Android 13 |

## ❌ Not at all

| Device | Why |
| --- | --- |
| Android 11 or older, such as Pixel 2 | Islet needs Android 12 and can't be installed |
| iPhone and iPad | Islet is an Android app |
| Phones that no longer run Android apps, such as those with HarmonyOS NEXT | Can't be installed |
| Watches, TVs and cars | Islet is made for phones |

## Tried it on yours?

[Open an issue](../../../issues/new?template=device.yml) and say how it went. A device moves to ✅ only when someone has really tested it.

What matters is not only the model: Android 13 or newer, a camera hole in the top center, and a maker who lets apps run in the background.
