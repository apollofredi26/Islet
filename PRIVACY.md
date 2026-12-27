# Privacy

**Islet transmits no data. Everything stays on your smartphone.**

Nothing you see in the island ever leaves your phone through Islet. There are no accounts, no analytics and no ads.

The only thing Islet can use the internet for is the search for updates. It is **off until you turn it on**, and the app warns you before. Up to v0.6.5 Islet had no internet permission at all. Android has no switch for this permission, so from v0.6.Christmas on every version carries it, but Islet doesn't open a single connection while the search is off.

| Permission | What for | Needed? |
| --- | --- | --- |
| Accessibility service | Draws the island on top of apps, the status bar and the lock screen. Ends a phone call when you press the red button in the island. Reading screen content is switched off (`canRetrieveWindowContent="false"`). Only the name of a window that opens is looked at, to notice Gemini. | Yes |
| Notification access | Music, calls, timers, navigation, live updates and notifications come from here. | Yes |
| Bluetooth | Name and battery level of headphones that connect | Optional |
| Location | Your speed while a navigation is running, only if you turn it on. Nothing but the current speed is kept, in memory. | Optional |
| Network and Wi-Fi state | Notices that the internet or the hotspot goes on or off. Also shows the internet in the empty island, if you turn that on. This does not allow a connection. | Automatic |
| Screen recording detection | Shows the red indicator while the screen is recorded | Automatic |
| Internet | Only for the search for updates, see below | Off until you turn it on |
| Installing apps | Only to hand its own updates to Android, which asks you every time | Off until you turn it on |
| Battery optimization exemption | Keeps Android from stopping the island in the background | Optional |

## Updates

**Off (the default):** *Check for updates* only opens the releases page in your browser. What happens there is between your browser and GitHub.

**On:** once a day, and when you open the app, Islet asks `api.github.com` for the list of its versions. If you press *Install now*, it downloads the file from `github.com`. Nothing is sent along: no name of the phone, no identifier, no cookie. Like any website you visit, GitHub sees your IP address, see their [privacy statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).

Before an update is installed, Islet compares the checksum, and Android only accepts files with the same signature as the installed app.

All of this is in [one short file](app/src/main/java/app/islet/update/Github.kt). A test fails if any other part of Islet tries to use the internet.

## What is stored

Only your settings, the day you last looked for updates, the version you skipped, and which apps have been in the island, so that you find them at the top of the list where you turn them off. Only the names of these apps, not what they showed. All of it stays on the phone. They are excluded from the cloud backup of Android. When you set up a new phone directly from the old one, they move along.

Notifications, calls, music and location are never saved. They are held in memory for as long as the island shows them.

## Reports

*Activities → Troubleshooting* creates a text about what Islet read from a notification. It stays on the phone until you copy or share it yourself. **It can contain street names, stops and message titles**, so have a look before you pass it on.
