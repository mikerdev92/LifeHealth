# LifePlus — implementation plan

This is the build spec for the app in this repository. Behavior comes from `LIFEPLUS_PROJECT_REQUIREMENTS.md`. Layout, color, and component shape come from `Details/mockups/photo_1` through `Details/mockups/photo_23`. Where a mockup and the requirements disagree, the rule in this file wins.

The product name is **LifePlus**. Package and application id: `com.health.lifeplus`. The mockups print “My Health” in the header; the app uses the same header layout with the name LifePlus and the tagline “Track · Analyze · Feel Better”.

## What the current MVP was

The previous app (`com.lifehealth.app`) stored one row per day for water, mood, sleep hours, steps, and notes, and showed a wellness score. That score is removed. Mood is not a built-in item. Existing installs of the old application id do not share a database with LifePlus, because the application id changes. New installs start on schema version 1.

## Screens and the photos

Bottom bar, taken from the single-phone mockups (photos 1, 3, 6, 15):

**Today · Stats · + · Insights · Me**

The center plus opens quick add. Manage Items, Reminders, Widget Designer, appearance, security, and backup open from Me. Sleep, edit-item, and the full timeline are drill-in screens.

| Photos | Build this |
|---|---|
| 1, 5 | Today: scenic header, date strip, item rows with value/goal, bar, and −/+, overview rings, summary cards, timeline, habit notes |
| 9 | Goal-progress ring (not a health score), item controls, add item, one reminder card |
| 3 | Sleep: duration, bedtime, wake, trend, shortfall versus the personal goal, notes, one plain-language insight. No Deep/Light/REM/Awake stages |
| 6, 15 | Statistics: one card per item, bars or a line, average, goal ring, period comparison, streaks, best and worst day, a table |
| 18 | Analytics filters: item, day/week/month/custom range, comparison, export |
| 8 | Insights: findings, gentle recommendations, streaks, weekly summary. No score out of 100 |
| 7, 22 | Edit item: name, icon, category, unit, goal, color, notes, quick-add steps, widget toggle, reminders, archive, delete. Two-part measurements (photo 22) use the multi type |
| 10, 11, 19, 20 | Manage items and new item. Types: counter, measurement, duration, yes/no, rating, event, multi-value |
| 13 | Reminders: per-item clock time and weekdays, quiet hours, snooze, daily cap, notification actions Log and Snooze, history |
| 2, 4, 14, 16, 20, 21 | Launcher widgets: glass sunset card, leaf header, clock, item rows, −/+, one-item and list sizes. Steps can show sync when a sensor is the source |
| 12, 17 | Widget Designer: Small, Medium, Large, Wide; live preview; reorder; five themes; Glass, Soft, Solid; toggles for bars, date, and quick actions |

Photos 1 and 5 are the same Today screen. Photos 4 and 16 are the same launcher widget.

## Rules that override the mockups

- Do not ship a health score out of 100 (photos 6, 8, 17, 21). The ring on Today is **goal progress** across items that have a goal.
- Do not draw sleep stages. Sleep is bedtime, wake time, and duration.
- Do not auto-backup to Google Drive (photo 17). Export is a local CSV or JSON file. Encrypted export is offered. Unencrypted export asks for confirmation.
- Reminders are local schedules. There is no online assistant and no learned behavior model. Optional rules: quiet hours, snooze, a daily notification cap, skip when the goal is already met.
- Do not recommend smoking, an unsafe caffeine target, or a medicine dose. See `INSIGHT_RULES.md`.
- Calories are not a built-in total. A person can add a custom item.
- Call counts and sent-message counts are manual. The app does not request call-log or SMS permission.
- A missing automatic value is shown as “No data”. It is never stored as zero.

## Visual system

Five palettes, each with light, dark, and system:

| Palette | Mood |
|---|---|
| Sunset | Default. Warm brown, gold edge, amber sun. This is the look of the photos |
| Twilight | Night purple, used by the sleep screen mood |
| Forest | Green |
| Ocean | Blue |
| Aurora | Violet and teal |

Theme rule, overridable by the user: Manual, time of day, season, weather, or gender. Manual always wins when selected. Season and weather are the user’s own offline choices.

Widget styles: Glass (default), Soft, Solid. Widgets simulate glass with translucent fills and a light edge. Glance cannot blur the wallpaper.

Item colors: water blue, coffee amber, cigarettes purple, steps green, sleep violet, reading blue, plus teal, pink, and coral. Pure red `#FF0000` is not used.

In-app glass is a translucent card, a hairline warm border, and a soft shadow. Backdrop blur (Haze) and AGSL shaders stay out until a minified release APK has room under the 15 MB per-ABI limit. Charts are Compose Canvas for the same reason.

The scenic header is drawn (gradient, sun, ridge) so the package does not carry large photographs. It follows the sunset, twilight, forest, ocean, and aurora moods in the photos.

Touch targets are at least 48 dp. Type uses sp. Buttons and icons have content descriptions. If the system animator scale is 0, animations are skipped. Content width is capped so a foldable or tablet does not stretch the phone layout edge to edge.

## Architecture

Kotlin, Jetpack Compose, MVVM, Hilt, Navigation Compose, Room, DataStore, Coroutines, Flow. Min SDK 19 with multidex and Java time desugaring. Compile and target SDK stay on the project’s current stable level. Release builds use R8 and resource shrinking.

- `domain` — totals, goal math, insight rules, backup crypto. No Android imports, so unit tests run on the JVM.
- `data` — Room, DataStore, repositories, step sync, usage-stats sync, JSON/CSV backup.
- `ui` — theme, components, screens, view models.
- `widget` — Glance widgets and the configure activity.
- `reminder` — alarms, notifications, boot reschedule.
- `work` — a deferrable WorkManager refresh (sessions, steps, widgets). It does not poll.

One active profile is stored in DataStore. Every query is filtered by profile id. Device steps and screen-on time attach only to the profile chosen for device tracking.

## Room schema (version 1)

- **profiles** — name, gender, birth date, height (cm), weight (kg), blood group, metric flag.
- **tracking_items** — per profile: title, icon, color, category, type, unit label, step, goal, goal type, min, max, decimals, order, enabled, archived, widget flag, analytics flag, notes, fallback max minutes, selection options, quick-add steps, aggregation (`SUM` or `LATEST`), built-in key.
- **records** — profile, item, local date, local time, time zone, value, optional second value, unit snapshot, source (`manual`, `sensor`, `usage`), estimated flag, note, optional session id.
- **sessions** — start and end epoch millis, estimated flag, needs-confirmation flag, time zone.
- **reminders** — item, hour, minute, weekday mask, enabled, label.
- **habit_notes** — one note per profile per date.
- **widget_instances** — app widget id, profile mode, item ids, palette, style, display toggles.

Disabling or archiving an item keeps its rows. Deleting an item removes that item and its records. Historical unit labels stay on the record when the item’s unit changes later.

Height and weight are stored as cm and kg. The UI converts for imperial entry.

## Default catalog

Seeded once for the first profile. Enabled at first launch, matching photo 1: Water, Coffee, Cigarettes, Footsteps, Sleep, Reading. Everything else is in the catalog and turned off until the user enables it.

| Item | Type | Aggregation | Unit | Step | Goal | Goal type |
|---|---|---|---|---|---|---|
| Water | quantity | sum | cups (1 cup = 200 mL) | 1 | 8 | minimum |
| Coffee | quantity | sum | cups | 1 | 4 | maximum |
| Milk | quantity | sum | cups | 1 | none | none |
| Fizzy drinks | quantity | sum | cups | 1 | none | none |
| Juice | quantity | sum | cups | 1 | none | none |
| Cigarettes | count | sum | times | 1 | 5 | maximum |
| Rice, bread, snacks | count | sum | servings | 1 | none | none |
| Footsteps | count | sum | steps | 1000 | 8000 | minimum |
| Bodybuilding | duration | sum | min | 5 | 45 | minimum, fallback 45 min |
| Health exercise | duration | sum | min | 5 | 30 | minimum |
| Sleep | duration | sum | min | 15 | 480 | minimum, fallback 480 min |
| Bowel movements, urination | event | sum | times | 1 | none | none |
| Sauna, foot massage, body massage, facial | duration | sum | min | 5 | none | none |
| Season, weather | selection | latest | — | — | none | none |
| Screen-on | duration | sum | min | 5 | none | maximum once the user sets one |
| Phone calls, sent messages | count | sum | count | 1 | none | none |
| Weight | quantity | latest | kg or lb from the profile unit setting | 0.1 | none | none |
| Reading | duration | sum | min | 5 | 30 | minimum |

Milk exists once, under drinks. Goals are starting settings, not medical advice.

Custom items support the same types, including a multi-value item (two numbers, latest value) for entries such as blood pressure.

## Daily logging

- Plus and minus apply the item’s step. The quick-add sheet also offers the item’s quick steps and a typed number.
- The daily total cannot go below the item minimum (default 0) or above an optional maximum.
- Weight and other latest-value items show the latest entry, not a sum. Plus and minus create a new reading from the previous one.
- Each save stores date, time, value, unit snapshot, profile, and source.
- The user can move the date strip and edit that day.
- Timeline rows can be edited or deleted. The last change can be undone.
- Empty items show “No data”, not 0, until a record exists.
- Dashboard, stats, insights, and widgets read the same Room data. Writes refresh widgets.

## Timed activities

Sleep, exercise, bodybuilding, sauna, massage, and any custom duration item can start with no end time. Elapsed time is `now - start`. The user stops the session or edits the times. A session may cross midnight because the bounds are epoch instants. The duration record is dated on the start day.

If an open session passes the item’s fallback maximum, the app sets an estimated end, marks the record estimated, and asks the user to confirm or correct it. Estimated times are labeled. Starting a session is rejected while one is already open for that item, and edited times that would overlap another session of the same item are rejected.

Sessions live in Room, so they survive process death and reboot.

## Statistics and insights

Presets: day, ISO week, calendar month, and a custom from/to range. Comparison period is the previous range of equal length.

Each item card shows a bar series, or a line for footsteps. A day with no records is a gap, not a zero bar. Tapping a bar shows that day’s value. A table under the chart lists the days. A ring shows goal progress when a goal exists.

A radar chart plots unitless goal-completion ratios for items that have a goal. A donut chart is used only for one item: days the goal was met versus days it was not, among days that have data. Mixed-unit pies are not drawn.

Findings use `INSIGHT_RULES.md`. Labels are Improving, Declining, Stable, Higher, Lower, or Not enough data. Copy states the comparison in plain language.

## Reminders

Per item: on/off, time, weekdays, label. Global: quiet hours (off until enabled), snooze length, daily cap (Gentle 1, Balanced 3, Active 5), skip when the goal is met (off until enabled).

Delivery uses `AlarmManager`. Exact alarms are used when the system allows them; otherwise the app schedules an inexact alarm and says so. A notification action logs one step or snoozes. After reboot, alarms are scheduled again. If notification permission is denied, the screen explains that logging still works. When privacy hiding is on, the notification text is “LifePlus reminder” with no item name or value.

## Widgets

Glance. Four responsive layouts: small (about 2×2), wide, medium (about 4×2), and large. The launcher can resize. The designer previews the same layouts in Compose, then the home-screen widget reads the saved instance.

Each instance stores its item ids, palette, style, and whether it follows the active profile or a fixed profile. Plus and minus write one step through the repository and refuse a second overlapping write. Steps can sync from the sensor instead of adding 1,000. A keyboard value opens the app. Widgets refresh after writes, profile changes, and the daily worker.

Optional widget privacy lock. While locked, the widget draws only a frosted placeholder and a lock icon. Real values are not in that layout. A tap opens the app lock. After unlock, widgets stay readable for the configured duration (default 2 minutes), then lock again. Reboot clears the unlock. Every widget action checks the unlock again.

## Security and privacy

Optional 6-digit PIN or a pattern of at least 4 points. The secret is not stored. An Android Keystore HMAC key signs it, and only the signature is kept in DataStore. Biometric unlock is offered when the device has a biometric and a PIN or pattern already exists.

Auto-lock timeout is configurable. When hiding is on, `FLAG_SECURE` is set so recent-app previews do not show records. The user can delete one profile or all data. A short privacy notice is on the Me screen. `android:allowBackup` is false so the system backup does not copy the health database.

## Backup

JSON format version 1 includes profiles, items, records, sessions, reminders, and notes. CSV is a flat export for a profile. The system file picker is used. Import checks the format version and shows an error on a bad file. The user chooses merge (skip matching date, time, item, and value) or replace. Encrypted files use PBKDF2-HMAC-SHA256 and AES-GCM with a passphrase. Unencrypted export shows a warning first.

## Onboarding

Short steps with back and a progress indicator. Skip is available on the personal-details step. Collects gender, birthday, height, weight, blood group, units, theme, and which catalog items to enable. Notification, activity, and usage-access explanations sit on their own step and request the permission only from that control. All of these can be changed later in Me.

## Automatic tracking

- **Steps:** `TYPE_STEP_COUNTER` when the sensor exists. Activity recognition permission is requested when the user turns sync on. The sensor portion is one record per day with source `sensor`. Manual records are extra. If the sensor is missing or permission is denied, the manual row stays as it is and the UI says sync is unavailable.
- **Screen-on:** `UsageStatsManager` after the user grants usage access. The usage portion replaces the previous usage record for that day. An empty result does not write zero.
- **Calls and messages:** manual only.

## Build, size, and tests

Release is minified and resource-shrunk. ABI splits are enabled for release tasks, including a universal APK. A local release build is signed with the debug key so the size can be measured; a store upload still needs a real upload key.

Measure per-ABI and universal release APKs before adding image packs or extra UI libraries.

JVM tests cover totals, missing-versus-zero, goal direction, streaks, insight labels, and encrypted backup round-trip.

## Platform limits to keep visible in the app

- Call-log and SMS permissions are not used.
- Screen-on time needs usage access and is an approximation of foreground time.
- Step counts start from the first successful sync and can miss steps across a reboot that happens between syncs.
- Exact reminder times and widget refresh depend on the OEM power policy.
- Glance widgets do not blur the live wallpaper.
- Sleep stages, a medical score, and online advice are outside the product.

## Acceptance

- Onboarding, item setup, logging, history edit, stats, and insights work offline.
- Stats and insights use stored records.
- Widgets log, resize, and hide values when the privacy lock is on.
- Profiles do not share records. Device steps go to one chosen profile.
- Backup round-trip does not duplicate merged rows.
- The UI uses the five palettes and the Today / widget structure from the photos.
- Release APK size is checked against 15 MB per ABI.
- API 24 is the minimum. Unsupported automatic tracking has a manual path and “No data” rather than a fake zero.
