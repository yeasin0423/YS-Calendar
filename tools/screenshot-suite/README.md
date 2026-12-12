# Screenshot suite (archived, not part of the build)

The 33-surface Paparazzi render suite used to live in `app/src/test/` and run on
the JVM. It is **not compiled any more** — these files are kept only so the work
is not lost.

## Why it left the build

`app.cash.paparazzi` is a Gradle plugin, and the GitHub release workflow resolves
plugins from `google()`, `mavenCentral()` and `gradlePluginPortal()`. The plugin
marker for 1.3.5 stopped resolving there, so `assembleRelease` failed at
configuration time — before a single line was compiled:

```
Plugin [id: 'app.cash.paparazzi', version: '1.3.5', apply: false] was not found
```

A release build that depends on a third-party Gradle plugin for *tests* is a
release build that can be broken by someone else's repository. The app needs no
plugins beyond AGP and the Kotlin/Compose compilers, and now uses no others.

## Restoring it

1. `build.gradle.kts` → `id("app.cash.paparazzi") version "<a version that resolves>" apply false`
2. `app/build.gradle.kts` → add `id("app.cash.paparazzi")` to `plugins` and
   `testImplementation("junit:junit:4.13.2")` to `dependencies`.
3. `mkdir -p app/src/test/java/com/ys/calendar && cp ScreenshotTest.kt app/src/test/java/com/ys/calendar/`
4. `mkdir -p app/src/test && cp -r snapshots app/src/test/`
5. `./gradlew recordPaparazziDebug` (rewrites the images) or
   `./gradlew verifyPaparazziDebug` (compares against them).

The images in `snapshots/images/` are from the 1.4 tree. Re-record them before
trusting a `verify` — 1.5 changed the launch splash, so `launchSplash.png` is
expected to differ.
