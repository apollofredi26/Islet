# Privacy

**Islet transmits no data. Everything stays on your smartphone.**

Islet has **no internet permission**. Android does not let it open a connection, so nothing you see in the island can leave your phone through Islet. There are no accounts, no analytics and no ads.

| Permission | What for | Needed? |
| --- | --- | --- |
| Accessibility service | Draws the island on top of apps, the status bar and the lock screen. Ends a phone call when you press the red button in the island. Reading screen content is switched off (`canRetrieveWindowContent="false"`). Only the name of a window that opens is looked at, to notice Gemini. | Yes |
| Notification access | Music, calls, timers, navigation, live updates and notifications come from here. | Yes |
| Bluetooth | Name and battery level of headphones that connect | Optional |
| Location | Your speed while a navigation is running, only if you turn it on. Nothing but the current speed is kept, in memory. | Optional |
| Network and Wi-Fi state | Notices that the internet or the hotspot goes on or off. This does not allow a connection. | Automatic |
| Screen recording detection | Shows the red indicator while the screen is recorded | Automatic |
| Battery optimization exemption | Keeps Android from stopping the island in the background | Optional |

## Updates

Islet can't look for new versions. *Check for updates* only opens the releases page in your browser. What happens there is between your browser and GitHub.

## What is stored

Only your settings and the day you last looked for updates, on the phone. They are excluded from the cloud backup of Android. When you set up a new phone directly from the old one, they move along.

Notifications, calls, music and location are never saved. They are held in memory for as long as the island shows them.

## Reports

*Activities → Troubleshooting* creates a text about what Islet read from a notification. It stays on the phone until you copy or share it yourself. **It can contain street names, stops and message titles**, so have a look before you pass it on.
