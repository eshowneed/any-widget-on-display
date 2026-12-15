# OLED Widget Mask

A lightweight native Android app (Kotlin + Jetpack Compose) that shows **only one user-selected AppWidget** on a pure pitch-black (`#000000`) fullscreen canvas. On OLED/AMOLED displays, black pixels emit no light, so the unused screen area is effectively turned off at the panel level.

## Features

- **Widget picker / host**: Integrates `AppWidgetHost` + `AppWidgetManager` to let the user pick any installed widget, allocate/bind a host ID, handle widget configuration activities, and render the hosted `AppWidgetHostView`.
- **True OLED pixel-off mask**: `MaskActivity` renders a solid `#000000` background and hides status/navigation bars (immersive mode) so only the widget pixels are lit.
- **Optional overlay mode**: A foreground service (`MaskOverlayService`) can draw the same black mask + widget as a `TYPE_APPLICATION_OVERLAY` window (requires "Display over other apps"). Useful for "over other apps" use; see limitations below.
- **Burn-in protection**: Subtle periodic pixel-shift (configurable interval/amount) nudges the widget by a few dp in a small bounded pattern.
- **Low power / minimal work**: No polling loops beyond the slow burn-in timer; no animations; Compose UI only for setup; the mask is a static black canvas.
- **Simple controls**: Setup screen to pick/remove widget, adjust size/position, toggle pixel shift, preview, and launch mask.
- **Exit gesture**: Long-press (or double-tap) anywhere on the black mask to exit back to settings. Overlay also posts a notification with a "Hide overlay" action.

## Project structure

```
app/src/main/java/com/oled/widgetmask/
  MainActivity.kt                 # Entry point, hosts setup Compose UI
  SetupScreen.kt                  # Widget picker/bind/config flow + settings + preview
  MaskActivity.kt                 # Fullscreen immersive black mask + widget render + burn-in shift
  OledWidgetMaskApp.kt            # Application class
  ui/theme/Theme.kt               # Dark Compose theme
  widget/
    WidgetHostManager.kt          # AppWidgetHost/AppWidgetManager wrapper (allocate/bind/create/update)
    MaskPrefs.kt                  # DataStore prefs (widget id, size, offsets, burn-in settings)
  overlay/
    MaskOverlayService.kt         # Optional overlay-mode foreground service
app/src/main/AndroidManifest.xml  # Permissions + activity/service declarations
```

## How it works

1. **Pick**: Setup screen allocates a host widget ID (`AppWidgetHost.allocateAppWidgetId()`), launches `ACTION_APPWIDGET_PICK`.
2. **Bind**: If the host isn't allowed, launches `ACTION_APPWIDGET_BIND` for system permission. On success, binds via `bindAppWidgetIdIfAllowed`.
3. **Configure**: If the widget provider declares a configure activity, launches `ACTION_APPWIDGET_CONFIGURE`.
4. **Host & render**: `WidgetHostManager` creates an `AppWidgetHostView` and applies size options (`updateAppWidgetOptions` / `OPTION_APPWIDGET_SIZES`) so responsive widgets layout correctly.
5. **Mask**: `MaskActivity` sets a black Compose background (`Color(0xFF000000)`), enables immersive mode (hides system bars), and places the hosted widget view at the configured position. The burn-in loop updates a small dp offset every N seconds.

## Build

- Android Studio Hedgehog+ / AGP 8.5, Kotlin 1.9.24, Compose BOM 2024.06.00
- `minSdk 26`, `targetSdk 34`

Open the project in Android Studio and run the `app` configuration, or build from CLI:

```bash
./gradlew assembleDebug
```

## Required permissions / manifest notes

- `SYSTEM_ALERT_WINDOW` - only for optional overlay mode ("Display over other apps"). The app prompts the user via `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`.
- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` - required for the overlay foreground service (Android 14+ requires a declared type/property).
- `POST_NOTIFICATIONS` - for the overlay foreground-service notification on Android 13+ (system will request at runtime when posting on supported setups; the notification is low-importance).

The fullscreen `MaskActivity` mode does **not** require overlay permission.

## Android system limitations & notes

- **True pixel-off depends on the display**: Only OLED/AMOLED panels turn off individual pixels for `#000000`. LCD panels still backlight black pixels.
- **Widget backgrounds**: The app cannot force a third-party widget to use a transparent/black background. For maximum savings, choose a widget with a dark/transparent theme. The host view background is kept transparent.
- **System bars**: In `MaskActivity` (an Activity) we hide status/navigation bars using immersive mode; on OLED this means those areas are black/off. In overlay mode, Android does **not** allow an overlay to hide system bars, so bars may remain lit.
- **Lock screen behavior**: A normal app cannot place arbitrary widget-host views on the secure lock screen. The mask is a regular activity (or overlay) shown while the device is unlocked/in use. `FLAG_KEEP_SCREEN_ON` is used while the mask is visible so the widget remains readable; this trades screen-off savings for visible-widget utility (black pixels still save power on OLED).
- **Widget updates**: The host must call `startListening()` while visible to receive updates. Both the setup screen and mask activity manage this in their lifecycle. Some widgets rely on launcher-specific host features and may behave slightly differently outside a launcher.
- **Bind permission**: `ACTION_APPWIDGET_BIND` is a privileged-style flow; the system may show a confirmation dialog. If denied, the widget cannot be hosted.
- **Power/burn-in trade-off**: Pixel shifting moves lit pixels slightly to reduce static-image retention. The shift is small and slow (default every 90s, 6dp) to remain unobtrusive.

## Manual test checklist

- Install on an OLED device/emulator.
- Pick a widget (including one that requires configuration) and confirm it renders in preview.
- Open fullscreen mask: verify background is pure black, system bars hidden, widget visible.
- Long-press/double-tap to exit.
- Enable burn-in shift and confirm the widget moves slightly over time.
- (Optional) Grant overlay permission and start overlay mode; confirm notification + "Hide overlay" action works.
- Rotate device / change size settings and confirm the widget re-layouts.
