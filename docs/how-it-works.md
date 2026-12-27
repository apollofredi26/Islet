# How it works

```mermaid
flowchart LR
    N[Notifications] --> L[IslandNotificationListener]
    M[Media sessions] --> L
    S[System: battery, ringer, Bluetooth, torch] --> D[Monitors]
    L --> P[NotificationParser]
    P --> H[IslandHub]
    D --> H
    H --> O[OverlayController]
    O --> I[IslandSurface]
```

| Folder in `app/src/main/java/app/islet` | Contents |
| --- | --- |
| `core` | Activities and alerts, geometry, scenes, reading of journeys and directions |
| `service` | The connection to Android: notifications, media, battery, Bluetooth, torch, speed |
| `overlay` | The island: animations, views, gestures |
| `overlay/halo` | Light and scenes as shaders |
| `overlay/model` | 3D objects as shaders |
| `ui` | The app with all settings |
| `demo` | The examples behind the *Try it* buttons |

## Windows

The accessibility service draws the island in a window of its own type, so it lies above the status bar and the lock screen. That window can't be touched. A second, invisible one of exactly the size of the island takes the touches – everything next to the island still reaches the app underneath. A third window for the light along the screen edge exists only while the light runs.

## Scenes

`IslandHub` holds everything that is going on. From this the `OverlayController` picks one scene – idle, compact, expanded, alert, Gemini – and `IslandSurface` animates from one to the next. Its layers, from back to front:

1. Light around the island
2. Fine gray outline
3. The black shape, with bubbles that merge like drops
4. Colored mist or a scene such as the road, the rails or the light of a call
5. 3D objects, which may leave the island
6. Text and buttons

## What may be shown

Every activity belongs to a topic such as calls or charging. A topic has parts, like the amount of a payment, and looks: light, light along the edge, 3D and vibration. Settings only remember what is turned **off**, so something new is always on at first. `core/Topic.kt` takes away what isn't wanted before a scene is picked, so no view has to ask by itself.

## 3D without models

There isn't a single model file. Every object is a formula: a signed distance field that a shader walks through for each pixel, with light, reflections and shadow. Road, tunnel and torch beam work the same way. This needs Android 13. Older versions get icons and simple gradients.

## Reading a journey

Navigation apps offer no interface, only text. `TripParser` picks the line, direction, stops, platform and times out of it. If an app doesn't say how you travel, `TravelSense` infers it from how fast the distance to the next turn shrinks: forty meters in thirty seconds is a pedestrian. That needs no location.
