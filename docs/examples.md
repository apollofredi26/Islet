# Examples

There is no Islet SDK, and you don't need one: Islet reads ordinary Android notifications. If your app posts a good notification, it is in the island.

All examples are in [`examples/IslandExamples.kt`](../examples/IslandExamples.kt) and are checked by a [test](../app/src/test/java/app/islet/ExamplesTest.kt).

## A delivery

Anything *ongoing* with a progress becomes a live activity. The color of the notification becomes the color of the ring and the light.

```kotlin
Notification.Builder(context, channel)
    .setSmallIcon(R.drawable.ic_pizza)
    .setContentTitle("Pizza is on its way")
    .setContentText("Arriving in 12 minutes")
    .setProgress(100, 62, false)
    .setColor(0xFFFF7A3C.toInt())
    .setOngoing(true)
    .setOnlyAlertOnce(true)
    .build()
```

## A countdown

Post it once. The island counts on its own.

```kotlin
Notification.Builder(context, channel)
    .setSmallIcon(R.drawable.ic_tea)
    .setContentTitle("Tea")
    .setWhen(endsAt)
    .setUsesChronometer(true)
    .setChronometerCountDown(true)
    .setOngoing(true)
    .build()
```

## Directions

Use `CATEGORY_NAVIGATION`, put the distance into the title and the instruction into the text. Islet reads the turn from the words, and the arrow from the large icon if the words don't help.

```kotlin
Notification.Builder(context, channel)
    .setSmallIcon(R.drawable.ic_navigation)
    .setCategory(Notification.CATEGORY_NAVIGATION)
    .setContentTitle("350 m")
    .setContentText("Turn right onto Linden Avenue")
    .setSubText("12 min · 7.4 km · 14:32")
    .setOngoing(true)
    .build()
```

## A train ride

```kotlin
Notification.Builder(context, channel)
    .setSmallIcon(R.drawable.ic_train)
    .setCategory(Notification.CATEGORY_NAVIGATION)
    .setContentTitle("Get off at Union Square")
    .setContentText("Q train towards Coney Island · 3 stops")
    .setSubText("Track 2 · 18 min · Arrive at 2:26 PM")
    .setOngoing(true)
    .build()
```

| Write this | Islet shows |
| --- | --- |
| `Q train`, `Central line`, `Line 1`, `U2`, `ICE 577`, `Bus 14`, `RER A`, `2号线` | Badge with the line, in the color of its kind |
| `towards …`, `Richtung …`, `vers …`, `开往 …`, `→ …` | Direction |
| `Get off at …`, `Aussteigen: …`, `Descendez à …`, `在 … 下车` | Your stop |
| `3 stops`, `3 Haltestellen`, `3 arrêts`, `3站` | Stops left. At one, the phone vibrates |
| `Track 2`, `Platform 2`, `Gleis 2`, `Voie 2`, `2站台` | Platform |
| `+3`, `3 min late`, `retard de 3 min`, `晚点3分钟` | Delay |

If the notification uses `ProgressStyle` with points (Android 16), they become the stops on the line.

## A call

`CallStyle` gives the island its two big buttons.

```kotlin
Notification.Builder(context, channel)
    .setSmallIcon(R.drawable.ic_call)
    .setContentText("Mobile")
    .setStyle(Notification.CallStyle.forIncomingCall(person, declineIntent, answerIntent))
    .setFullScreenIntent(answerIntent, true)
    .setOngoing(true)
    .build()
```

Give the `Person` an icon: it becomes the coin, and its colors become the light.

## Music

Nothing to do. Every app with a media session is in the island.

## Not showing up?

- The notification has to be *ongoing* – otherwise it is a brief alert, and those are off by default.
- *Activities → Troubleshooting* in Islet shows what arrives and what Islet makes of it.
