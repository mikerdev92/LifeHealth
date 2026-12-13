# LifePlus — Project Requirements

## 1. Project Overview

- Project name: LifePlus.
- Android package name: `com.health.lifeplus`.
- LifePlus is a personal health, lifestyle, and daily habit tracking app.
- The app helps users record daily activities, understand trends, and improve habits.
- The app must be easy to use, visually attractive, and privacy-focused.
- All core features must work offline without an account or internet connection.
- LifePlus is a wellness app. It must not diagnose diseases or replace medical advice.

## 2. Technical Requirements

- Use native Android development only.
- Use Kotlin and Jetpack Compose for all app screens.
- Use Hilt for dependency injection and Navigation Compose for navigation.
- Use MVVM, repositories, Room, and Jetpack DataStore.
- Use Kotlin Coroutines and Flow for asynchronous operations and reactive data.
- A better architecture may be used if it improves maintainability without unnecessary complexity.
- Minimum Android SDK: 19 (Android 4.4). Multidex is on, and library minSdk checks are overridden in the manifest.
- Use a stable, compatible compile SDK and target SDK. Meet applicable distribution requirements.
- The release APK must be smaller than 15 MB. Measure a signed, optimized APK per supported distribution ABI where applicable. Report the universal APK size separately.
- Use R8, resource shrinking, and optimized image assets.
- Use Jetpack Glance for launcher widgets.
- Use WorkManager for deferrable background tasks. Use Android scheduling APIs for reminders.
- Do not use React Native, Flutter, Cordova, Xamarin, or other cross-platform frameworks.
- Do not require Material UI components. Custom Compose components are encouraged.

## 3. UI and UX Requirements

- Follow the supplied design references as the visual quality standard.
- Create a modern, warm, gentle, and premium appearance.
- Use soft colors. Avoid harsh or highly saturated colors such as pure red (`#FF0000`).
- Use translucent glass cards, soft background blur, subtle refraction, glowing icons, and luminous edges.
- Use elegant scenic backgrounds, gradients, soft shadows, and carefully designed icons.
- Use a consistent design system for colors, typography, spacing, shapes, and effects.
- Create custom buttons, inputs, cards, dialogs, charts, and progress indicators.
- Use smooth fading, scaling, gentle shaking, and animated transitions where appropriate.
- Provide five coordinated theme palettes with light, dark, and system modes.
- Allow theme selection based on preference, gender, season, weather, or time of day. Users must be able to override automatic selection.
- Keep text readable over glass backgrounds. Maintain accessible contrast and touch targets.
- Support font scaling, screen readers, and reduced-motion preferences.
- Support different Android screen sizes and display densities. Support foldable mobiles.
- Provide graceful visual fallbacks on older or low-performance devices.

### Recommended UI Technologies

| Feature | Technology |
|---|---|
| Glass and background blur | Haze |
| Custom UI primitives | Compose Unstyled |
| Liquid glass effects | AGSL RuntimeShader on supported Android versions |
| Glowing icons and buttons | Compose Canvas and gradients |
| Charts | Vico and custom Compose Canvas |
| Scenic backgrounds | Optimized WebP assets |
| Icons | SVG source assets converted to Android-compatible vectors or optimized images |
| Animations | Compose Animation |
| Progress indicators | Compose Canvas |
| Theme system | Compose design tokens |
| Launcher widgets | Jetpack Glance |

Use only necessary dependencies. Verify their compatibility with API 24 and the APK size requirement.

## 4. Main Screens

| Screen | Purpose |
|---|---|
| Today Dashboard | Show today's records, goals, progress, and quick actions. |
| Quick Add / Entry Sheet | Record or adjust an item quickly. |
| Timeline / Daily Activity | View, edit, and delete timestamped records. |
| Sleep & Exercise | Manage timed activities and active sessions. |
| Analytics Dashboard | Show statistics, trends, and recommendations. |
| Profile & Appearance | Manage profiles, items, themes, reminders, security, and backup. |
| Widget Designer | Configure and preview launcher widgets. |

First-time onboarding is a separate flow. Supporting settings and detail screens may be added when needed.

## 5. First-Time Setup

- Welcome the user with a friendly introduction.
- Collect information through short, step-by-step screens.
- Do not display a large or complicated form.
- Show setup progress and allow users to go back.
- Allow optional information to be skipped and completed later.
- Ask for gender, birthday (year, month, day), height, weight, and blood group.
- Support metric and imperial units for height and weight.
- Let the user select a theme and the items to track.
- Let the user configure initial daily goals and units.
- Request Android permissions only when needed. Explain why each permission is required.
- Allow users to change all setup choices later.

## 6. Default Tracking Items

| Category | Items |
|---|---|
| Drinks | Water, coffee, milk, fizzy drinks, juice |
| Smoking | Cigarettes |
| Meals | Rice, bread, snacks, milk, and other foods |
| Physical activity | Footsteps, bodybuilding, health exercise |
| Sleep | Sleep start time, end time, and duration |
| Body functions | Bowel movements and urination |
| Personal care | Sauna, foot massage, body massage, facial and beauty treatments |
| Environment | Current season and daily weather |
| Digital habits | Screen-on duration, phone call count, sent message count |
| Body measurements | Weight and its changes over time |

Milk may be categorized as a drink or meal. Do not count the same record twice.

- Let users enable, disable, and reorder tracking items.
- Support manual tracking for all applicable items.
- Support automatic step tracking when compatible sensors and permissions are available.
- Automatically collect daily screen-on duration when Android permissions and supported APIs allow it.
- Automatically collect call and sent-message counts only where platform permissions and distribution policies allow it.
- Never collect call audio, phone numbers, contacts, or message contents for tracking purposes.
- Provide manual entry when automatic tracking is unavailable.
- Mark unavailable or incomplete automatic data clearly. Do not treat it as zero.
- Allow manual selection of weather and season offline. Automatic weather may be optional.

## 7. Tracking Item Configuration

- Allow users to create custom items, such as aspirin, hamburgers, or computer work hours.
- Support count, quantity, duration, event, and selection item types.
- Each item must have a title, icon or picture, category, and applicable unit.
- Each item must support a configurable counting step and daily goal when applicable.
- Support decimal values and configurable minimum and maximum values when needed.
- Allow goal types such as minimum, maximum, target range, or no goal.
- Allow users to change icons, colors, units, goals, and item order.
- Preserve historical records when an item is disabled or archived.
- Preserve historical unit meanings when item settings change.

Example:

| Property | Value |
|---|---|
| Title | Water |
| Icon | Water droplet |
| Type | Quantity |
| Unit | Cup (200 mL) |
| Step value | 1 cup |
| Daily goal | 10 cups |
| Goal type | Minimum |

Example values are configurable tracking settings, not universal medical recommendations.

## 8. Daily Data Collection

- Show enabled items on the Today Dashboard.
- Display today's total and goal progress for each applicable item.
- Support quick entry using plus and minus buttons.
- Support direct numeric entry using the keyboard.
- Apply the configured step value for each quick-entry action.
- For example, water may increase by one cup and footsteps by 1,000 steps.
- Allow users to select a date and enter records for that date.
- Save the event date, time, value, unit, profile, and data source.
- Allow users to add, edit, and delete historical records.
- Provide undo for accidental changes where practical.
- Prevent invalid values and negative daily totals.
- Save records immediately. Keep the dashboard, statistics, and widgets synchronized.
- Show useful empty states when no data exists.

## 9. Timed Activities

- Support start and end times for sleep, exercise, bodybuilding, sauna, massage, and custom timed items.
- Allow users to start an activity without entering an end time.
- Show active sessions and elapsed time.
- Allow users to finish a session manually or correct its times later.
- Support sessions that cross midnight.
- Restore active sessions after app restart or device reboot.
- Allow a configurable fallback maximum duration for each item.
- Example fallback values: eight hours for sleep and 45 minutes for bodybuilding.
- Prompt the user to confirm or correct an automatically estimated end time.
- Mark estimated sessions clearly. Do not present estimated times as measured facts.
- Prevent accidental duplicate or overlapping sessions for the same item.

## 10. Statistics

- Show daily, weekly, monthly, and custom date-range statistics.
- Provide summary cards for each tracked item.
- Show totals, averages, minimums, maximums, and goal achievement where applicable.
- Show historical trends and changes between selected periods.
- Highlight the strongest and weakest goal performance using the correct goal type.
- Distinguish missing data from recorded zero values.
- Provide bar charts, line charts, radar/polygon charts, pie or donut charts, and other useful diagrams.
- Use each chart only for suitable data. Do not combine incompatible units in a pie chart.
- Provide chart labels, legends, selected values, and readable tables.
- Let users filter by item, category, and date range.
- Use Samsung Health and Huawei Health as usability references, not as designs to copy.

## 11. Analysis and Recommendations

- Analyze recorded habits using transparent, evidence-based rules.
- Compare recent records with previous periods and personal goals.
- Show improving, declining, stable, or insufficient-data trends.
- Explain the reason for each finding in simple language.
- Provide practical, gentle lifestyle recommendations.
- Use relevant profile information only where scientifically appropriate.
- Research formulas and rules using reliable medical and public health sources.
- AI tools may assist developers with research. Verify their output against authoritative sources.
- Document each formula, source, assumptions, and limitations.
- Use a lightweight local rule engine. Do not require an online AI service.
- Do not invent a medical health score or claim that a habit trend proves better or worse overall health.
- Do not recommend smoking or unsafe caffeine intake. Do not prescribe medication or change dosages.
- Handle missing data and uncertain results honestly.

## 12. Reminders and Notifications

- Let users enable or disable reminders for individual items.
- Support water, coffee, medication, sleep, exercise, and custom reminders.
- Allow specific times, repeating intervals, selected weekdays, and quiet hours.
- Allow users to edit, pause, snooze, or delete reminders.
- Use Android notifications and the default system notification sound unless the user changes it.
- Provide notification actions for quick logging or snoozing where appropriate.
- Restore scheduled reminders after reboot and relevant time changes.
- Handle denied notification permissions and Android scheduling restrictions gracefully.
- Hide sensitive notification details when privacy settings require it.

## 13. Launcher Widgets — Highest Priority

- Use Jetpack Glance for all launcher widgets.
- Allow users to create and configure multiple widget instances.
- Let users select, reorder, and remove items for each widget.
- Support small, medium, and large responsive widget layouts.
- Support moving and resizing widgets through the Android launcher.
- Provide a live preview in the Widget Designer.
- Allow configurable themes, background opacity, icons, and compact or detailed layouts.
- Show current values, daily goals, and progress indicators where space allows.
- Provide plus and minus buttons for countable items.
- Support quick entry and start or stop actions for timed activities.
- Open the relevant app screen when detailed input is needed.
- Update widgets after data changes, profile changes, and daily rollover.
- Keep widget actions responsive and prevent duplicate records.
- Support active-profile widgets and optional fixed-profile widgets.
- Match the app's visual style within Glance and launcher limitations.
- Use simulated glass styling when real background blur is unavailable.

## 14. Security and Privacy

- Allow users to lock the app with a six-digit PIN or pattern.
- Support fingerprint or compatible Android biometric authentication.
- Provide configurable automatic app locking.
- Require authentication before accessing protected records or settings.
- Store credentials securely. Never store PINs or patterns as plain text.
- Use Android Keystore for supported encryption keys and security operations.
- Protect sensitive local data and backups. Do not expose records in logs or crash reports.
- Keep personal records on the device by default.
- Do not send health data to external services without explicit consent.
- Provide a clear privacy policy and permission explanations.
- Allow users to delete their records, profiles, or all app data.
- Prevent sensitive content from appearing in recent-app previews when privacy protection is enabled.

### Widget Privacy

- Provide an optional widget privacy lock.
- In the locked state, show a blurred-looking or frosted placeholder with a lock icon.
- Never render real sensitive values underneath the locked placeholder.
- When tapped, open a secure authentication screen.
- After successful authentication, enable temporary widget access and editing.
- Use a default unlock duration of two minutes. Allow the user to configure it.
- Check authorization on every protected widget action.
- Relock on expiry, reboot, or relevant profile changes.
- Android launchers may cache widget content, and background updates may be delayed. If reliable automatic hiding cannot be guaranteed, keep sensitive data hidden on the launcher and use an authenticated app overlay for entry.

## 15. Multi-Profile Support

- Allow users to create, edit, switch, and delete multiple profiles.
- Each profile must have its own personal information, tracking items, goals, records, themes, reminders, and statistics.
- Keep data strictly separated by profile.
- Clearly display the active profile in the app.
- Update all relevant screens and widgets after a profile switch.
- Do not automatically assign device-wide activity to every profile.
- Let users assign automatic device tracking to the correct profile. Prevent duplicate attribution.
- Protect profile switching and deletion when security settings require it.
- Confirm destructive profile actions.

## 16. Data Storage, Import, and Export

- Use Room for structured records, profiles, items, goals, sessions, and reminders.
- Use DataStore for app preferences and appearance settings.
- Store timestamps consistently and preserve local date and time-zone information.
- Support database migrations without losing user data.
- Support full backup and restore using a versioned format such as JSON.
- Support CSV export for analysis in external applications.
- Include profile and item information in full backups.
- Support exporting selected profiles and date ranges.
- Use the Android system file picker for import and export.
- Validate imported files and show clear error messages.
- Prevent duplicate records during import. Confirm before replacing existing data.
- Offer encrypted backup files and warn users before creating unencrypted exports.

## 17. Performance and Reliability

- Start quickly and provide smooth scrolling and animations.
- Avoid unnecessary background services, polling, and battery usage.
- Keep dashboard and widget interactions responsive.
- Handle app restarts, process termination, device reboot, and date changes correctly.
- Do not lose saved records during updates or unexpected shutdowns.
- Handle unavailable sensors, permissions, and unsupported features gracefully.
- Test on API 24 and newer Android versions, including different launchers and screen sizes.
- Test offline operation, profile isolation, data migration, backup restoration, and widget security.
- Do not sacrifice essential functionality or security to meet the APK size limit.

## 18. Design and Development Deliverables

### Designer

- Provide designs for all seven main screens and the onboarding flow.
- Provide supporting settings, dialogs, and entry screens.
- Provide a reusable UI kit with icons, glass components, charts, controls, and theme tokens.
- Provide five theme palettes with light and dark variants.
- Provide widget designs for supported sizes, including locked and unlocked states.
- Provide animation guidance, accessibility states, and optimized assets.

### Developer

- Deliver a complete native Android Studio project with maintainable Kotlin source code.
- Deliver a working debug APK and an optimized release APK or Android App Bundle as appropriate.
- Include build instructions, architecture notes, dependency information, and test instructions.
- Implement real persistence and working features. Do not deliver a visual-only demo.
- Review the supplied debug APK only as a reference for existing problems and functionality. Do not copy its poor visual design.
- Verify all core features and document any platform-dependent limitations.

## 19. Platform Constraints

- AGSL RuntimeShader requires Android 13 (API 33) or newer. Use gradient or blur fallbacks on older devices.
- Glance widgets cannot reproduce every Compose animation or live glass effect. Launcher behavior also varies by device.
- Screen-time collection requires supported usage access or other appropriate Android APIs. Historical coverage can vary by OS version.
- Google Play restricts SMS and call-log permissions. A general wellness app must not assume eligibility. Use a compliant manual fallback unless an approved automatic method is available.
- Exact reminder timing and widget refresh timing are subject to Android power and scheduling restrictions.
- Validate the 15 MB release APK requirement early, especially after adding Compose libraries and visual assets.

Developer references:
- Android Glance: https://developer.android.com/develop/ui/compose/glance
- Android usage statistics: https://developer.android.com/reference/android/app/usage/UsageStatsManager
- Android RuntimeShader: https://developer.android.com/reference/android/graphics/RuntimeShader
- Google Play SMS and call-log policy: https://support.google.com/googleplay/android-developer/answer/10208820

## 20. Acceptance Criteria

- All required screens and core tracking flows work offline.
- Users can complete onboarding, manage items, record activities, and review historical data.
- Statistics and recommendations use real stored data.
- Widgets support quick entry, configuration, resizing, and privacy protection within platform limits.
- Profiles remain independent. Sensitive records remain protected.
- Backup and restore work without data loss or unintended duplication.
- The UI follows the approved design references and theme system.
- The release APK meets the defined size limit.
- The app works on Android API 24 and supported newer versions without critical crashes.
- Any unsupported automatic tracking or launcher behavior is clearly documented and has a safe fallback.
