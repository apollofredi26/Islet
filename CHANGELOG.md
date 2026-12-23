# Changelog

[What the version numbers mean](docs/versions.md)

## 0.6.5

Only fixes, nothing to set up.

- **Holding the empty island** really opens Gemini. Before, only the light came: the Google app turns away other apps that ask for the assistant. Islet now does the same as the held power button, and the light goes out if nobody comes
- **Play and pause** work with players that ignore the official command, the same way next and previous already do. Reported for Apple Music
- **Hanging up** ends a phone call right away, without opening the call screen first. It also works if the phone app has no button for it in its notification. Reported on a Galaxy S25 Ultra
- **Tapping the island during a call** shows the buttons instead of opening the phone app
- **Camera in a corner:** the island stays in the middle of the screen. Before, half of it was outside, for example on a Galaxy S10, a Pixel 5 or the inner display of a foldable
- **Android 12**, where light and 3D objects are not possible: calls show the picture or the initials, wireless charging is readable, driving has a simple road, and the settings say what needs Android 13
- A notification about a call that is already over no longer counts as a running call

The page with what's new comes up once after every update, with the features of 0.6 for those who skipped that version.

## 0.6

Built from your wishes. Both new features are optional and off until you turn them on.

### New
- **Open on a new song:** the island grows for a moment when the track changes. You choose for how long, and it stays small while the music app itself is open
- **Battery while charging:** a small island with the percentage. Press it for the remaining time, power and temperature
- **Your own timing:** decide after how many seconds the large view closes, or keep it open
- **Check for updates:** a button at the bottom of the start page opens the releases in your browser, and every three weeks the app suggests a look. Islet still has no internet permission, so it can't check by itself
- A page that shows what's new, once after the update

### Fixed
- Next and previous work with players that ignore the official command: Islet notices that nothing happened, tries another way and remembers what worked. Reported for Apple Music and confirmed there
- Several messages from one app no longer restart the big animation. The text is swapped, later ones come in quietly, and a flood is left out
- Skipping quickly could briefly bring back the cover of the song before, or a player that was already closed
- One alert instead of several when a wireless pad or a loose cable connects repeatedly, and when Do Not Disturb or the ringer report the same state twice
- Large system fonts no longer push texts out of the island
- The island stays the right way round in languages that are written from right to left
- Times of pieces longer than an hour stay on one line
- The app says so when the island is switched off, instead of showing examples that do nothing

## 0.5

The first preview. Not finished yet, and tested on a Pixel 10 only.

### The island
- Classic wide or slim shape, aligned with the front camera, up to three activities at once
- Music, calls, timer, stopwatch, alarm, live updates, Quick Share, hotspot, screen recording, flashlight
- Brief alerts with 3D objects that leap out of the island and return to it
- Light around the island and along the edge of the screen
- Gemini glow, and Gemini on hold
- Unlock animation as a hologram or as rings
- Stretches like rubber when you pull it, without ever showing the camera

### Calls
- The caller's picture as a floating coin in liquid light, in the colors of the picture
- Large buttons to answer and decline; mute, speaker and hang up during the call

### Navigation
- Driving: 3D road, car, speed, arrival
- Bus and train: line, direction, stop, stops left, platform, delay, departure, arrival, and a strong vibration before your stop
- Taxi: minutes, car, license plate
- Walking: small and calm, nothing opens by itself

### Privacy
- No internet permission: no data is transmitted, everything stays on the phone
- Settings are excluded from the cloud backup

### Languages
- English (US, UK, Canada), German (Germany, Austria, Switzerland), Chinese (simplified, traditional)
- Miles or kilometers, 12 or 24 hours, following the phone and the navigation app
