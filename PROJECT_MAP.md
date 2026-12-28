# PROJECT_MAP.md

## Goal
Host any number of Android AppWidgets on a pure-black (`#000000`) OLED display. Widgets are picked and configured from the setup screen and arranged/edited in the fullscreen mask (primary) or optional overlay (secondary).

## Current state (2026-12-28, v49 / `1.35-canvas-crop-tool`)
- Latest green build: CI `Build Debug APK` run **#227** (`52296797911`), commit `63fd338`, artifact `oled-widget-mask-debug-apk` id `18049278797`.
- `applicationId`: `com.oled.widgetmask` (unchanged). `versionCode 49`, `versionName 1.35-canvas-crop-tool`.
- Signing: fixed PKCS#12 debug keystore written by the workflow and passed via `CI_DEBUG_KEYSTORE`, verified with `apksigner`; certificate SHA-256 `803e573d3986d00a56bb070244e093860befbe19eb321b0fc340beb9da65872b` (stable → installs over prior builds).
- minSdk 26 / targetSdk 34 / compileSdk 34; AGP 8.5.2, Gradle 8.7, Kotlin 1.9.24, Compose compiler 1.5.14, Compose BOM 2024.06.00, JDK 17.

## Architecture / files
| File | Role |
| --- | --- |
| `app/src/main/AndroidManifest.xml` | Permissions (`QUERY_ALL_PACKAGES`, overlay/FGS), activities, service. |
| `MainActivity.kt` / `SetupScreen.kt` | Picker, live widget cards (MASK VIEW / ORIGINAL, Eye/Reset/Delete/Open in mask), crop & styling editor, OLED settings. |
| `MaskActivity.kt` | Fullscreen mask, scroll/burn-in nudge, selection overlay, movable photo-editor panel, interactive canvas crop frame. |
| `overlay/MaskOverlayService.kt` | Optional foreground-service black overlay rendering the widget list. |
| `widget/MaskPrefs.kt` | Preferences DataStore model (`widgets_json`), legacy single-widget migration, defaults/clamping. |
| `widget/WidgetHostManager.kt` / `WidgetHostSurface.kt` | Shared `AppWidgetHost`/`AppWidgetHostView` lifecycle, surface priority ownership, best-effort OLED styling. |
| `widget/WidgetRenderMath.kt` | Uniform transform from native host view + normalized crop into the display frame; frame bounds. |
| `ui/PixelSkipOverlay.kt` | Optional low-overhead black dither pattern for OLED power saving. |
| `res/mipmap-*` / `res/drawable/ic_launcher_foreground.xml` | Adaptive launcher icon (current artwork derived from `icon for the app 1.jpg`). |
| `docs/any-widget-on-display-icon.png` / `docs/social-preview.png` | Repository icon and social preview matching the current launcher icon. |
| `.github/workflows/build-apk.yml` | JDK/SDK/Gradle setup, fixed debug keystore, `gradle assembleDebug`, apksigner check, artifact upload. |

## Key invariants
- `MaskWidget` stores `widthDp`, `heightDp`, `offsetXDp`, `offsetYDp` (the canvas frame) separately from normalized `cropX`, `cropY`, `cropWidth`, `cropHeight` (which region of widget content is visible inside it). Legacy widgets default to full crop / original styling.
- The mask frame is the canvas: in the mask editor's Crop tab, the full widget content is fitted and centered inside the canvas and a cyan crop frame is spawned in its middle. The crop frame moves and resizes independently of the outer frame; frame drag/resize gestures stay untouched outside Crop mode.
- Widget touches in mask view mode must NOT launch external apps (`MaskAppWidgetHostView` swallows touches and clears click listeners).
- Scroll restore: `LaunchedEffect(p != null)` restores once after prefs emit + measurable `maxValue` (1s timeout); persist only after `restoredScroll` is true.
- `AppWidgetHostView` ownership is priority-based (`MASK=3 > OVERLAY=2 > SETUP=1`) so background setup previews never steal the shared view from the mask.
- Burn-in nudge is a global low-overhead small horizontal + tiny vertical shift, no continuous animation; optional 1-minute auto-sync is off by default and only while the mask is open.
- `PROGRESS.md` is a private local working log and is intentionally gitignored (not published on GitHub).

## Recent shipped milestones
- **v49** (`1.35-canvas-crop-tool`, run #227): interactive canvas crop frame in the mask editor (replaces Crop sliders), Full/1:1/16:9/4:3 presets, Apply/Cancel.
- **v48** (`1.34-crop-overlay`, run #226): crop selection outline in ORIGINAL card preview.
- **v47** (`1.33-frame-handles-fix`, run #225): rotation-aware 4-corner L-brackets, shared frame bounds, drag-frame desync fix.
- **v46** (`1.32-centered-preview-fit`, run #223): whole centered MASK VIEW / ORIGINAL card previews for large and tall widgets.
- **v45** (`1.31-photo-editor-ux`, run #221): movable photo-editor panel with Crop/Transform/Look/Text tabs, opacity/rotation/flip/corner-radius fields.
- **v42** (`1.28-widget-ownership-fix`, run #215): surface-priority host-view ownership + throttled scroll persistence; fixed flicker/vanish while scrolling.
- **v41** (`1.27-pixel-skip-fix`, run #213): replaced oversized shader with viewport-level tiled image blits.
- **v38–v40**: crop transform/crash/left-top-vs-width-height fixes; **v37**: widget vanishing/flashing and slider/typing fixes; **v35**: shared host manager, overlay lifecycle, stability.

## License
MIT (`LICENSE`).
