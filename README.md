# OLED Widget Mask

[![Build Debug APK](https://github.com/eshowneed/oled-widget-mask-debug/actions/workflows/build-apk.yml/badge.svg)](https://github.com/eshowneed/oled-widget-mask-debug/actions/workflows/build-apk.yml)

A lightweight native Android app (Kotlin + Jetpack Compose) that displays **as many user-selected Android AppWidgets as you want** on a pure pitch-black (<code>#000000</code>) canvas. On OLED/AMOLED panels, black pixels are not powered, so unused screen area is effectively turned off while the widgets remain visible.

**Repository:** https://github.com/eshowneed/oled-widget-mask-debug  
**Latest APK build:** run #70, commit <code>f6c3e99</code> — [view run](https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018)  
**APK artifact:** [oled-widget-mask-debug-apk](https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018/artifacts/17260990347)  
**APK version:** <code>1.3.1-scroll-fix</code> (versionCode 6)

---

## Quick links

| Item | Link |
| --- | --- |
| Source code | https://github.com/eshowneed/oled-widget-mask-debug |
| All Actions runs | https://github.com/eshowneed/oled-widget-mask-debug/actions |
| APK build #70 | https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018 |
| Direct APK artifact | https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018/artifacts/17260990347 |
| Workflow file | https://github.com/eshowneed/oled-widget-mask-debug/blob/main/.github/workflows/build-apk.yml |

Artifacts may expire after a period of time. If the direct artifact link no longer works, rerun the workflow and download the fresh artifact.

---

## What the app does

The app is a minimal AppWidget host with two display modes:

1. **Fullscreen mask (recommended):** a dedicated activity renders a solid black canvas, hides status/navigation bars, and shows all configured widgets on a scrollable canvas. This is the mode that gives the best OLED pixel-off effect.
2. **Overlay mode (optional):** a foreground service draws the same black canvas + configured widgets over other apps using <code>SYSTEM_ALERT_WINDOW</code>. This requires the user-granted “Display over other apps” permission and cannot hide Android system bars.

By default the app leaves a third-party widget's own colors alone. Each widget can optionally be styled for OLED: **black background** (most reliable), **transparent background**, and **force white text**. These are best-effort view-tree overrides; some widgets repaint their own background or use custom rendering, so black is the recommended option when a widget has a bright background.

---

## Features

### Widget picker and host

- Uses <code>AppWidgetHost</code>, <code>AppWidgetManager</code>, and <code>AppWidgetHostView</code>.
- The in-app picker lists installed providers with **search** (widget name, app name, or component) and **groups them by the owning app**, instead of one flat unsorted list.
- Enumerates installed providers directly and handles bind permission with <code>ACTION_APPWIDGET_BIND</code> and configuration with <code>ACTION_APPWIDGET_CONFIGURE</code>.
- Applies widget size hints including <code>OPTION_APPWIDGET_MIN_WIDTH/HEIGHT</code> and max sizes.
- Persists the full widget list (ID, size, offsets, crop rectangle, and per-widget styling), burn-in settings, hint visibility, and setup/mask scroll positions with Preferences DataStore. Legacy single-widget settings are migrated automatically, and new fields default to "full widget / original styling".

### True OLED pixel-off rendering

- Main canvas is pure black: <code>Color(0xFF000000)</code>.
- Fullscreen immersive mode hides status and navigation bars.
- System bars are black if they appear transiently.
- Display cutout mode is set to short edges where supported.
- The host widget view is transparent; only the widget's own content draws pixels.

### Burn-in protection

- Subtle periodic pixel-shift moves all widgets together, mostly horizontally with only a small vertical component.
- Default: every 90 seconds, 6 dp.
- Configurable interval: 30–300 seconds.
- Configurable shift: 2–20 dp.
- Movement uses a small bounded 4-step pattern to avoid large jumps.
- Implemented in both fullscreen and overlay modes.

### Low power design

- No network access and no analytics.
- No continuous animation or background polling.
- Widget-host listening is started and stopped with UI/service lifecycle.
- The only recurring work is the slow pixel-shift timer.
- Minimal Compose UI; static black rendering in the mask view.

### Controls and exits

Setup screen controls:

- Add, pick, select, and remove widgets (unlimited); the picker is searchable and grouped by app.
- Per-widget width and height sliders.
- Per-widget horizontal and vertical offset sliders; reset position.
- **Crop & styling** editor for the selected widget: drag a rectangle over a live preview (or use X/Y/W/H sliders) to choose the exact visible spot, then choose Original / Transparent / Black background and an optional force-white-text override.
- Burn-in enable toggle, interval, and shift amount (global).
- Exit-hint toggle.
- Open fullscreen mask.
- Start overlay mode.
- The setup list scrolls and restores its last scroll position when you return.

Exit mechanisms:

- Fullscreen mask: in view mode the widget canvas scrolls and widget touches do not launch the widget's app; use **Back** or double-tap empty space to leave. Long-press empty space or a widget to enter edit mode (scrolling is paused): tap a widget to select it, drag it to reposition, drag the bottom-right blue handle to resize, and tap the red **X** in the top-right corner to remove that widget. Tap empty space to lock/deselect; double-tap empty space also exits the mask. Scroll position is remembered after exit and re-entry.
- Overlay: double-tap on the overlay, or use the **Hide overlay** notification action.

---

## Get the APK

### Download the built debug APK

1. Open the [APK build #70](https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018).
2. Scroll to **Artifacts** and download **oled-widget-mask-debug-apk**, or use the [direct artifact link](https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018/artifacts/17260990347).
3. Unzip the artifact.
4. The APK is <code>app-debug.apk</code>. Rename it locally, e.g. <code>app-debug-run70-f6c3e99-1.3.1-scroll-fix.apk</code>.
5. Copy it to your Android device and install it. You will need to allow installation from unknown sources for the file manager, browser, or transfer app you use.

### Rebuild the APK

- Go to https://github.com/eshowneed/oled-widget-mask-debug/actions
- Select **Build Debug APK**
- Click **Run workflow**, choose branch <code>main</code>, then run it
- Wait for the green success status
- Download the **oled-widget-mask-debug-apk** artifact

The APK is **debug-signed**. It is suitable for testing, not for Play Store distribution.

---

## Build from source

### Requirements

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
| minSdk | 26 |
| targetSdk | 34 |
| compileSdk | 34 |

### Android Studio

1. Clone the repository.
2. Open it in Android Studio (Hedgehog or newer recommended).
3. Let Gradle sync and install missing SDK components.
4. Run **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. Locate the APK at <code>app/build/outputs/apk/debug/app-debug.apk</code>.

### Command line

From the repository root:

~~~bash
gradle assembleDebug --no-daemon
~~~

Output:

~~~text
app/build/outputs/apk/debug/app-debug.apk
~~~

### GitHub Actions

The workflow at <code>.github/workflows/build-apk.yml</code> builds on every push to <code>main</code> and also supports manual <code>workflow_dispatch</code>. It installs SDK 34/build-tools 34.0.0, sets up JDK 17 and Gradle 8.7, builds with <code>--no-daemon</code>, raises Gradle heap memory for the hosted runner, and uploads the debug APK as an artifact.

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
    values/themes.xml
    values/strings.xml
    drawable/ic_launcher_foreground.xml
    mipmap-anydpi-v26/ic_launcher.xml
    mipmap-anydpi-v26/ic_launcher_round.xml
  build.gradle.kts
  proguard-rules.pro

.github/workflows/build-apk.yml
build.gradle.kts
settings.gradle.kts
gradle.properties
gradle/wrapper/gradle-wrapper.properties
README.md
~~~

---

## Technical implementation notes

### AppWidgetHost lifecycle

- <code>WidgetHostManager</code> wraps <code>AppWidgetHost</code>.
- <code>startListening()</code> is called when the setup screen, mask activity, or overlay service becomes active.
- <code>stopListening()</code> is called when the UI/service stops, preventing leaks and avoiding unnecessary widget update traffic.
- <code>allocateAppWidgetId()</code> and <code>deleteAppWidgetId()</code> manage host-owned IDs.
- <code>bindAppWidgetIdIfAllowed()</code> is checked before falling back to the system bind flow.

### Rendering

- The setup preview and mask both embed <code>AppWidgetHostView</code> through Compose <code>AndroidView</code>.
- The host view is recreated when the selected widget ID changes.
- The host view background is forced transparent.
- The mask canvas remains pure black behind the widget.

### Persistence

Settings are stored in Preferences DataStore (<code>mask_prefs</code>):

- <code>app_widget_id</code>
- width/height in dp
- X/Y offsets in dp
- burn-in enabled, interval, and shift amount
- exit-hint visibility

### Overlay service

<code>MaskOverlayService</code> is a foreground service using <code>TYPE_APPLICATION_OVERLAY</code> on Android 8+ and <code>TYPE_PHONE</code> on older supported versions. It posts a low-importance notification with a **Hide overlay** action. The manifest declares <code>foregroundServiceType="specialUse"</code> with an explanation property for Android 14+.

### Privacy

No <code>INTERNET</code> permission is requested. The app makes no network calls and sends no telemetry.

---

## Permissions

| Permission | Purpose | User flow |
| --- | --- | --- |
| <code>SYSTEM_ALERT_WINDOW</code> | Optional overlay mode | App opens <code>Settings.ACTION_MANAGE_OVERLAY_PERMISSION</code>; user must enable “Display over other apps” |
| <code>FOREGROUND_SERVICE</code> | Required to run overlay service | No runtime prompt; required by Android |
| <code>FOREGROUND_SERVICE_SPECIAL_USE</code> | Android 14+ foreground service type | Declared in manifest with <code>PROPERTY_SPECIAL_USE_FGS_SUBTYPE</code> |
| <code>POST_NOTIFICATIONS</code> | Foreground-service notification | Declared; on Android 13+ notification visibility is controlled by the system/user |

The fullscreen mask activity mode does **not** require overlay permission.

---

## Usage

1. Launch **OLED Widget Mask**.
2. Tap **Pick widget**.
3. Select a widget. If the system asks for bind permission, approve it.
4. If the widget has a configuration activity, complete it.
5. Adjust width, height, and position. Use the preview to check the result.
6. Enable or adjust burn-in protection if desired.
7. Tap **Open mask (fullscreen activity)** for the best OLED result.
8. In the mask, scroll to view widgets. Tap **Edit**, then tap a widget to show its adjustment frame for moving/resizing. Tap empty space or **Done** to lock; use **Back**, **Exit**, or double-tap empty space in edit mode to return to settings.
9. Optional: grant “Display over other apps” and tap **Show as overlay**.

For best results, choose a widget that supports a transparent or dark background. The app cannot change a third-party widget's internal theme.

---

## Display modes

| Mode | Requires overlay permission | Hides system bars | Best for OLED pixel-off | Exit |
| --- | --- | --- | --- | --- |
| Fullscreen mask activity | No | Yes | Yes | Back, Exit, or double-tap empty space in edit mode; tap Edit to select/move/resize widgets |
| Overlay service | Yes | No | Partial | Double-tap, notification action |

Important: an Android overlay cannot reliably hide the status bar or navigation bar. Use the fullscreen activity mode when the goal is to turn off as many pixels as possible.

---

## OLED, burn-in, and power notes

- True per-pixel power-off only works on OLED/AMOLED displays. LCD panels keep the backlight on even for black pixels.
- A pixel is off only if the final rendered color is actually <code>#000000</code>. The app's canvas is pure black, but the widget may draw its own background and content.
- The app cannot force an arbitrary widget to be transparent or dark.
- Pixel shifting reduces the chance of static-image retention/burn-in by moving lit pixels slightly over time. It does not eliminate burn-in risk.
- The screen is kept on while the mask is visible via <code>FLAG_KEEP_SCREEN_ON</code>, because turning the screen off would hide the widget.
- Minimal animation and no background polling keep overhead low.

---

## Android system limitations

| Limitation | Impact |
| --- | --- |
| Normal apps cannot replace or host widgets on the secure lock screen | This is not a lock-screen replacement. Use it while the device is unlocked/in use. |
| Overlays cannot hide system bars | Overlay mode may leave status/navigation pixels lit. Use fullscreen activity mode. |
| Third-party widgets may not have black backgrounds | The host keeps its background transparent, but widget content can light pixels. |
| Some widgets depend on launcher-specific host features | A few widgets may render differently or incompletely outside a launcher. |
| Widget binding may require explicit user approval | If bind permission is denied, the widget cannot be hosted. |
| Some widgets require configuration | The app launches the provider's configure activity and waits for the result. |
| Foreground service notification is required in overlay mode | Android shows an ongoing notification while the overlay is active. |
| Debug APK is not production-signed | Fine for testing; not suitable for distribution. |

---

## Troubleshooting

| Problem | What to do |
| --- | --- |
| “Pick widget” shows no widgets | Make sure widget-providing apps are installed and updated. |
| Widget configuration was cancelled | Pick the widget again and complete its setup flow. |
| Widget does not appear in mask | Reopen settings and confirm a widget is selected; remove/re-pick if needed. |
| Widget has a bright background | Open **Crop & styling** for that widget and choose **Black** background (most reliable); **Transparent** and white text are best-effort. |
| Only part of a widget should be visible | Open **Crop & styling** and drag/resize the blue rectangle over the live preview, or use the X/Y/W/H sliders. |
| Removed widget is still visible | Tap the red **X** while the widget is selected in mask edit mode, or use **Remove** in the setup list; reopen the mask if needed. |
| Overlay button asks for permission | Enable **Display over other apps** for OLED Widget Mask, then tap again. |
| Overlay cannot be hidden | Use the **Hide overlay** notification action or double-tap the overlay. |
| APK install blocked | Enable install from unknown sources for the app you use to open the APK. |
| GitHub artifact expired | Rerun the **Build Debug APK** workflow and download the new artifact. |
| Local Gradle build fails with low memory | Use <code>gradle assembleDebug --no-daemon</code> and ensure <code>org.gradle.jvmargs</code> has at least 2 GB. |

---

## Manual test checklist

- Install the latest debug APK (current: <code>1.5-display-ui</code>, versionCode 8) **over the existing install** without uninstalling first (same package + same debug signing key).
- Open the picker: confirm search filters by widget/app name and providers are grouped under app headers.
- For a selected widget, open **Crop & styling**: drag/resize the blue rectangle (or sliders) to a partial region, choose **Black** background and **Force white text**, Apply, enter mask and confirm only that region is shown with dark background/white text.
- In mask edit mode, long-press/select a widget and tap the red **X**; confirm that widget is removed and the app does not crash.
- Enter mask, scroll down, exit, re-enter; confirm the mask scroll position is restored.
- Pick a widget with no configuration screen; confirm preview and mask rendering.
- Pick a widget with a configuration screen; confirm configure flow completes.
- Confirm the mask background is pure black and system bars are hidden.
- In view mode, confirm the widget list scrolls and tapping a widget does **not** open the widget's own app.
- Tap **Edit**, tap a widget, drag it, and drag the blue corner handle to resize; confirm no external app launches.
- Tap empty space or **Done** to leave edit mode; confirm scrolling works again.
- Confirm double-tap empty space in edit mode, **Exit**, and **Back** all leave the mask.
- Adjust size and offsets; reopen mask and confirm the widget position and scroll position are restored.
- Enable burn-in shift and confirm the widget moves slightly after the configured interval.
- Add and delete widgets from the mask while editing; confirm the “no widget” message appears after deleting the last one.
- Grant overlay permission and confirm overlay mode starts with a notification.
- Confirm the notification **Hide overlay** action stops the overlay.

---

## CI history notes

The first workflow run failed because <code>android-actions/setup-android@v3</code> attempted to install the deprecated <code>tools</code> package. The workflow was updated to install only the required SDK packages.

The second run failed because the hosted runner stopped the Gradle daemon for garbage-collection thrashing. The workflow was updated to set <code>GRADLE_OPTS</code> with a 2048 MB heap and run Gradle with <code>--no-daemon</code>.

Run #3 succeeded and produced an APK artifact. After the multi-widget interaction changes, runs #46–#53 failed at `compileDebugKotlin`: `matchParentSize` was not available in the pinned Compose BOM, and `AppWidgetHost.onCreateView` must return `AppWidgetHostView`. Commits `3361949` and `847360f` fixed those errors; run #55 was green. Run #67 then failed after a mask-scroll restore regression; commits `64e417a` (version bump) and `f6c3e99` (restore once + persist after restore) fixed it; **run #70 is green** and produced the APK artifact linked above. Current workflow warnings are non-blocking action/runtime deprecation warnings.

---

## License

No license has been specified in this repository. Add a <code>LICENSE</code> file if you want to define reuse terms.




