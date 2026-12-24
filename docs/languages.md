# Languages

Islet follows the language and region of the phone. On Android 13 and newer you can also choose a language just for Islet: *Settings → Apps → Islet → Language*.

| Folder in `app/src/main/res` | Language |
| --- | --- |
| `values` | English (US), and every language Islet doesn't speak |
| `values-en-rGB`, `values-en-rCA` | What differs in the UK and Canada |
| `values-de` | German |
| `values-de-rAT`, `values-de-rCH` | What differs in Austria and Switzerland |
| `values-fr` | French |
| `values-b+zh+Hans` | Chinese, simplified |
| `values-b+zh+Hant` | Chinese, traditional |

![The same ride in New York, London, Toronto, Berlin, Vienna, Lausanne, Paris, Beijing and Taipei](images/languages.png)

## More than words

- **Units:** what the navigation app writes counts. If it says miles, Islet shows miles and mph. If it says nothing, the region decides.
- **Time:** 12 or 24 hours, as set on the phone.
- **Examples:** the *Try it* buttons use a line, a currency and a license plate from your region.

## Reading other apps

Other apps write in the language of the phone too, so Islet has to understand them:

- [`Directions.kt`](../app/src/main/java/app/islet/core/Directions.kt) reads distances and turns: *350 m*, *0.2 mi*, *tournez à droite*, *200米后右转*
- [`Trip.kt`](../app/src/main/java/app/islet/core/Trip.kt) reads lines, stops, platforms and times
- `roleFor` in [`Util.kt`](../app/src/main/java/app/islet/core/Util.kt) recognizes buttons such as *Answer*, *Annehmen*, *Répondre* or *接听*
- [`Payments.kt`](../app/src/main/java/app/islet/service/Payments.kt) reads amounts

Google does not document the exact wording of its notifications. If something is missing on a ride, the report under *Activities → Troubleshooting → Analyze navigation* shows why.

## Adding a language

1. Copy `values/strings.xml` to `values-<code>/strings.xml` and translate it. Android lists the language in its settings by itself.
2. Add the words other apps use to the four files above.
3. Add cases to [`LanguagesTest.kt`](../app/src/test/java/app/islet/core/LanguagesTest.kt) and a class to [`LanguageRenderTest.kt`](../app/src/test/java/app/islet/LanguageRenderTest.kt).
4. Run the tests and look at `app/build/shots/lang/<code>`: nothing may be cut off.
