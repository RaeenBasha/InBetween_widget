# InBetween

An Android home-screen widget for couples. It shows her name on one side, his name on the
other, and **in between** how long you've been together, in years, months and days, over a
little landscape that follows the day.

```
 ┌──────────────────────────────────────────┐   4×1
 │  Ayesha     3      4      12      Omar   │
 │           YEARS  MONTHS  DAYS            │
 └──────────────────────────────────────────┘

 ┌──────────────────────────────────────────┐   4×2
 │                    ♥                     │
 │  Ayesha     3      4      12      Omar   │
 │           YEARS  MONTHS  DAYS            │
 │                 MARRIED                  │
 │  “Grow old along with me! The best is    │
 │      yet to be.” — Robert Browning       │
 └──────────────────────────────────────────┘
```

## Features

- **4×1 by default.** Stretch it to **4×2** to add a romantic one-line quote. A new quote is
  picked at random every 12 hours, at midnight and noon. The quotes are in
  `app/src/main/res/values/quotes.xml`; add your own there.
- **Scenery that follows the day:**
  - **Morning:** the sun rising over the hills
  - **Daytime:** blue sky with the sun crossing it, highest at midday
  - **Evening:** a sunset
  - **Night:** stars and the moon in tonight's real phase, mirrored in the southern hemisphere
- **Live weather (optional):** turn it on in the app to see rain, drizzle, thunderstorms,
  snow, fog or clouds as they are outside, with your local sunrise and sunset times.
- **Refresh:** tap the ↻ button in the corner of the widget, or **Refresh scenery now** in
  the app. The widget also redraws by itself at least every 3 hours.

### Battery

- The scene is drawn once into a still image, so nothing animates.
- Redraws between the 3-hourly updates (sunrise, sunset, noon, midnight) wait until your
  screen is next on, so they never wake the phone.
- The weather is fetched at most every ~3 hours, and only when you're online. Android
  schedules it alongside other apps' background work.
- Location is read only while the app is open, and only coarse location is used. The widget
  never asks for background location.

### Privacy

Live weather is off by default. When it's on, your approximate location, rounded to about
1 km, is sent to [Open-Meteo](https://open-meteo.com), a free weather service that needs no
account. Nothing else leaves the phone.

## Using it

1. Open the **InBetween** app.
2. Enter her name and his name, pick whether you're together, engaged or married,
   and pick the date it started. Tap **Save**.
3. Optional: under **Scenery**, turn on **Show live weather** and allow location.
4. Long-press your home screen → **Widgets** → **InBetween**, and drag it onto the screen.
   Stretch it to two rows to show the quotes.

Tap the widget at any time to change the details. The count rolls over every midnight.

## Getting the APK

Every push builds the app with GitHub Actions. Open the **Actions** tab, select the latest
**Build APK** run and download the **InBetween-apk** artifact. Unzip it and install the
`.apk` on your phone (you'll need to allow installing apps from unknown sources).

The same run also has a **scenery-previews** download with pictures of the widget in
every time of day, weather and moon phase.

The APK is signed with a debug key, which is fine for installing on your own phone. Set up
your own signing key before publishing to the Play Store.

## Building locally

Open the project in Android Studio, or with the Android SDK installed run:

```bash
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

## Project layout

| File | What it does |
| --- | --- |
| `app/src/main/java/com/inbetween/widget/MainActivity.kt` | Setup screen for names, relationship type and start date |
| `app/src/main/java/com/inbetween/widget/CoupleWidgetProvider.kt` | Builds the widget for each size and schedules redraws |
| `app/src/main/java/com/inbetween/widget/CoupleData.kt` | Saves the details and works out years, months and days |
| `app/src/main/java/com/inbetween/widget/SceneRenderer.kt` | Paints the sky, sun, moon, hills and weather |
| `app/src/main/java/com/inbetween/widget/SceneState.kt` | Works out the time of day and moon phase |
| `app/src/main/java/com/inbetween/widget/WeatherStore.kt` | Fetches and caches the weather |
| `app/src/main/res/layout/widget_compact.xml`, `widget_large.xml` | The 4×1 and 4×2 layouts |
| `app/src/main/res/values/quotes.xml` | The romantic quotes |

Requires Android 8.0 (API 26) or newer. An iPhone version would need a separate SwiftUI
WidgetKit app.
