# Google Play listing: ready-to-paste text

Everything below is for the Play Console. Change any wording you like.

## App details

| Field | Value |
| --- | --- |
| App name (max 30) | `InBetween: Couple Widget` |
| Default language | English (United States) – en-US |
| App or game | App |
| Free or paid | Free (this can't be changed to paid later) |
| Category | Lifestyle |
| Tags | Dating, Relationships (choose what Play offers) |
| Contact email | your developer email |
| Website | `https://github.com/RaeenBasha/InBetween_widget` |
| Privacy policy URL | `https://github.com/RaeenBasha/InBetween_widget/blob/main/PRIVACY.md` |

### Short description (max 80)

```
Your love story on your home screen: years, months & days together.
```

### Full description (max 4000)

```
Every love story deserves a little space on your home screen.

InBetween is a simple, beautiful widget for couples. Her name sits on one side, his on the other, and in between is how long you've been together, counted in years, months and days. Whether you're dating, engaged or married, it quietly counts every day you share.

♥ YOUR STORY AT A GLANCE
• Your two names, with the years, months and days you've been together in between
• Works for dating, engaged and married couples
• The count updates by itself every midnight

🌄 A SKY THAT FOLLOWS YOUR DAY
• Morning: the sun rising over the hills
• Afternoon: a bright sky with the sun overhead
• Evening: a warm sunset
• Night: the stars and the moon, in tonight's real phase
• Optional live weather: see rain, snow, fog, clouds or a thunderstorm when it's happening outside

💌 ROMANTIC QUOTES
Stretch the widget to 4×2 for a new quote every 12 hours: words on love, romance and marriage from Shakespeare, Rumi, Neruda, Gibran, Austen, the Brontës and other great poets and writers.

📱 ON YOUR LOCK SCREEN TOO
On phones and tablets that allow lock-screen widgets, add InBetween there and see your story every time you pick up your phone.

🎨 MAKE IT YOURS
Set the background transparency anywhere from 0% to 100%, from the full scenery to just your names floating over your wallpaper.

🔋 LIGHT ON YOUR BATTERY
Nothing animates in the background. The scenery redraws a few times a day, and the weather is fetched at most every 3 hours, only when you're online.

🔒 PRIVATE BY DESIGN
No account, no ads, no tracking. Your names and date never leave your phone. Live weather is off until you turn it on.

HOW TO USE
1. Open InBetween and enter both names, your relationship and the day it began.
2. Long-press your home screen, tap Widgets and drag InBetween into place.
3. Stretch it to two rows for daily romantic quotes.
```

## Graphics

| Asset | Size | Notes |
| --- | --- | --- |
| App icon | 512 × 512 PNG | Export from the app's heart icon. |
| Feature graphic | 1024 × 500 PNG/JPG | For example, a sunset scene with the widget on it. |
| Phone screenshots | 2–8 images, 9:16, at least 1080 px wide | Take them on your phone: the widget on your home screen at different times of day, the 4×2 version with a quote, and the setup screen. |

## App content forms

**Privacy policy:** use the URL above.

**Ads:** No, the app does not contain ads.

**App access:** All functionality is available without special access (no login).

**Content rating** (IARC questionnaire):
- Category: "All other app types"
- Answer **No** to every question about violence, sexuality, language, controlled
  substances, gambling, user interaction, sharing location with other users, and
  purchases.
- Expected rating: Everyone / PEGI 3.

**Target audience:** 18 and over. Choosing ages under 13 brings in the Families
policy, which isn't needed for this app.

**News app:** No. **COVID-19 tracing:** No. **Government app:** No. **Financial features:** None.
**Health:** None.

### Data safety

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** |
| Do you provide a way for users to request that their data is deleted? | **No**. The developer stores nothing; uninstalling removes all data. |

Data types: only **Location → Approximate location**:

| Question | Answer |
| --- | --- |
| Collected | Yes |
| Shared | No. Sending it to a service provider (Open-Meteo) that processes it for you doesn't count as sharing. |
| Processed ephemerally | Yes |
| Required or optional | Optional: users can choose |
| Why is it collected | App functionality (local weather, sunrise and sunset) |

Everything else (names, dates) stays on the device, so you don't declare it.

**Location permission:** the app uses only foreground, approximate location, so Play's
background-location declaration form does not apply.

## Release steps

1. Create the app in the Play Console with the details above.
2. Fill in every item under **Policy → App content** using this page.
3. Fill in the **Main store listing**: text and graphics.
4. **Testing → Closed testing:** create a track and upload `InBetween-play-store-aab`
   from the latest GitHub build. Leave **Play App Signing** on (the default).
5. Add at least 12 testers (their Gmail addresses), share the opt-in link, and keep them
   opted in for 14 days. New personal accounts must do this before going public.
6. After 14 days, apply for production access from the dashboard, then release to
   **Production**.

For every update, raise `versionCode` in `app/build.gradle.kts`. Play refuses a
`versionCode` it has seen before.
