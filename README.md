# LifePlus

Native Android app for personal health and habit tracking. Application id: `com.health.lifeplus`.

Behavior is defined in `Details/LIFEPLUS_PROJECT_REQUIREMENTS.md`. The build order and visual rules are in `Details/LIFEPLUS_IMPLEMENTATION_PLAN.md`.

This first build is the Hello World screen: Kotlin, Jetpack Compose, Hilt, Navigation Compose, and a Sunset palette. Minimum SDK is 24. Compile SDK is 37 and target SDK is 36.

## Open and run

1. Install Android SDK platform 36 and build-tools 36. Point `local.properties` at the SDK:

   ```
   sdk.dir=C:\\Android
   ```

2. Open this folder in Android Studio and run the `app` configuration, or build from the project root:

```
gradlew.bat :app:assembleDebug
```

The wrapper uses Gradle 9.3.1, which is already installed on this machine. The debug APK is written to `app/build/outputs/apk/debug/`.

`gradlew.bat :app:testDebugUnitTest` runs the JVM tests.
