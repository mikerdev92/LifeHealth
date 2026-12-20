# LifePlus insight rules

These rules power the Insights screen and the short lines on Today and Sleep. They are habit descriptions. They are not a diagnosis, a treatment, or a score for overall health.

Default goals shipped with the catalog are starting settings the user can change. They are not presented as personal medical advice.

## Sources

- Sleep duration for adults: American Academy of Sleep Medicine and Sleep Research Society consensus, and the US CDC “How Much Sleep Do I Need?”. Adults are commonly described as needing 7 or more hours. The default personal goal is 8 hours (480 minutes) and is editable.
- Fluid: NHS “Water, drinks and hydration” and EFSA dietary reference values for water. Needs vary with body size, food, and weather. The default water goal is 8 cups of 200 mL (1.6 L), as a tracking unit, not a prescribed intake.
- Steps: WHO physical-activity guidance is based on minutes of activity, not a universal step quota. The default of 8,000 steps is a personal goal only.
- Caffeine: The US FDA has said that 400 mg a day is not generally associated with dangerous effects for most healthy adults. Cup size and brew strength vary, so LifePlus does not convert cups to milligrams and does not tell the user to drink more coffee. A coffee goal is a maximum the user sets.
- Smoking: The US CDC states that there is no safe level of cigarette smoking. LifePlus only supports cutting down. It never suggests smoking, and it never describes a cigarette goal above zero as healthy. The user can set the maximum to zero.
- Call and message counts, screen time, and custom items have no medical target in this app.

## Definitions

- A **day with data** has at least one record for that item. A day with no record is missing. It is not zero.
- A stored value of 0 is a real zero and counts as data.
- **Daily total** for `SUM` items is the sum of that day’s record values. For `LATEST` items (weight, selections, yes/no, multi-value) it is the last record of that day.
- **Average** for a period is the mean of daily totals over days with data only.
- The **current period** is the selected day, the ISO week containing that day, the calendar month, or the custom from/to range.
- The **previous period** is the immediately preceding range of the same length.
- **Stable** means the current average is within 10% of the previous average. If the previous average is 0 and the current average is 0, the trend is Stable. If the previous average is 0 and the current average is not, the label is Higher or Lower, not a health judgment.
- **Not enough data**: the current period is longer than one day and has fewer than 3 days with data, or a one-day view has no record on one of the two days being compared.

## Trend label

Let `c` be the current average and `p` the previous average.

1. If there is not enough data, the label is **Not enough data**.
2. If the relative change is within 10%, the label is **Stable**.
3. Otherwise:
   - Goal type **minimum** (more is toward the goal): `c > p` is **Improving**, `c < p` is **Declining**.
   - Goal type **maximum** (less is toward the goal): `c < p` is **Improving**, `c > p` is **Declining**.
   - Goal type **none** or **range**: `c > p` is **Higher**, `c < p` is **Lower**. These words are not described as better or worse health.

The sentence under the label includes both averages and the period names. Example: “Water averaged 6.1 cups a day this week, compared with 5.4 cups a day the week before.”

## Goal progress

- **Minimum:** progress = daily total / goal. The goal is met when total ≥ goal.
- **Maximum:** the ring shows total / goal as “amount used”. The goal is met only at 100%: total = goal (1 of 4 is 25%, not met). Above the goal is “over limit” and the text says “Above your goal”.
- **Range:** the goal is met when goal ≤ total ≤ goal max.
- **None:** no ring and no met/missed judgment.

Goal progress on Today is the share of items with a goal that met it today, among items that have data today. Items with no data are left out of that share. This ring is not a health score.

## Streaks

A streak counts backward from the selected day. A missing day stops it.

- Minimum: the day counts when it has data and total ≥ goal.
- Maximum: the day counts when it has data and the total reached the goal without going over it.
- Range: the day counts when the total is inside the range.
- No goal: the day counts when it has any record.

## Sleep copy

The sleep screen shows duration, bedtime, wake time, and a weekly bar chart of recorded duration. It does not estimate deep, light, REM, or awake time.

“Below your goal” is the sum, over days that have a sleep record, of `max(0, goal − total)`. Days with no sleep record are omitted, not treated as a full night missed. The label is “below your sleep goal”, not a clinical sleep debt.

Suggestions stay practical: a steadier bedtime, winding down before the goal time, and keeping the same goal on weekends. They do not claim a health outcome.

## Coffee and cigarettes

- Coffee above the user’s maximum: “This period is above your coffee goal.” Optional line: “If you want to stay within your goal, the later cups are the ones to skip.” No milligram prescription.
- Cigarettes down versus the previous period: “Your logged cigarettes are down compared with the previous period.”
- Cigarettes above the user’s maximum: “This period is above the cigarette limit you set.” The supportive line is to pause before the next one. The app does not suggest smoking to any level.

## What the engine will not say

- It will not show a number out of 100 for “health”.
- It will not say a trend proves the person is healthier or sicker.
- It will not recommend a medicine, a dose change, or smoking.
- It will not fill missing days with zero to make a chart look complete.

## Today's status, actions and lately (Insights page)

The Insights page also shows today's counts, actions and alerts, worked out from the last 7 days ending today. Per-habit charts are on Stats, not repeated here. The code is `domain/HabitStatus.kt`; every sentence and threshold is an `insights_*` string in `values/strings.xml` and `values-zh/strings.xml` (`insights_thresholds_*` in `values/strings.xml` for numbers).

- **States today.** Minimum: Done (total ≥ goal), In progress (some logged), Not started (nothing logged). Range: Done inside the range, Over above it. Maximum: Within limit (total ≤ limit), Over limit (above it), Nothing logged (no record: missing is not zero, so it is not a task and does not count as Not started). No goal: Logged / Not logged.
- **Do next** (at most `maxActions`, in this order): habits over their limit (hold off for the rest of the day); limits at or above `nearLimitPercent` used; minimum goals behind pace; minimum goals not started; minimum goals in progress (lowest share first). Pace is the share of the day passed between `paceStartHour` and `paceEndHour`; a habit is behind when its share is more than `behindMarginPercent` below that. Sleep and duration habits have no pace. Auto-tracked habits (calls, messages, screen) are never "do" tasks, only limit warnings.
- **Too much today:** over a limit, above a range, or a minimum goal at `plentyPercent` or more ("that's plenty for today"; never a suggestion to do more of a limit).
- **Not done lately:** no record in the 7 days; or `gapDays` or more since the last record; or a minimum goal met on `missedOftenMaxMet` or fewer of at least `missedOftenMinDays` logged days.
