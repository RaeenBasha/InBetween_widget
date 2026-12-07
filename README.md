# InBetween

An Android home-screen widget for couples. It shows her name on one side, his name on the
other, and **in between** how long you've been together, in years, months and days.

```
 ┌──────────────────────────────────────────┐
 │               ♥                          │
 │   Ayesha    3 Years     Omar             │
 │             4 Months                     │
 │             12 Days                      │
 │             MARRIED                      │
 └──────────────────────────────────────────┘
```

## Using it

1. Open the **InBetween** app.
2. Enter her name and his name, pick whether you're together, engaged or married,
   and pick the date it started.
3. Tap **Save**.
4. Long-press your home screen → **Widgets** → **InBetween**, and drag it onto the screen.

Tap the widget at any time to change the details. The count rolls over every midnight.

## Getting the APK

Every push builds the app with GitHub Actions. Open the **Actions** tab, select the latest
**Build APK** run and download the **InBetween-apk** artifact. Unzip it and install the
`.apk` on your phone (you'll need to allow installing apps from unknown sources).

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
| `app/src/main/java/com/inbetween/widget/CoupleWidgetProvider.kt` | Draws the widget and refreshes it at midnight |
| `app/src/main/java/com/inbetween/widget/CoupleData.kt` | Saves the details and works out years, months and days |
| `app/src/main/res/layout/widget_couple.xml` | The widget layout |

Requires Android 8.0 (API 26) or newer. An iPhone version would need a separate SwiftUI
WidgetKit app.
