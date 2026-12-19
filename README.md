<p align="center">
  <img src="docs/any-widget-on-display-icon.png" alt="Any Widget on Display icon" width="112" />
</p>

# Any Widget on Display

[![Build Debug APK](https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml/badge.svg)](https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml)

**Any Widget on Display** is a native Android app that shows **any Android AppWidget fullscreen on a pure-black OLED/AMOLED display**. Pick widgets from any installed app, arrange them, crop them, and open a distraction-free black display. Black pixels are unpowered on OLED screens, so unused screen area is effectively off while your widgets stay visible.

## Why it exists

Some widgets are worth glancing at often — for example, a prayer-times widget showing how much time is left until the next prayer. The usual way to check means waking the phone, unlocking it, and swiping to find the app or widget, over and over. Leaving the screen on with a normal app avoids that friction, but it wastes battery because most of the screen is still lit.

Any Widget on Display solves this by keeping only the widget content you care about visible on a pure-black (`#000000`) canvas. On OLED/AMOLED screens, black pixels are actually off, so the display uses far less power while the exact numbers or information you need stay on screen.

Keywords: Android AppWidget host, fullscreen widget display, OLED black screen, AMOLED widget board, pure black widget canvas, home screen alternative, prayer time widget display, always-on widget.

## Screenshots

<p align="center">
  <img src="docs/screenshots/Screenshot_20261219_075220_Black Display.jpg" alt="Any Widget on Display setup screen screenshot" width="280" />
  <img src="docs/screenshots/Screenshot_20261219_075226_Black Display.jpg" alt="Any Widget on Display fullscreen mask screenshot" width="280" />
</p>

**Repository:** https://github.com/eshowneed/any-widget-on-display  
**App name:** Any Widget on Display  
**Package / applicationId:** `com.oled.widgetmask` (kept unchanged so updates install over older builds)  
**Current version:** `1.6-any-widget-on-display` (versionCode 9)  
**Latest verified build:** [run #90](https://github.com/eshowneed/any-widget-on-display/actions/runs/50462084250) — [APK artifact](https://github.com/eshowneed/any-widget-on-display/actions/runs/50462084250/artifacts/17298828693)

---

## Quick links

| Item | Link |
| --- | --- |
| Source code | https://github.com/eshowneed/any-widget-on-display |
| All build runs | https://github.com/eshowneed/any-widget-on-display/actions |
| Build workflow | https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml |
| Latest green run | https://github.com/eshowneed/any-widget-on-display/actions/runs/50462084250 |
| Direct APK artifact | https://github.com/eshowneed/any-widget-on-display/actions/runs/50462084250/artifacts/17298828693 |
| Icon | [`docs/any-widget-on-display-icon.png`](docs/any-widget-on-display-icon.png) |
| Social preview | [`docs/social-preview.png`](docs/social-preview.png) |

Artifacts expire after a period of time. If a direct artifact link no longer works, rerun **Build Debug APK** and download the fresh one.

---

## What it does

- **Any widget, one black display:** host AppWidgets from multiple apps at once, not just a single widget.
- **Real OLED black:** the fullscreen canvas is exactly `#000000`; immersive mode hides status and navigation bars.
- **Organized picker:** search by widget name, app name, or component; providers are grouped by owning app.
- **Crop and style:** show only the exact region you want; choose Original / Transparent / Black background and optional force-white text.
- **Burn-in nudge:** all widgets shift together slowly, mostly horizontally, with a tiny vertical component. No continuous animation.
- **No accounts, no network:** no `INTERNET` permission, no analytics, no telemetry.
- **Updateable debug builds:** stable package name and stable debug signing key, so each new APK installs over the previous one.

---

## Features

### Widget picker and host

- Uses `AppWidgetHost`, `AppWidgetManager`, and `AppWidgetHostView`.
- Searchable, app-grouped provider list.
- Handles bind permission with `ACTION_APPWIDGET_BIND` and configuration with `ACTION_APPWIDGET_CONFIGURE`.
- Applies widget size hints including `OPTION_APPWIDGET_MIN_WIDTH/HEIGHT` and max sizes.
- Persists the widget list (ID, size, offsets, crop rectangle, per-widget styling), burn-in settings, hint visibility, and setup/mask scroll positions with Preferences DataStore.
- Legacy single-widget settings migrate automatically; new crop/style fields default to "full widget / original styling".

### Crop & styling

Selected widgets have a **Crop & styling** editor:

- Live preview of the widget.
- Draggable crop rectangle plus bottom-right resize handle.
- X/Y/W/H sliders as a precise alternative to dragging.
- Background mode: **Original**, **Transparent**, or **Black** (most reliable for OLED).
- Optional **Force white text**.
- Best-effort view-tree overrides; some widgets repaint their own background or use custom rendering.

### Fullscreen mask (primary)

- Solid `#000000` canvas.
- Immersive mode hides system bars; short-edge cutout mode where supported.
- Scrollable widget canvas in view mode.
- Widget touches in view mode do **not** launch the widget's app.
- Long-press to enter edit mode: tap to select, drag to move, drag the blue handle to resize, tap the red **X** to remove.
- Tap empty space or **Done** to lock/deselect; double-tap empty space to exit.
- Mask scroll position is restored after re-entry (restore once, persist only after restore completes).

### Overlay mode (secondary)

- Foreground service draws the same black canvas + widgets over other apps.
- Requires the user-granted “Display over other apps” permission.
- Cannot hide Android system bars, so fullscreen mask is preferred for OLED pixel-off.
- Close with a double-tap or the **Hide overlay** notification action.

### Burn-in protection and low power

- Global slow pixel-shift: default every 90 seconds, 6 dp.
- Configurable interval 30–300 seconds and shift 2–20 dp.
- Small bounded 4-step pattern; no continuous animation.
- Widget-host listening starts/stops with the UI/service lifecycle.
- No network calls, background polling, or analytics.

---

## Get the APK

1. Open [Actions → Build Debug APK](https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml).
2. Open [run #90](https://github.com/eshowneed/any-widget-on-display/actions/runs/50462084250) (or a newer successful run) and download the **`oled-widget-mask-debug-apk`** artifact.
3. Unzip it to get `app-debug.apk`.
4. Copy it to your Android device and install it. Allow installation from unknown sources for the file manager/browser you use.
5. Install **over** the previous version; do not uninstall first. The package name and debug signing key are stable.

To rebuild manually, use **Run workflow** on the build workflow, choose `main`, wait for green, then download the artifact.

The APK is **debug-signed**: suitable for testing, not Play Store distribution.

---

## Build from source

| Item | Version |
| --- | --- |
| JDK | 17 |
| Android SDK platform | 34 |
| Android build-tools | 34.0.0 |
| Gradle | 8.7 |
| Android Gradle Plugin | 8.5.2 |
| Kotlin | 1.9.24 |
| Compose Compiler Extension | 1.5.14 |
| Compose BOM | 2024.06.00 |
| minSdk / targetSdk / compileSdk | 26 / 34 / 34 |

Android Studio: open the repo, let Gradle sync, then **Build > Build Bundle(s) / APK(s) > Build APK(s)**. Output: `app/build/outputs/apk/debug/app-debug.apk`.

Command line (no wrapper checked in):

~~~bash
gradle assembleDebug --no-daemon
~~~

CI workflow: [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml). It restores the stable debug keystore from the `DEBUG_KEYSTORE_BASE64` secret before building, which is what keeps the APK updateable.

---

## Usage

1. Launch **Any Widget on Display**.
2. Tap **Add widget / Pick widget** and choose a provider.
3. Approve bind permission if the system asks; complete the widget's configuration if it has one.
4. Adjust size and position; open **Crop & styling** to choose the visible region and OLED styling.
5. Tap the big **Show on display** button to enter the fullscreen black mask.
6. In the mask, scroll in view mode; long-press to enter edit mode and select/move/resize/remove widgets.
7. Optional: grant “Display over other apps” and use overlay mode.

---

## Project structure

~~~text
app/
  src/main/AndroidManifest.xml
  src/main/java/com/oled/widgetmask/
    MainActivity.kt
    SetupScreen.kt
    MaskActivity.kt
    OledWidgetMaskApp.kt
    ui/theme/Theme.kt
    widget/
      WidgetHostManager.kt
      MaskPrefs.kt
    overlay/
      MaskOverlayService.kt
  src/main/res/
    values/strings.xml
    drawable/ic_launcher_foreground.xml
    mipmap-anydpi-v26/ic_launcher*.xml
  build.gradle.kts

docs/
  any-widget-on-display-icon.png
  social-preview.png

.github/workflows/build-apk.yml
PROGRESS.md
PROJECT_MAP.md
README.md
~~~

---

## Android system limitations

| Limitation | Impact |
| --- | --- |
| Normal apps cannot host widgets on the secure lock screen | This is not a lock-screen replacement. |
| Overlays cannot hide system bars | Use fullscreen mask mode for maximum pixel-off. |
| Third-party widgets may draw bright backgrounds | Use Black background styling; Transparent/white text are best-effort. |
| Some widgets depend on launcher-specific host features | A few widgets may render differently outside a launcher. |
| Widget binding/configuration may require user approval | Approve the system prompt or re-pick the widget. |
| LCD panels keep the backlight on | True per-pixel black only works on OLED/AMOLED. |

---

## Manual test checklist

- Install the latest debug APK **over** the existing install without uninstalling.
- Confirm the app name `Any Widget on Display` and the new launcher icon.
- Confirm the setup hero card and big **Show on display** button.
- Picker: search filters by widget/app/component and groups providers by app.
- Crop & styling: drag/resize crop region, apply Black background + white text, verify in mask.
- Mask: red **X** removes the selected widget in edit mode.
- Mask: scroll down, exit, re-enter; scroll position is restored.
- View mode: widget list scrolls and tapping a widget does not open its app.
- Edit mode: drag to move, blue handle resizes, empty/Done locks, double-tap exits.
- Overlay mode: starts with notification; **Hide overlay** stops it.
- Burn-in shift moves widgets slightly after the configured interval.

---

## License

MIT License — see [`LICENSE`](LICENSE). You may use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the source, provided the copyright notice and permission notice are included. The software is provided "as is", without warranty.
