<p align="center">
  <img src="docs/any-widget-on-display-icon.png" alt="Any Widget on Display icon" width="112" />
</p>

# Any Widget on Display

[![Build Debug APK](https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml/badge.svg)](https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml)

**Any Widget on Display** is a native Android app that shows **any Android AppWidget fullscreen on a pure-black OLED/AMOLED display**. Pick widgets from any installed app, arrange them, crop them with a visual canvas tool, and open a distraction-free black display. Black pixels are unpowered on OLED screens, so unused screen area is effectively off while your widgets stay visible.

## Why it exists

Some widgets are worth glancing at often — for example, a prayer-times widget showing how much time is left until the next prayer. The usual way to check means waking the phone, unlocking it, and swiping to find the app or widget, over and over. Leaving the screen on with a normal app avoids that friction, but it wastes battery because most of the screen is still lit.

Any Widget on Display solves this by keeping only the widget content you care about visible on a pure-black (`#000000`) canvas. On OLED/AMOLED screens, black pixels are actually off, so the display uses far less power while the exact numbers or information you need stay on screen.

Keywords: Android AppWidget host, fullscreen widget display, OLED black screen, AMOLED widget board, pure black widget canvas, home screen alternative, prayer time widget display, always-on widget.

## Preview

<p align="center">
  <img src="docs/social-preview.png" alt="Any Widget on Display preview" width="640" />
</p>

**Repository:** https://github.com/eshowneed/any-widget-on-display  
**App name:** Any Widget on Display  
**Package / applicationId:** `com.oled.widgetmask` (kept unchanged so updates install over older builds)  
**Current version:** `1.35-canvas-crop-tool` (versionCode 49)  
**Latest verified build:** [run #227](https://github.com/eshowneed/any-widget-on-display/actions/runs/52296797911) — [APK artifact](https://github.com/eshowneed/any-widget-on-display/actions/runs/52296797911/artifacts/18049278797)

---

## Quick links

| Item | Link |
| --- | --- |
| Source code | https://github.com/eshowneed/any-widget-on-display |
| All build runs | https://github.com/eshowneed/any-widget-on-display/actions |
| Build workflow | https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml |
| Latest green run | https://github.com/eshowneed/any-widget-on-display/actions/runs/52296797911 |
| Direct APK artifact | https://github.com/eshowneed/any-widget-on-display/actions/runs/52296797911/artifacts/18049278797 |
| Icon | [`docs/any-widget-on-display-icon.png`](docs/any-widget-on-display-icon.png) |
| Social preview | [`docs/social-preview.png`](docs/social-preview.png) |

Artifacts expire after a period of time. If a direct artifact link no longer works, rerun **Build Debug APK** and download the fresh one.

---

## What it does

- **Any widget, one black display:** host AppWidgets from multiple apps at once, not just a single widget.
- **Real OLED black:** the fullscreen canvas is exactly `#000000`; immersive mode hides status and navigation bars.
- **Organized picker:** search by widget name, app name, or component; providers are grouped by owning app.
- **Live card previews:** each picked widget shows a MASK VIEW / ORIGINAL live preview, with Eye (show/hide), Reset, Delete, and **Open in mask** controls.
- **Visual canvas cropping:** the mask frame is the canvas; the Crop tool spawns a movable, corner-resizable crop rectangle centered over the widget so you can pick exactly which part stays visible.
- **Photo-editor panel:** Crop, Transform, Look, and Text tabs with undo, reset, help, reload, and remove.
- **Burn-in nudge:** all widgets shift together slowly, mostly horizontally, with a tiny vertical component. No continuous animation.
- **No accounts, no network:** no `INTERNET` permission, no analytics, no telemetry.
- **Updateable debug builds:** stable package name and pinned debug signing key, so each new APK installs over the previous one.

---

## Features

### Widget picker and host

- Uses `AppWidgetHost`, `AppWidgetManager`, and `AppWidgetHostView`.
- Searchable, app-grouped provider list with an icon grid and drill-down.
- Handles bind permission with `ACTION_APPWIDGET_BIND` and configuration with `ACTION_APPWIDGET_CONFIGURE`.
- Applies widget size hints including `OPTION_APPWIDGET_MIN_WIDTH/HEIGHT` and max sizes.
- Persists the widget list (ID, size, offsets, crop rectangle, per-widget styling, visibility), burn-in settings, hint visibility, and setup/mask scroll positions with Preferences DataStore.
- Legacy single-widget settings migrate automatically; new crop/style fields default to "full widget / original styling".

### Live card previews and setup

- Each widget card renders a live preview of the widget with a **MASK VIEW / ORIGINAL** toggle.
- Card controls: **Eye** (show/hide widget), **Reset** (restore defaults with confirmation), **Delete** (with confirmation), and **Open in mask** (enter the mask focused on that widget).
- The whole widget is fitted and centered in both preview modes, including large or tall widgets.

### Crop & styling

Two complementary ways to control what is visible:

- **Setup editor:** live preview with a draggable crop rectangle, four corner resize handles, X/Y/W/H sliders, aspect presets (`Full`, `1:1`, `16:9`, `4:3`), background mode (**Original**, **Transparent**, **Black**), optional **Force white text**, and an outline showing the selected crop region.
- **Mask editor → Crop tab:** the mask frame acts as the canvas showing the full widget content. Tapping the Crop tab opens a cyan crop frame in the middle of the canvas; drag it anywhere over the widget and pull any of its four corners to resize. Apply, Cancel, or use the aspect presets. The outer frame position/size is unchanged — only the selected region of widget content changes.
- Styling overrides are best-effort view-tree changes; some widgets repaint their own background or use custom rendering. **Black** background is the most reliable for OLED.

### Fullscreen mask (primary)

- Solid `#000000` canvas.
- Immersive mode hides system bars; short-edge cutout mode where supported.
- Scrollable widget canvas in view mode; widget touches in view mode do **not** launch the widget's app.
- Long-press to enter edit mode and open the movable photo-editor panel:
  - **Crop:** interactive crop frame on the canvas, aspect presets, Apply/Cancel.
  - **Transform:** zoom, Frame/Content scale mode, rotate, flip H/V, center alignment.
  - **Look:** opacity, corner radius, background and text/icon tint swatches.
  - **Text:** optional overlay caption with size, color, and drag-to-position.
  - Bottom actions: **Undo**, **Reset**, **Help**, **Refresh**, **Remove**.
- Drag a widget to move it; drag any of its four rotation-aware corner brackets to resize; tap the red **X** to remove.
- Tap empty space or **Done** to lock/deselect; double-tap empty space to exit.
- Mask scroll position is restored after re-entry (restore once, persist only after restore completes).

### Overlay mode (secondary)

- Foreground service draws the same black canvas + widgets over other apps.
- Requires the user-granted “Display over other apps” permission.
- Cannot hide Android system bars, so fullscreen mask is preferred for OLED pixel-off.
- Close with a double-tap or the **Hide overlay** notification action.

### Burn-in protection and low power

- Global slow pixel-shift: default every 90 seconds, 6 dp.
- Small bounded pattern; no continuous animation.
- Optional 1-minute automatic widget sync while the mask is open (off by default).
- Widget-host listening starts/stops with the UI/service lifecycle.
- No network calls, background polling, or analytics.

---

## Get the APK

1. Open [Actions → Build Debug APK](https://github.com/eshowneed/any-widget-on-display/actions/workflows/build-apk.yml).
2. Open [run #227](https://github.com/eshowneed/any-widget-on-display/actions/runs/52296797911) (or a newer successful run) and download the **`oled-widget-mask-debug-apk`** artifact.
3. Unzip it to get `any-widget-on-display-1.35-canvas-crop-tool-v49-debug.apk`.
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

CI workflow: [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml). It writes a fixed PKCS#12 debug keystore, passes it via `CI_DEBUG_KEYSTORE`, and verifies the APK signing certificate with `apksigner`, which is what keeps the APK updateable.

---

## Usage

1. Launch **Any Widget on Display**.
2. Tap **Add widget / Pick widget** and choose a provider.
3. Approve bind permission if the system asks; complete the widget's configuration if it has one.
4. Adjust size and position; open the widget editor or **Crop & styling** to choose the visible region and OLED styling.
5. Tap **Open in mask** or the big **Show on display** button to enter the fullscreen black mask.
6. In the mask, scroll in view mode; long-press to enter edit mode, open the **Crop** tab to position the crop frame on the canvas, and select/move/resize/remove widgets.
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
    ui/PixelSkipOverlay.kt
    widget/
      WidgetHostManager.kt
      WidgetHostSurface.kt
      MaskPrefs.kt
      WidgetRenderMath.kt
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
- Confirm the app name `Any Widget on Display` and the current launcher icon.
- Card previews: toggle MASK VIEW / ORIGINAL; check Eye, Reset, Delete, and Open in mask.
- Crop tool: in the mask editor, open the Crop tab, drag and corner-resize the cyan crop frame, then Apply; confirm only the selected region is shown and the outer frame is unchanged.
- Photo-editor panel: Transform (rotate/flip/zoom), Look (opacity/radius/tints), Text caption, Undo, Reset.
- Mask: drag a widget, resize with any of the 4 corner brackets, red **X** removes the selected widget.
- Mask: scroll down, exit, re-enter; scroll position is restored.
- View mode: widget list scrolls and tapping a widget does not open its app.
- Edit mode: Done / tap empty space locks, double-tap exits.
- Overlay mode: starts with notification; **Hide overlay** stops it.
- Burn-in shift moves widgets slightly after the configured interval.

---

## License

MIT License — see [`LICENSE`](LICENSE). You may use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the source, provided the copyright notice and permission notice are included. The software is provided "as is", without warranty.
