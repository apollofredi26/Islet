# Contributing

Ideas, bug reports and translations are welcome.

## Reporting a problem

Open an issue and pick a template. Reports about [devices](docs/devices.md) that nobody has tried yet are especially useful. For navigation, clock or Gemini problems the most helpful thing is the report from *Activities → Troubleshooting*. It shows what the other app wrote and what Islet understood. **Remove addresses and names before you post it.**

## Changing code

1. Follow [docs/building.md](docs/building.md).
2. Run the tests: `./gradlew :app:testDebugUnitTest`. They render every view with Android's real graphics, so a broken shader or a crash in a single frame is found without a phone.
3. Look at the pictures in `app/build/shots` for whatever you changed.

## Principles

- **The camera is never visible.** Whatever the island does, the cutout stays covered.
- **Text never collides with the camera** and never gets cut off, in any language.
- **Calm where it matters.** Walking navigation doesn't jump out. Every effect can be switched off.
- **No internet.** Only the search for updates uses it, and only if the user turned it on. Other features that need it don't fit.
- **No artwork from others.** Objects, light and icons are drawn here or come under a free license.
- **No text in code.** Everything visible belongs in `res/values*/strings.xml`.
