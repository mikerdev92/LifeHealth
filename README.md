# LifePlus

LifePlus is a private habit and health tracker for Android, with home-screen widgets. You log drinks, sleep, steps, phone use and your own habits. The app shows how close you are to each daily goal and how steady you have been over days and weeks.

- Everything stays on the phone. There is no account and no cloud.
- It is not a medical app. It gives no health score and no diagnosis.
- Application id: `com.health.lifeplus`. Kotlin, Jetpack Compose, Hilt, Room, DataStore and Glance widgets.
- Languages: English and Chinese (中文). All text is in `app/src/main/res/values/strings.xml` and `values-zh/strings.xml`.

The full product rules are in [Details/LIFEPLUS_PROJECT_REQUIREMENTS.md](Details/LIFEPLUS_PROJECT_REQUIREMENTS.md).

---

## Contents

1. [How progress is calculated](#1-how-progress-is-calculated)
2. [First start](#2-first-start)
3. [Lock screen](#3-lock-screen)
4. [Bottom bar](#4-bottom-bar)
5. [Today](#5-today)
6. [Quick add, edit and undo](#6-quick-add-edit-and-undo)
7. [Stats](#7-stats)
8. [Habit analysis page](#8-habit-analysis-page)
9. [Insights](#9-insights)
10. [Me](#10-me)
11. [Settings](#11-settings)
12. [Home-screen widget](#12-home-screen-widget)
13. [Effects levels: Low, Medium and High](#13-effects-levels-low-medium-and-high)
14. [Reminders and notifications](#14-reminders-and-notifications)
15. [Build and run](#15-build-and-run)

---

## 1. How progress is calculated

The Today screen, Stats, the habit analysis page and the widget all use the same rules.

**A day's completion** is `amount ÷ goal`, capped at 100%.

| Example (goal 4 cups) | Completion | Goal met? |
|---|---|---|
| No record that day | 0% (shown as "No record", not as zero) | No |
| 1 cup | 25% | No |
| 2 cups | 50% | No |
| 4 cups | 100% | **Yes** |
| 6 cups on a *limit* habit (for example coffee or cigarettes) | 100%, marked **over limit** | No |

- **Goal met** always means 100% of the goal.
- **A limit habit** has a maximum, not a target. Going past the limit is "over limit", shown in red.
- **The average over a period** is the sum of each day's completion divided by the number of days. Days without a record count as 0%.
  - Example: 25% yesterday and 25% today, over 7 days, gives (25 + 25) ÷ 7 = **7%**.
- **Missing data is never zero.** A habit with no record shows "No data" or "No record", never 0.

---

## 2. First start

| Step | What you see | What it does |
|---|---|---|
| 1 | Splash | Loads the app. |
| 2 | Profile questions: name, birthday, gender, height, weight, blood type | Name is required. Tap **Skip** on any optional step. **Continue** goes to the next question. |
| 3 | "Congratulations" | Your profile is created. |
| 4 | **Choose your visual effects** | The app checks the phone's Android version, memory, processor and graphics, then pre-selects Low, Medium or High (marked **Recommended**). Pick one and tap **Start**. You can change it later in Settings › Appearance. |
| 5 | Today | You are on the main screen. |

---

## 3. Lock screen

The lock appears only if you set a PIN or pattern in **Settings › Security & backup**.

| Action | Result |
|---|---|
| Draw the pattern (at least 4 dots) or enter the 6-digit PIN | Opens the app. A wrong attempt shows "did not match. Try again." |
| **Use fingerprint or face** | Unlocks with the phone's biometrics, where the phone supports them. |
| **Use pattern** / **Use PIN** | Switches between the two methods, if both are set. |
| Leave the app longer than the auto-lock timeout | The lock appears again the next time you open it. |

---

## 4. Bottom bar

The bar floats at the bottom of every main screen.

| Button | Result |
|---|---|
| **Today** | Opens today's dashboard. |
| **Stats** | Opens charts and habit balance. |
| **+** (center) | Jumps to Today and opens **Quick add** for any habit. |
| **Insights** | Opens plain-language notes about your habits. |
| **Me** | Opens your profile. |

---

## 5. Today

The main dashboard, from top to bottom.

### Header and date

| Tap | Result |
|---|---|
| ⚙ gear (top right) | Opens **Settings**. |
| **‹** | Shows the previous day. You can log and edit past days. |
| **›** | Shows the next day. It is disabled on today, because you cannot log the future. |
| The date text | Jumps back to today. |

### Today's goals card

This card shows a ring with the **overall %** (the average completion of every habit that has a goal) and "**X of Y goals met**" (habits at 100%).

- **Status line:** Needs attention, Catching up, Almost there, or Complete.
- **Quick next tip:** the habit to push next, or the limit habit you have gone over ("ease off …").

### Habit list

The habits are grouped by category: Drinks, Sleep, Physical activity, Digital habits and so on.

| Tap | Result |
|---|---|
| **All / Drinks / Sleep / …** chips | Show only that category. **All** shows every group. |
| **−** fire button | Removes one step (for example 1 cup) from the selected day. It is greyed out when there is nothing to remove. |
| **+** fire button | Adds one step to the selected day. |
| The value line (for example "2 / 4 cups") | Opens **Quick add** for that habit, so you can type an exact amount. |
| **Start** / **Stop** (timed habits such as Sleep and Reading, today only) | Starts a timer. **Stop** saves the time as a record. |
| **Auto** label | This habit fills itself (steps, screen-on, calls, messages). It has no −/+ buttons. **Not allowed** means the phone permission is missing. |

Each row also shows:

- the icon, which gently pulses when you go over a limit (High effects only);
- a progress bar;
- "Above your goal" in red for a limit habit you have gone past.

When you reach a goal on today's date, a **celebration** pops up. Tap anywhere to close it.

### Other cards

| Card | What it shows / does |
|---|---|
| **Daily Overview** rings | One ring per habit with a goal, with its % for the day. |
| **Hydration / Caffeine Summary** | Water and coffee totals, with a short message ("You've reached your water goal", "Within your coffee goal"). |
| **Steps Progress** / **Sleep Summary** | The value, the goal, a ring and a bar. Sleep also says "Good sleep" or "Below your goal". |
| **Activity Timeline** | Every entry for the day, with its time. Tap an entry to **edit or delete** it. **View all** / **Show less** expands or collapses the list. |
| **Habit Notes** | **Add note** / **Edit note**: a short note for the day ("How did today feel?"). **Save** stores it on the phone. |

If a timer ran past its safety limit, a banner asks you to confirm the end time. **Keep** saves the estimate. **Discard** drops it.

---

## 6. Quick add, edit and undo

| Where | Action | Result |
|---|---|---|
| Quick add sheet | Swipe or tap the habit carousel | Picks the habit. |
| Quick add sheet | **−** / **+** | Changes that habit by one step. |
| Quick add sheet | Type an amount, then **Add** | Logs exactly that amount. |
| Quick add sheet | **Close** or tap outside | Closes the sheet. |
| Edit entry dialog (from the timeline) | Change the value, then **Save** | Updates the record. |
| Edit entry dialog | **Delete** | Removes the record. |
| Undo bar (after any save, edit or delete) | **Undo** | Reverts the last change. |

---

## 7. Stats

At the top, choose **By date** or **By habits**.

### By date

| Control | Result |
|---|---|
| **Daily / Weekly / Monthly / Custom** | Chooses the period. **Custom** opens **From** and **To** date pickers. |
| **‹** / **›** | Moves to the previous or next period. |
| **Bar / Line** | Chooses the chart type. |
| Category chips | Filter the habit cards. |
| A habit card | Opens that habit's **analysis page** (section 8). |
| **Phone activity (auto)** card | **Allow call log**, **Allow SMS** and **Allow screen-on** ask Android for permission. **Refresh phone data** re-reads them. Numbers and message text are never stored. |

Each habit card shows the chart for the period, the average, min, max and streak, and the goal line.

### By habits: Habit balance

| Control | Result |
|---|---|
| **7 days / 15 days / 30 days** | Chooses the window. |
| Polygon chart | Each corner is a habit, and the further out the corner, the higher its average completion (section 1). |
| **Always done (80%+)** list | Habits you keep up well. |
| **Not doing well (under 50%)** list | Habits to work on. Each row says "Logged X of Y days". |
| "No records yet: …" | Habits with no record in the window. They are listed instead of being drawn at 0. |

---

## 8. Habit analysis page

Open it by tapping a habit card on **Stats**. **‹ Back** returns.

| Section | What it shows |
|---|---|
| **Hero** | The habit, its daily average and a verdict: On track, Within limit, Getting there, Improving, or Needs attention. |
| **7 days / 30 days / 90 days** | Chooses the window for everything below. |
| **Completion** | Ring = average daily completion (section 1). Also **Goal met** (100% days), **Days logged**, **Current streak**, **Best streak**, and "Over your limit on N logged days" for limit habits. |
| **Daily / Weekly trend** | A chart of the values, with ↑ / ↓ against the previous period. |
| **Consistency** calendar | **Full colour** = goal met (100%). **Light colour** = logged but below the goal. **Red** = over the limit. **Grey** = no record. 90 days shows a heatmap. |
| **When you do it** | Morning, afternoon, evening and night, from the times you logged entries yourself or with timers. |
| **By day of the week** | Average completion for each weekday. |
| **Best time to do it** | A suggested time, plus the reminders you already have for this habit. |
| **Why it's good / If you skip it** (or **Good when kept low / Not good when overdone** for limits) | General wellbeing notes. |
| **Health reference** | Reference daily targets, with sources. |
| **What your data says** | Short notes generated from your own records. |

---

## 9. Insights

This page shows gentle, plain-language notes from your recent logs: whether a habit is higher, lower or steady compared with the previous period, how sleep compares with your goal, and whether coffee or cigarettes went past your limit. It never suggests smoking or more coffee, and it is not a medical score. The rules are in [Details/INSIGHT_RULES.md](Details/INSIGHT_RULES.md).

---

## 10. Me

| Tap | Result |
|---|---|
| **Active profile** card | Shows name, photo and details. **Edit** changes the name, gender, birth date, height, weight, blood group and units. **Change photo** lets you upload a picture, take one with the camera, or remove it. |
| **Change profile** | Lists your profiles. Tap one to switch: Today, Stats, Insights and the widget then show that profile's data. |
| ⚙ gear | Opens **Settings**. |

---

## 11. Settings

### Manage profiles

| Action | Result |
|---|---|
| **New profile** | Creates another person's profile on this phone. |
| Tap a profile | Makes it the active profile. |
| **Delete** | Removes that profile and all its habits, logs and reminders. At least one profile must remain. |

### Add Habits

| Action | Result |
|---|---|
| Toggle on a habit | **On for Today** or **Off for Today**. Only habits that are on, and that have a goal, appear on Today, Stats and the widget. "Set a goal to activate" means it needs a daily goal first. |
| Drag the handle | Reorders groups and habits. Today follows the same order. |
| **New Habit Group** | Creates your own category. |
| **Add habit** | Opens the editor for a new habit in that group. |
| Tap a habit | Opens **Edit habit**: name, **daily goal**, **step** size (how much one **+** adds), colour and icon (built-in, **Upload** or **Camera**). Also **Reset goal to default**, **Archive** and **Delete habit**. |
| **Delete group** | Removes a custom group and its custom habits. The default groups stay. |

### Appearance

| Control | Result |
|---|---|
| **Example UI** | A live preview of the look you choose. |
| **Environment** | The scene and colour palette (Sunset, Twilight, Forest, Ocean, Aurora; light or dark). |
| **Living effect** | Auto, Snow, Rain, Shine, Wind, Petals or Off: moving weather over the background. **It works only on High effects.** On Low and Medium the choices are greyed out, with a note to switch to High. |
| **Effects & animations** | Low, Medium or High (section 13). **Your device** shows the Android version, memory, processor and graphics, plus the recommended level and why. |
| **Language** | English or 中文. Every text changes at once. |
| **Access Settings** | Toggles for Call, Message, Screen-on, Step Counter and Notifications. Each asks Android for its permission. |

### Reminders

| Action | Result |
|---|---|
| **Add reminder** | Set a name, time (hour, minute, ±1 min) and the linked habit. It rings every day. The list shows "Next: …". |
| **Quiet hours** | No reminders during the hours you choose. |
| **Skip when goal met** | No reminder if that habit already reached 100% today. |
| **Allow notifications** / **Allow exact timing** | Shown when Android blocks reminders or makes them late. Tap to fix it in system settings. |

### Widgets (widget designer)

See section 12.

### Security & backup

Opening this page asks for your password if one is set.

| Action | Result |
|---|---|
| **Choose PIN or Pattern**, then **Set password** | Sets the app lock. You enter or draw it twice to confirm. Only a secure signature is stored. |
| **Change password** / **Remove password** / **Switch to pattern / PIN** | Manage the lock. |
| **Auto-lock timeout** | How long the app may stay in the background before it locks again. |
| **Widget unlock duration** | How long the home widget stays unlocked after you unlock it. |
| **Hide content in recent apps** | Blanks the app in the recent-apps screen. |
| **Delete active profile data** | Removes all records, timers, notes and reminders of the active profile. The profile itself stays. |
| **Delete all data** | Does the same for every profile. |

### Backup

| Action | Result |
|---|---|
| **Choose profiles**, then **Export** | Saves the checked profiles to a JSON file. A warning explains that an unencrypted file can be read by anyone. **Export encrypted** uses the passphrase you enter. |
| **Export CSV** | A spreadsheet-friendly copy. |
| **Import JSON** / **Import encrypted** | **Replaces everything** on this phone with the file, after you confirm. |

---

## 12. Home-screen widget

The widget is the most important part of the app: you can log a habit without opening the app.

### Add a widget

1. Open **Settings › Widgets** and design the widget (below).
2. Tap **Add widget to Home screen**. On launchers that do not support this, long-press the Home screen, choose **Widgets** and pick **LifePlus**.

### Widget designer

| Control | Result |
|---|---|
| **Preview** | Shows exactly what the home widget will look like, live. |
| **Layout size** | **4×4**: list of habits with rings and −/+. **4×2**: a "Today's progress" ring and a short list. **2×2**: a single habit tile. |
| **Style** | **Glass**, **Soft** or **Solid**: how see-through the panel is. **On Low effects it is locked to Solid** and greyed out. |
| **Theme** | The scene and palette of the widget. |
| **Background opacity** | 60%, 75%, 88% or 100%. |
| **Display options** | **Progress bars**, **Show date**, **Quick + / −**. |
| **Emergency call** | Turn it on and add phone numbers. A red call button appears in the widget header. |
| **Profile for widget** | **Follow active profile**, or **Lock to current profile**. |
| **Home screen items** | Choose the habits to show (**On widget** / **Off widget**) and drag the handle to order them. |
| **Save widget settings** | Applies the design. Widgets already on the Home screen update. |

### Taps on the widget

| Tap | Result |
|---|---|
| **+** / **−** fire button | Adds or removes one step for that habit **without opening the app**. The bar and ring update in place. |
| Header or title | Opens the app. |
| 2×2 tile or 4×2 list | Opens the app. |
| Red **call** button | Opens the phone dialer with your emergency number. If you saved several numbers, you pick one first. |
| **Locked** widget (padlock) | Opens the unlock screen. After you unlock, the widget shows your data for the "Widget unlock duration" and you return to the Home screen. A locked widget shows no habit values at all. |

The widget's numbers, "X of Y goals" and colours use the same rules as the app (section 1). It refreshes by itself whenever you log in the app, change settings or switch profile.

---

## 13. Effects levels: Low, Medium and High

The level is chosen at first start (recommended from the hardware) and can be changed in **Settings › Appearance › Effects & animations**. It applies to the app **and** to the home widgets.

| | Low | Medium | High |
|---|---|---|---|
| Panels | Plain tinted, no blur | Frosted glass | Liquid glass with refraction |
| Animations | None: numbers, bars and rings show their final value at once | Short transitions | All animations |
| Living background (snow, rain…) | Off (choice greyed out) | Off (choice greyed out) | On |
| Looping shine, glow and pulses | Off | Off | On |
| Fire −/+ buttons | Still | Still | Animated |
| Widget glass edge | Off | Off | On |
| Widget frosted background | Off | On | On |
| Widget style (Glass / Soft / Solid) | Locked to Solid | Your choice | Your choice |
| Building screens | One part per frame, only near the screen | Near the screen | Near the screen |

**How the recommendation works:**

- **Low:** the phone reports low memory, has less than 3 GB of RAM or fewer than 4 cores, the processor is under 1.6 GHz, or the graphics are older than OpenGL ES 3.
- **Medium:** Android is older than 12, the phone has less than about 5.5 GB of RAM, fewer than 8 cores or a processor under 2.2 GHz, or the graphics are software or weak.
- **High:** none of the above.

---

## 14. Reminders and notifications

- A reminder notification has two buttons. **Log** adds one step to the linked habit. **Snooze** reminds you again later.
- If **Skip when goal met** is on and the habit reached 100% today, the reminder stays silent.
- Steps, screen-on time, calls and messages fill in automatically once you allow the matching permission. If a permission is missing, the habit shows **Not allowed**, never 0.

---

## 15. Build and run

1. Install Android SDK platform 36 and build-tools 36. Point `local.properties` at the SDK:

   ```
   sdk.dir=C:\\Android
   ```

2. Build from the project root:

   ```powershell
   .\gradlew.bat assembleDebug
   ```

3. Install the build on a connected phone or emulator, then start the app:

   ```powershell
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   ```powershell
   adb shell am start -n com.health.lifeplus/.MainActivity
   ```

To run the JVM tests:

```powershell
.\gradlew.bat testDebugUnitTest
```

Minimum SDK is 24, compile SDK is 37 and target SDK is 36. The Gradle wrapper uses Gradle 9.3.1.

### Where things live

| Path | Contents |
|---|---|
| `app/src/main/java/com/health/lifeplus/ui/` | Screens: `dashboard` (Today, Stats, Insights, Me, habit analysis), `me` (Appearance, effects), `widget` (designer), `onboarding`, `lock` |
| `app/src/main/java/com/health/lifeplus/domain/` | Calculations: goal math, period stats, habit analysis, habit balance, device check |
| `app/src/main/java/com/health/lifeplus/widget/` | The home-screen widget (Glance) and its effects |
| `app/src/main/java/com/health/lifeplus/data/` | Room database, preferences, device profiler |
| `app/src/main/res/values/strings.xml`, `values-zh/strings.xml` | All app text in English and Chinese; the health-reference numbers are only in `values/strings.xml` |
| `Details/` | Requirements, implementation plan, insight rules, design mockups (`Details/mockups/`) and reference art |
