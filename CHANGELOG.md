# Changelog

[What the version numbers mean](docs/versions.md)

## 0.7.5

A small update in between, about things you reported on GitHub.

### New
- **Room for the island:** your phone shows things of its own around the camera, and Android lets no app turn them off. A new page on the start screen opens the right settings: notification icons that slide under the island (if your phone has that setting), and live updates next to the time for calls, the clock and Maps (Android 16 and newer). The empty island can also wait in the camera while the phone is locked, so that the ring of face unlock has room
- **All apps at once:** turn every app in the list on or off with one tap. With a search it only counts for what was found

### Fixed
- Fixed a bug where your phone's own call panel could be seen behind the island for almost a second. Android doesn't allow turning it off, so the island now opens over it right away, and the buttons are there sooner. The small card without 3D is lower than the panel, so you still see it there
- Fixed a bug where app icons, pictures and 3D objects in the island were too bright. Icons now have the colours you know
- Fixed a bug where the name of the open tab was hard to read in the dark design

## 0.7.1

A small update in between.

### Fixed
- Fixed a bug where letters were missing or had white lines on some phones, reported on a Samsung Galaxy S24+. The font was one variable file, and the phone had to work out every weight by itself. Now each weight has a fixed file of its own

## 0.7

You asked for it: you decide what the island looks like and who gets in. Most of it is optional.

### New
- **A page for everything big:** calls, music, the clock, navigation, live updates, charging, notifications and more now have a page of their own under *Activities*. Tap the row to choose what is shown, such as the amount of a payment or the text of a message, and how it looks: light, light along the screen edge, 3D objects and vibration, for each one on its own. The switch next to it still turns the whole thing on or off
- **Any size you like:** the empty island can be as small as your camera. The sliders for width and height go further down too
- **Smaller without 3D:** alerts such as internet or charging are about as wide as the music, and calls are a small card with the picture, the name and the buttons
- **Apps you don't want:** turn single apps off in a list, or hold the open island and do it there
- **Time, battery and internet** left and right of the camera while nothing is going on. You choose what stands where, and nothing stands there until you do
- **Notifications that wait:** they stay for 3, 5 or 8 seconds, or until you swipe them away
- **Room for your music app:** if you like, the island hides the music while its own app is on the screen
- **Calls that stay small:** if you like, an incoming call only opens when you tap the island
- **Flashlight:** it stands in its off button now, and has a new symbol in the small island
- **Back into the camera:** if the empty island is hidden, everything springs out of the camera and back into it

### Fixed
- Fixed a bug where timers of more than an hour lost their last digit in the open island
- Fixed a bug where a missed timer stayed in the island with 0:00
- Fixed a bug where downloads from some apps, such as download managers, didn't show up. They write their progress in the heading of a group, in a view of their own or only as text
- Fixed a bug where text looked uneven when bold text is turned on in the system, for example on Samsung phones. Some letters were much thicker than others
- Fixed a bug where 3D objects still showed up in the open island although they were turned off
- Fixed a bug where slim alerts covered almost the whole status bar

## 0.6.Christmas

A special for the holidays, from December 1 to January 3. After that everything looks as usual, all by itself.

### New
- **Christmas objects:** Santa's sleigh with a reindeer flies in for airplane mode. The battery is a candle, as tall as it is full. Wireless charging is a snow globe in a string of lights, and the snow in it lies as high as the battery is full. Received files are presents that open, the bell has a bow, and the moon and your messages wear hats
- **Snow and lights:** snow lies on the island, a string of lights hangs from it, and it snows with every alert. While nothing happens the lights only glow, so the resting island isn't drawn again and again
- Both have a switch under *Design*
- **Search for updates automatically:** Islet looks for new versions once a day and when you open the app, shows what's new and installs it if you want. You can put it off for two days or skip a version. The island mentions a new version once. **Off until you turn it on**, because it needs the internet, and only for this. Everything about it: [privacy](PRIVACY.md#updates)
- **French:** the whole app, and Islet understands buttons, timers, directions, trips and payments in French notifications

### Fixed
- Fixed a bug where alerts from the time the display was off all came up at once after waking the phone, such as Do Not Disturb and the ringer. In deep sleep the clock that hides an alert stands still, so they waited until the morning
- Fixed a bug where switching Do Not Disturb also showed an alert for the ringer
- Fixed a bug where a running timer was gone from the island after the display had been off for a while, until the Clock app was opened. Islet now looks for it after waking up, and counts on by itself if only the notification disappeared
- Fixed a bug where timers from some clock apps showed 0:00 or no time at all. Samsung's clock keeps the time in a place of its own, and Lucid Alarm calls its timer a stopwatch. Reported on a Galaxy S25
- Fixed a bug where a running stopwatch from the same apps didn't show up in the island
- Fixed a bug where trips sometimes showed the departure time as the arrival time, if the app wrote both in separate lines
- Fixed a bug where Islet said the internet was back, although it had never said that it was gone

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
