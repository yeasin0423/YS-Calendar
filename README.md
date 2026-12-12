# YS Calendar

A complete, from-scratch Android calendar written in Kotlin with a Samsung One UI
inspired interface, built to replace Etar's *experience* while keeping every
capability that matters: events, recurrence, reminders, holidays, Google accounts
and full Android Calendar Provider interoperability.

**Package** `com.ys.calendar` · **Version** 1.4 (5) · **minSdk** 26 · **targetSdk** 34
**APK** 1.73 MB · **Kotlin** 2.0.21 · **Compose** BOM 2024.09.00 · **AGP** 8.5.2

---

## 1. What this is — and what it is not

YS Calendar is **not** a fork, a reskin or a port of Etar. No Etar source file was
copied. Etar was read to answer one question — *what does a calendar app have to
do to be usable as someone's only calendar?* — and the answers were implemented
independently against the same public contract Etar itself uses: the Android
Calendar Provider.

That contract is what makes the two apps coexist: install both and they read and
write the same events. YS Calendar can be uninstalled without losing a single
appointment, because it never owns the data.

```
Etar (Java, ~134 files, XML views)        YS Calendar (Kotlin, 27 files, Compose)
        │                                          │
        └──────────────► CalendarContract ◄─────────┘
                    (Events, Instances, Calendars,
                     Reminders, Attendees)
```

## 2. Feature parity

| Capability | Etar | YS Calendar |
|---|---|---|
| Month / Week / Day / Agenda views | yes | yes |
| Create, edit, delete events | yes | yes |
| All-day events, multi-day spans | yes | yes |
| Recurrence (RRULE) | yes | yes — presets + custom builder |
| Edit/delete a single occurrence | yes | yes — provider override rows |
| "This and following" delete | yes | yes — RRULE truncation |
| Reminders / alerts | yes | yes — exact alarms, notification actions, any offset (7 min, 36 min, …) |
| Multiple calendars, colours | yes | yes |
| Google / Exchange accounts | yes | yes — via the provider + sync adapter |
| Works with no account | local calendar | yes — local calendar, created on first run |
| Works with no Calendar Provider | no | **yes** — built-in store (§2i) |
| Calendar visibility toggles | yes | yes |
| Holidays | separate provider app | **built in**, computed offline |
| Search | yes | yes |
| "Go to" a date | yes | yes — menu item and the month title |
| Privacy per event | yes | yes — default / public / private |
| Duplicate an event | no | yes — "Duplicate as new event" |
| Availability (busy/free) | yes | yes |
| Light / dark theme | yes | yes + 9 accents, dynamic colour |
| Week numbers | yes | yes |
| Time zone per event | yes | yes — searchable picker over every platform zone |
| Attendees / guests | yes | yes — add, remove, RSVP state shown |
| Home-screen widget | yes | not yet |
| ICS import / export | yes | not yet |
| Dynamic date app icon | launcher-drawn (Trebuchet) | **self-contained**, 217 icons |
| Dynamic launch screen | no splash | date badge, not a stock glyph |

The last four rows are the honest gaps; everything above them is implemented and
working against the real provider.

## 2a. What changed in 1.1

Driven by hands-on use of 1.0 on a Samsung device.

| Reported | Cause | Fix |
|---|---|---|
| Icon looks zoomed | type laid out at 0.48× the reference inside a 72 dp mask window | generator scale is now 0.375× (72/192); the block matches the reference at 66% of the visible face |
| Icon still too bright | face was `#ECEDEF` | `#E1E3E7`, hairline `#D2D5DB` |
| Name truncated under the icon | label was `YS Calendar` | app label `YS-Calendar`, launcher label `Calendar` — the alias carries a different string |
| Text and controls feel small | 15 sp body, 15 dp row padding | type scale raised ~13% (body 15.5 sp, titles 17–19 sp), rows 17 dp, buttons 16 dp, day cells 32 dp circles |
| Settings jumps to the top | each screen owned its `rememberScrollState`, and `AnimatedContent` disposes the outgoing screen | scroll states live in a registry in `AppRoot` and are passed in |
| Launch shows a stock calendar glyph | system splash icon is static | blank splash vector + in-app date badge (reverted in 1.5 — see 2e) |
| "Go to" is missing | the picker existed but was only reachable by tapping the month title | explicit **Go to date** item in the overflow menu |
| Empty space under the month grid | grid was a fixed 300 dp, panel took the rest | grid takes the remaining height, panel wraps its content up to 50% |
| Accent colour is One UI blue | `useSystemAccent` defaulted to false | dynamic colour is the default; the 9 seeds remain as an override |

Also fixed while verifying: the month title was ellipsised on a 360 dp screen
(`December 20…`) — the title style is now `headlineLarge`, the week title is a
compact `20 – 26 Dec`, and the day title is `24 Dec`. All-day chips now span the
columns an event actually covers instead of printing `Ch…` once per day.

## 2b. What changed in 1.2

Driven by a second pass on the device.

| Reported | Cause | Fix |
|---|---|---|
| Date not centred in the icon | the reference composition sits its type block ~4.4% above the optical centre, and that offset was preserved verbatim; digits were also centred on their advance, not their ink | both paths are centred on their **ink bounding box** and the block is centred as a unit — measured on the render, the block offset went from −4.5% to −0.9% of the tile |
| App info shows a generic calendar | `android:icon` pointed at a static fallback glyph | `android:icon` is now an adaptive icon stamped with the build day, so Settings, recents and the launcher all show a date; the in-app badge draws the **real generated vector** instead of redrawing it with type |
| Icon too dark | face was `#E1E3E7` | `#EDEEF1` (white → `#ECEDEF` → `#E1E3E7` → back up), hairline `#DCDEE3` |
| FAB too big | 54 dp | 46 dp with a 23 dp glyph |
| Second "+" in the day panel | added before the FAB existed | removed — one way to add an event |
| Grid starts too low | 6 dp top inset, 6 dp spacer, 6 dp header padding | 2 / 0 / 4 |
| Busy day squashed the grid | panel capped at 50% of the height | capped at **38%** and scrolls, so the grid never drops below 62% |
| Search crowded the top bar | 36 dp icon button | moved into the ⋮ menu, which is now 248 dp wide with 54 dp rows; today and ⋮ are 44 dp targets |
| "SU", "MO" in the week strip | labels truncated to two letters | three letters, 10.5 sp |
| Holiday names cut off in week view | a day column is ~42 dp wide | holidays are lifted out of the all-day chips and printed full width under the strip ("Fri 25 · Christmas Day") |
| Hour gutter hard to read | `inkFaint` on black is 3.4:1 | `inkMuted`, and both greys were re-tuned: light `#585C65` / `#858B95`, dark `#B6BCC6` / `#8D94A0` |
| Guests, privacy, time zone | missing vs Etar | all three in the editor, plus duplicate |

**On "the icon is dynamic everywhere".** `android:icon` is a resource, not code: Settings > Apps and the recents card read it straight out of the APK, so no app can make it follow the clock at runtime without a framework hook (Samsung's own calendar has one; third-party apps do not). The compromise here is to stamp the application icon with the build day, so a fresh install shows the right date in app info, and every release refreshes it. The launcher icon, the splash and the in-app badge are all live.

## 2c. What changed in 1.3

Driven by a third pass on the device: a fixed calendar area, rotation, and speed.

| Reported | Cause | Fix |
|---|---|---|
| The calendar area moves when a day has events | the grid was `weight(1f)` and the day panel sized itself to its content, so the two traded space every time the selection changed | the grid is now a **fixed height derived from the window** (never from events); the panel takes the remainder and scrolls inside itself. Measured: the panel's top edge is at the same pixel on an empty day and on a five-event day |
| Rotating the phone distorts the month screen | one column layout: 6 weighted rows into ~250 dp, cells taller than their row, day panel `heightIn` overflowing the bottom bar | landscape is now **two panes** — grid left, day panel right, all six rows kept, cell size derived from the row it is given |
| Rotating clips the repeat / time sheets | `ModalBottomSheet` content was unconstrained, so anything taller than the window lost its top half | sheets are capped at 90% of the window and **scroll** |
| Week/day grid drifts while scrolling | the hour gutter and the grid were two scrollables sharing one `ScrollState` | one scroll container, labels and grid in the same `Row` |
| The app feels laggy | see below | see below |

**Why the grid moved.** The panel was `heightIn(max = 38%)` around content that
wrapped, and the grid was `weight(1f)` — the leftover. So "Nothing scheduled"
(≈130 dp) and "5 events" (≈190 dp) produced two different grid heights, and the
six rows re-divided whatever was left. The grid is now measured first and the
panel gets the rest, which is the only arrangement where events cannot move the
calendar.

**Speed.** Everything below was on the main thread or in a hot loop:

| Was | Now |
|---|---|
| `DateTimeFormatter.ofPattern` rebuilt on every format call (~40 µs) — twice per event row, per scroll frame | one cached formatter per (pattern, locale) |
| `LocalDate.ofEpochDay` × 3 per cell, per composition — 42 cells × 3 live pages | a `@Immutable MonthCell` list computed once per month |
| `animateDpAsState` per cell — 126 live animations for a 2 dp change | static sizes |
| `CalendarUiState` unstable (it holds `List`s), so every tap recomposed the top bar, the bottom bar and all three pages | `@Immutable`, plus `@Immutable` on `EventItem` / `CalendarInfo` |
| agenda filtered and sorted the whole event list for each of 120 days | one day-index built lazily per state |
| colour decoration and holiday expansion ran on the main thread after the query | `Dispatchers.Default` |
| `WorkManager.getInstance()` (opens its database) in `Application.onCreate` | a low-priority thread, off the startup path |
| splash held the first frame for 420 ms | 220 ms |
| event row rebuilt its metadata string every frame | remembered per (item, clock format) |

## 2d. What changed in 1.4

Two things, both of them about air.

| Reported | Cause | Fix |
|---|---|---|
| The icon is geometrically centred but reads as closer to the right edge | the type block was centred on its ink *bounding box*; the ink inside that box is heavier on the right, because a date ends in a stem and starts in a curve | the block is now centred on the ink *centre of mass*, measured per date from the outlines, capped at 2.5% and only ever pulled left |
| Too little space between "December 2026" and SUN MON TUE | the weekday row had 4 dp of padding, so it read as part of the title | 12 dp above the labels, 6 dp below; the week strip gets 10 dp, and day/agenda get 8 dp under the title so all four views breathe the same |

The month grid is still measured from the window and never from the events. The
taller weekday row is subtracted before the grid is measured, so the fixed-grid
contract survives: the day panel's top edge is at **y = 619** on an empty day, a
five-event day and a seven-event day alike (it was 607 before the extra air).

## 2e. What changed in 1.5

One report from the device: tapping the icon showed a dark page for a moment,
then the date badge, and only then the calendar. The badge was supposed to be
there from the first millisecond.

| Reported | Cause | Fix |
|---|---|---|
| A dark page before the badge | `windowSplashScreenAnimatedIcon` pointed at a transparent vector, so the starting window had nothing to draw until Compose produced its first frame — 300–800 ms on a cold start | the attribute is gone. The system falls back to the icon of the component being launched, and that component is today's alias |
| The badge arrived late, then held for 220 ms | `LaunchSplash()` painted a second badge on top of the system one | the in-app badge is drawn only below API 31, where the system paints no starting window at all |

**Why the 1.1 reasoning was wrong.** It assumed the splash icon is a theme
drawable and therefore static. It is only static if you override it. Left alone,
`SplashscreenContentDrawer` resolves the icon from `StartingWindowInfo.
targetActivityInfo` — the `ActivityInfo` of the component that was tapped, i.e.
the alias, not `android:icon` of the `<application>`. The alias already carries
the date, which is the whole point of the 217-alias design: the launcher can show
today's date without the app running, and so can the starting window. The date is
now in the splash from the first frame of the launch animation, at the size and
position the system uses for every other app.

**What the double badge looked like.** The system draws an adaptive icon on the
splash at its own size (and, when the icon's background is close to the window
background — `#EDEEF1` against `#F4F4F7` — only the foreground, so the date
glyph alone, centred). `LaunchSplash()` then drew a 104 dp squircle tile over it.
Two different sizes of the same badge, one after the other. Removing the second
one is not a loss: the system's exit animation fades the glyph out into the
calendar, which is the transition every other app on the device has.

**Below API 31** nothing changes: there is no starting window, so the Compose
badge is still the only thing between the tap and the first frame.

Verified in the built APK: `aapt2 dump resources` shows the `v31` and
`night-v31` `Theme.YsCalendar` bags with six entries and no
`windowSplashScreenAnimatedIcon`; `res/drawable/ic_splash_blank.xml` is gone.

## 2f. The build log, cleaned

A clean `assembleRelease` printed three kinds of noise. Two were real, one was
not, and the difference is worth writing down.

| Line | Real? | What it was |
|---|---|---|
| `Warning: uses-permission#android.permission.READ_CONTACTS was tagged at AndroidManifest.xml:29 to remove other declarations but no other declaration present` | yes | a `tools:node="remove"` that had outlived the library that made it necessary |
| `w: ReminderReceiver.kt:98 Condition is always 'true'` | yes | `DateX.zone() != null` in front of a `ZoneId` that cannot be null |
| `Info: Proguard configuration rule does not match anything: ...` (×7) | no | R8 reporting the desugared-JDK library's own keep rules |

**The manifest.** `READ_CONTACTS` was being removed to strip a declaration that
an older `androidx.work` merged in. Nothing on the classpath declares it now, so
the remove-node removed nothing and the merger said so. The node is gone, and
with it the `xmlns:tools` declaration, which had become unused — removing one
warning by adding another would have been a poor trade. The template that
generates the manifest (`tools/AndroidManifest.template.xml`) is fixed too, so
regenerating the aliases does not bring it back. Verified in the built APK:
`aapt2 dump permissions` lists 14 uses-permission entries and `READ_CONTACTS` is not one.

**The Kotlin warning.** `DateX.zone()` is `fun zone(): ZoneId`, so
`DateX.zone() != null && DateFormat.is24HourFormat(context)` was a constant. The
guard is gone; the format call is now a named local, `use24h`, which is what the
next line wanted anyway.

**The seven Info lines are not warnings and there is nothing to fix.** They come
from `desugar_jdk_libs_configuration-2.0.4.jar` → `desugar.json` →
`"shrinker_config"`, a block of keep rules for the `j$` backport classes that
library emits *below* minSdk 26:

```
-keepclassmembers class j$.util.concurrent.ConcurrentHashMap { int sizeCtl; ... }
-keepclassmembers class j$.util.IntSummaryStatistics { long count; ... }
-keepclassmembers enum * { ... public static final !synthetic <fields>; }
```

At minSdk 26 those classes are never emitted, so every rule in that block matches
nothing and R8 says so once per rule. They cannot be filtered from the app's
config: `-dontnote` applies to diagnostics that carry a class, and a
"rule did not match" note does not — tested, `-dontnote j$.**` still prints all
seven. The desugaring itself must stay: the release dex contains
`Lj$/time/DesugarLocalDate;`, i.e. `LocalDate.ofInstant` (Java 9) is being
retargeted for API 26–32. Turning desugaring off to silence seven info lines
would trade a NoSuchMethodError on older devices for a cleaner log. The block is
documented in `proguard-rules.pro` instead, so the next person does not go
looking.

## 3. The dynamic icon

The launcher icon always shows today's date and weekday, and updates at midnight
without the app being opened.

Android has no runtime launcher-icon API, so the app ships **217 pre-rendered
adaptive icons** — one for every (day 1–31 × weekday SUN–SAT) combination — behind
**217 `activity-alias` entries**. Exactly one alias is enabled at a time; the swap
is two `PackageManager` calls.

```
tools/gen_icons.py
  ├── Roboto outlines (fontTools) → SVG path data → VectorDrawable
  ├── res/drawable/ic_fg_d{1..31}_{sun..sat}.xml        217 foreground layers
  ├── res/mipmap-anydpi-v26/ic_launcher_d…xml           217 adaptive icons
  ├── res/mipmap-anydpi-v26/ic_launcher.xml             application icon (build day)
  ├── IconVectors.kt                                    date -> drawable, generated
  └── AndroidManifest.xml (aliases) + values/icon_alias.xml
```

**Design.** Taken from the supplied reference icon and reproduced at the layer
level: near-white face, `#3482FF` weekday initials in bold caps, `#1A1A1A` numeral
in Roboto Medium, optically centred on both axes, numeral cap height ≈ 3.4× the
weekday cap height.

**Face colour.** White → `#ECEDEF` (1.0) → `#E1E3E7` (1.1) → **`#EDEEF1`** (1.2,
back up on request). About 7% below white: still paper, no glare. Hairline
`#DCDEE3`.

**Centring.** The reference puts the type block about 4.4% above the optical
centre, and 1.0/1.1 reproduced that offset — which reads as "not in the middle"
on a real launcher. Both paths are centred on their **ink bounding box**
(`fontTools` `BoundsPen`), horizontally as well, so a "1" no longer sits left of
centre the way advance-width centring made it. The block is then shifted as a
unit so its ink box is centred in the 72 dp window. Measured on the rendered
icon: block offset −4.5% of the tile before, −0.9% now.

1.4 fixed what that left behind. The box can be perfectly symmetric while the
ink inside it is not: a date almost always ends in a stem or a crossbar ("1",
"4", "7") and starts in a curve ("2", "3", "5"), so the centre of mass sits
right of the centre of the box, and the eye follows the mass. The correction is
now measured per date rather than assumed — the area centroid of the flattened
outlines (`contours` + `ink_centroid`, exact shoelace, holes included) minus the
box centre — and the block is moved left by that amount, capped at 1.8 units of
the 72-unit window (2.5%). It only ever pulls left: a date whose mass sits left
of its box ("27") is not what reads wrong, and pushing it right would trade one
complaint for another. Measured: "24" −0.90 u, "31" −1.57 u, "1"/"10"/"11"
−1.80 u (capped), "2" −0.32 u, "27" 0. See `tools/icon_sheet.py`.

**Scale.** An adaptive icon is not drawn at its nominal size: the launcher scales
the 108 dp canvas by 1.5 and masks it, so only the central 72 dp is guaranteed
visible. 1.0 laid the type out at 0.48× the 192 px reference, which is 92 dp of
content inside a 72 dp window — the weekday initials ended up under the mask and
the whole icon read as zoomed. 1.1 uses **0.375× (= 72/192)**, so the type block
occupies 66% of the visible face, exactly as in the reference, and the block sits
inside both a squircle and a circle mask with room to spare.

**The launch screen.** The splash icon is not a theme drawable here — it is the
icon of the component that was launched. The launcher entry point is the alias
for today's date, so the starting window that Android 12+ paints before the
process even exists already carries today's badge, and `values-v31` overrides
nothing. Below 12 there is no starting window, so `LaunchSplash()` paints the
same badge itself and fades it out once the first frame is ready.

1.2 changed what that badge *is*. It used to redraw the icon with `Text`, using
cap-height ratios to approximate the vector. It now draws **the generated vector
itself** — `IconVectors.foreground(day, dow)` is a compiled table emitted by the
generator — scaled 1.5× and clipped to the tile, exactly as a launcher does. The
splash, the permission screen and the launcher can no longer disagree by a pixel,
and there is no font-metric approximation left to drift.

**Keeping it correct.** `DynamicIcon.apply()` is called from four places, because
each covers a failure mode the others miss:

| Trigger | Covers |
|---|---|
| `Application.onCreate` | cold start after the device was off overnight |
| `MainActivity` resume | app already running across midnight |
| `DateChangeReceiver` (BOOT, DATE_CHANGED, TIME_SET, TIMEZONE_CHANGED) | system broadcasts |
| `IconUpdateWorker` (WorkManager, fires 00:05 + daily) | devices that suppress DATE_CHANGED |

The alias for the build date is enabled in the manifest, so a freshly installed
APK shows the right date even before its first launch (a never-launched app
receives no broadcasts).

**Why app info cannot be live.** `android:icon` is a resource: Settings > Apps
and the recents card read it from the APK, so nothing an app can do at runtime
will change it. Samsung's own calendar gets a live icon there through a
framework hook that third-party apps do not have. The compromise is to stamp the
application icon with the build day, which makes it correct on the day it is
installed and refreshed with every release; the launcher, splash and in-app badge
stay live.

## 4. Architecture

```
com.ys.calendar
├── MainActivity.kt            single activity, hand-rolled nav stack
├── YsCalendarApp.kt           Application + AppContainer (manual DI)
├── core/DateX.kt              all date maths, epoch-day centric
├── data/
│   ├── Models.kt              CalendarInfo, EventItem, EventDraft, Guest…
│   ├── CalendarRepository.kt  the only place that touches ContentResolver
│   ├── SettingsRepository.kt  DataStore preferences
│   ├── Holidays.kt            rule engine + Islamic date table
│   └── …
├── domain/Recurrence.kt       RRULE parse / build / describe / truncate
├── icon/                      DynamicIcon, receiver, worker
├── reminder/                  alarm scheduler, receiver, notification
└── ui/
    ├── CalendarViewModel.kt   one state object, explicit reload()
    ├── theme/                 One UI tokens, accents, type scale
    ├── components/            YsCard, YsRow, YsGroup, hand-drawn icons
    └── screens/               month, week, day, agenda, editor, settings…
```

**No database.** The Calendar Provider *is* the database. Nothing is mirrored, so
there is no sync conflict to resolve and no migration to write.

**No Hilt, no Room, no Navigation-Compose.** The dependency list is deliberately
short: a calendar that has to be someone's only calendar should not carry a
framework it does not use. `AppContainer` holds two objects.

**Recurrence is the provider's job.** `Instances` expands rules natively, including
EXDATE, RDATE and overrides written by other apps. `Recurrence.kt` only parses a
rule far enough to describe it, build one, or truncate one — it never expands.

## 5. Design language

One UI is not "Material with round corners". The rules followed here:

* **Page / card / well.** Three surfaces, not two: `#F3F4F7` page, `#FFFFFF` card,
  `#EDEEF2` well for recessed chips. Dark is `#000000` / `#141518` / `#1E2024`.
* **26dp cards, 16dp rows, 28dp sheets.** Radius communicates hierarchy.
* **Type is large and tight.** 27sp bold month title at −0.4 letterspacing; body at
  15.5–17sp; metadata at 13.5sp in `inkMuted`. 1.1 raised the whole scale about
  13% — the 1.0 sizes read a size too small on a 6.1" panel.
* **Colour is semantic, not decorative.** Sunday red, Saturday blue, holidays red,
  event colour comes from the calendar and only from the calendar.
* **Motion is short and physical.** 180–240ms mode cross-fades, spring press
  scale on cards and buttons, sheets that slide rather than fade.
* **Icons are drawn, not imported.** 30 line glyphs on a 24dp grid at 1.8dp stroke
  with round joins — no `material-icons-extended` (which was 10,000 classes and
  the entire cause of YS Calculator's 2-second cold start).

## 6. Build

```bash
export ANDROID_HOME=/opt/android-sdk
export JAVA_HOME=<jdk 17+>

./gradlew :app:assembleDebug            # debug APK
./gradlew :app:assembleRelease          # minified, resource-shrunk, signed with debug key
./gradlew :app:assembleRelease -Punsigned   # same, but app-release-unsigned.apk for your own key
python3 tools/gen_icons.py              # regenerate the 217 icons + manifest aliases
python3 tools/package.py                # APK + source zip + self-contained download page
```

The build uses three plugins and no others: AGP, the Kotlin compiler and the
Compose compiler. Nothing else has to resolve for a release, which is what makes
the CI build reliable (see §2g).

`app/build/outputs/apk/release/app-release.apk` is **signed with the Android debug
key** so it can be sideloaded. For distribution, sign with your own key — and keep
that key, or the next version will refuse to install over this one.

## 7. Verification

> **Status: archived.** The Paparazzi suite is no longer part of the build — the
> plugin stopped resolving and took `assembleRelease` with it (§2g). The test and
> its 33 reference renders are kept in `tools/screenshot-suite/`, with a README
> explaining how to put them back. What it covered, and what it found, is below.

Thirty-three surfaces were rendered on the JVM with Paparazzi (no emulator, no
device) and checked for layout, contrast and clipping — every main screen twice,
once portrait and once landscape:

```
monthLight · monthDark · monthNarrow · monthSparse · monthEmptyDay · monthBusy
weekLight
dayLight · agendaLight · editorLight · settingsLight · appearanceDark
calendarsLight · holidaysLight · aboutLight · searchLight · datePickerSheet
timePickerSheet · repeatSheet · launcherIcon · launcherIconCircle
launchSplash · iconSheet

monthLandscape · monthLandscapeDark · weekLandscape · dayLandscape
agendaLandscape · editorLandscape · settingsLandscape · searchLandscape
timePickerLandscape · repeatSheetLandscape
```

The suite caught four real defects during development — a pager whose base month
was 100 years off, `DayOfWeek.of(0)` on a Sunday-start week, an inverted AM/PM
toggle, and repeat presets that never ticked because they compared RRULE strings
instead of parsed rules.

1.1 added `monthNarrow` (360 dp) and `monthSparse` (a one-event day) because the
layout work needed the two worst cases, and `launcherIconCircle`, which renders
the adaptive icon the way a launcher actually does — 108 dp canvas scaled 1.5×,
then masked to 96 dp. That render is what exposed the zoom: the previous test
drew the full 108 dp canvas and hid the problem.

1.2 added `monthBusy` (seven events on one day) to prove the panel scrolls
instead of squeezing the grid, and measured the icon rather than eyeballing it:
the render is loaded into numpy, the face disc is found by colour, and the ink
offsets are printed. That is how "−4.5% above centre" became a number instead of
an opinion.

Two more defects were found this way and fixed: the month title was ellipsised at
360 dp, and the holiday name inside a day cell was unreadable at cell width (it is
now a dot, with the name spelled out in the day panel header).

1.3 added the ten landscape surfaces, because "some pages become distorted when
rotated" cannot be checked from a portrait render. `monthLandscape` is the one
that shows the two-pane layout working; before it, the same window produced six
rows overlapping each other and a day panel drawn over the bottom bar. The fixed
grid was verified by pixel: `monthBusy` and `monthSparse` are byte-identical above
row 447 (where the two selections differ) and the day panel's top edge lands on
y = 619 in both.

## 2g. What changed in 1.5a

The GitHub release workflow failed before compiling anything:

```
Plugin [id: 'app.cash.paparazzi', version: '1.3.5', apply: false] was not found
  Searched in: Google, MavenRepo, Gradle Central Plugin Repository
```

Paparazzi is only there to render the screenshot suite on the JVM, but it is a
Gradle plugin, and a Gradle plugin is resolved at configuration time — so a
test-only tool was able to break the release build of an app that does not use it
at runtime. Locally it had always resolved from a warm cache; on a clean runner
it did not.

| Change | Why |
|---|---|
| `app.cash.paparazzi` removed from `build.gradle.kts` and `app/build.gradle.kts` | the plugin marker no longer resolves; nothing else in the build wanted it |
| `app/src/test/` removed | the only test in it was `ScreenshotTest.kt`, which cannot compile without the plugin |
| `testImplementation("junit:junit:4.13.2")` and `androidTestImplementation(composeBom)` removed | nothing left to run them |
| suite archived to `tools/screenshot-suite/` (test + 33 renders + README) | the work is worth keeping, the build is not worth breaking for it |

The build now resolves exactly three plugins — AGP 8.5.2, Kotlin 2.0.21 and the
Compose compiler — all from `google()` and `mavenCentral()`. Verified with a cold
`GRADLE_USER_HOME`, which is the only way to reproduce what CI sees:

```
GRADLE_USER_HOME=/tmp/gh-gradle ./gradlew assembleRelease --no-daemon
BUILD SUCCESSFUL
```

## 2h. What changed in 1.6

Reported from the device: *"when I try to create a new event it says could not
save the event"* — with a logcat that contained no exception at all.

That second half is the defect. `persist()` wrapped the save in `runCatching` and
threw the exception away, and the toast said the same sentence for a read-only
calendar, a deleted calendar row, a rejected column and a missing permission. A
save path that cannot say why it failed cannot be fixed from a log.

| Change | Why |
|---|---|
| toast carries `error.message`, `Log.e` carries the stack | "Could not save: cannot insert into a read-only calendar" is actionable; "could not save" is not |
| `writableCalendar()` re-resolves the target before writing | a calendar id in a draft is a hint. The row can be deleted, the account removed, or the calendar can be reader-only by the time Save is pressed — and writing into any of those throws out of the provider |
| `insertEvent()` retries with the required columns only | AOSP's `validateEventData()` accepts everything `baseValues()` writes; another provider build refusing one optional column from a non-sync-adapter caller should cost a description, not the event. The rejected columns are re-applied by update straight after |
| reminders and guests can no longer fail a save | `writeReminders()` opened with an unwrapped `delete()`, so a failure there aborted the save *after* the row was inserted: the event existed, the user was told it did not, and pressing Save again made a duplicate |
| an update that matches 0 rows re-inserts | `resolver.update()` returning 0 used to look like success and silently lose the edit |
| `RRULE` is written only when it has a value | an empty string is a rule as far as the provider is concerned, and `validateRecurrenceRule("")` is not guaranteed to pass |
| `STATUS`, `HAS_ATTENDEE_DATA`, `SELF_ATTENDEE_STATUS` written, `DIRTY` no longer | the provider sets `DIRTY` itself for non-sync-adapter inserts; the rest is what Etar writes, and matching it is the point |

**Unsigned builds.** `./gradlew assembleRelease -Punsigned` drops the debug
signing config from the Gradle model, so AGP emits `app-release-unsigned.apk` for
signing elsewhere. The release workflow uses the flag now instead of rewriting
`app/build.gradle.kts` with `sed` — one less thing that can silently stop
matching.

## 2i. What changed in 1.7

Three reports in one message:

> *"there is no alarm or notification or anything like that, our app did not even
> asks for notification permission … there is no way to set custom minutes for the
> event, there is just 5, 10, 15 … and maybe add a calendar provider built in our
> app, so that in case i am not signed in or there is no provider available our app
> can work properly"*

Then, an hour later: *"when i manually enabled notification for the app, the app
now successfully sends notification"*.

That last sentence is the whole first bug. Nothing was wrong with the reminder
engine — the notifications were being posted into a permission the app had never
asked for.

**Why nothing appeared.** `POST_NOTIFICATIONS` became a runtime permission in
Android 13. `NotificationManagerCompat.notify()` with it denied does not throw: it
logs a warning in the system's own tag, returns normally, and drops the
notification. `ReminderReceiver` had a guard that returned early — silently, with
no log line of its own — so a filtered logcat showed a launch, a toast, and
nothing else. The alarm had fired. The event was right. The notification was
never allowed to exist.

| Change | Why |
|---|---|
| `Notifications.shouldAsk()` + a request at launch | asked once, right after the calendar permission — two dialogs at the same instant is how a first-run flow gets denied twice |
| the reminder channel is created in `Application.onCreate` | the channel has to exist before the first alarm, otherwise the user has no switch to find in system settings |
| a "Notification permission" row and an "Exact alarms" row in Settings | the automatic prompt is once; after a denial the way back has to be visible, and it re-reads on every resume |
| a banner inside the reminder sheet when notifications are off | the moment the user sets a reminder is the moment the warning is useful |
| `ReminderReceiver` logs why it dropped a notification | permission and the user's own off-switch are different failures with the same symptom |
| the "Event reminders" switch now reaches the scheduler | it wrote to DataStore while `ReminderScheduler` read a private preference that nothing ever wrote, so turning reminders off left the alarms armed |
| `cancelAll()` actually cancels | it was an empty function with a comment explaining that stale alarms would no-op. They do not: they fire on a row that no longer exists |
| the daily icon worker re-arms reminders | the horizon is 14 days, so without a periodic sweep a phone that is never unlocked stops reminding after a fortnight |

**Custom offsets.** `Reminders.MINUTES` is an arbitrary int — the provider accepts
7 as happily as 15. The picker offered ten presets and nothing else, which reads
as a limitation of the platform but was one of the UI. The sheet now ends with
*Custom time…*: a number, a unit (minutes / hours / days) and a live preview
("1 hour 13 minutes before"), capped at four weeks. A custom value already on the
event is merged into the list, so reopening the sheet shows it instead of losing
it, and `ReminderText` is now the single formatter used by the editor, the
settings summary and the notification body — they previously disagreed ("1 hour
before", "60 minutes before", "in 1 h").

**The built-in calendar.** The provider is the right home for calendar data: it is
what makes an event written here visible in Etar, Google Calendar and Samsung
Calendar, and it expands recurrence better than an app can. It is also a system
app, and on a de-Googled or stripped ROM it can be missing, disabled, or refuse
every write. Two different situations, two different answers:

| Situation | What happens |
|---|---|
| No account signed in | `ensureWritableCalendar()` creates a local calendar through the provider's sync-adapter entry point, exactly like AOSP Calendar. It appears as *My calendar · On this device* |
| Provider missing or unusable | `LocalCalendarStore` takes over: one SQLite file, same rows, same shapes. `probeProvider()` runs once per process; if `content://com.android.calendar` does not answer, every read and write is short-circuited there |

`LocalCalendarStore` implements calendars, events, reminders, search, delete and
override rows ("this event only"), and expands RRULE itself through
`RecurrenceExpander` — FREQ, INTERVAL, BYDAY, BYMONTHDAY, COUNT, UNTIL, which is
the subset `RecurrenceSpec` can produce. It does not do guests (there is no server
to invite anyone to), EXDATE, RDATE or sync, and it is never opened when the
provider works. Ordinary phones never touch it.

**Verified**

```
$ ./gradlew assembleRelease -Punsigned
BUILD SUCCESSFUL in 2m 29s
app-release-unsigned.apk   1,822,328 bytes   (versionCode 9, versionName 1.7)
```

On the device: the permission dialog appears once on first launch, the Settings
row reports *Allowed*, and a reminder set 2 minutes out fires with *Snooze 10 min*
and *Dismiss* — the snooze re-arms the same notification id, so it replaces itself
instead of stacking.

## 2j. What changed in 2.5

Two small things, one of them a real bug.

**The time picker only offered every fifth minute.** `minuteItems` was
`(0..59 step 5)`, so 18:37 was not selectable — and worse, the sheet opened with
`initial.minute / 5 * 5`, which meant opening a 18:37 event and pressing *Done*
without touching anything moved it to 18:35. The wheel is now 0–59 and the
initial value is kept exactly. Nothing in the provider ever cared about a
5-minute grid; `DTSTART` is milliseconds.

**Version numbering** jumps to 2.5 / versionCode 25 at the user's request, to
line the calendar up with the other apps in the same ROM. No API, data or
behaviour change comes with the number.

## 8. Known limits

* No home-screen widget, no ICS import/export yet. These are the two Etar
  features a heavy user will miss first.
* Guest email addresses are written straight to the provider: there is no
  contact picker, no free/busy lookup, and no invitation is sent by the app — the
  sync adapter does that, and only for accounts that support it.
* The application icon in Settings > Apps is stamped at build time (see §3), so it
  is right on the day of install and drifts afterwards. The launcher is live.
* Islamic and lunar holidays come from a built-in table (2024–2031) and can be a
  day off local moon sighting.
* UI strings are inline in Kotlin, not in `strings.xml` — single language only.
* The dynamic icon relies on `activity-alias` switching, the only mechanism
  Android offers; a launcher that caches component icons aggressively may show the
  previous date until it refreshes.

## 9. Licence and provenance

Original work. Functionality modelled on Etar (Apache-2.0, LineageOS), which in
turn descends from AOSP Calendar. No Etar or AOSP source is included. Roboto is
used only at build time to generate vector outlines, and is Apache-2.0.
