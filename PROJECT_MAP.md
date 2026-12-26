# PROJECT_MAP.md

## Goal
Support multiple mask widgets (unlimited) with independent position/size, managed from setup and mask. Fullscreen-only for v1.

## Confirmed constraints (2026-12-17)
- System date checked: 2026-12-17 07:58:43 +00:00
- Keep toolchain unchanged (AGP 8.5.2 / Gradle 8.7 / Kotlin 1.9.24 / Compose BOM 2024.06.00 / compileSdk 34) for no-regression.
- Unlimited widgets; setup list scrolls and remembers last scroll position.
- One global burn-in setting; movement horizontal only, vertical movement small.
- Gestures: view mode scrolls and widget touches are not forwarded; tap **Edit** => edit mode (scroll paused), tap widget => select frame, drag to move, drag corner handle to resize; tap empty or **Done** => lock/deselect; double-tap empty in edit mode => exit.
- Fullscreen mask only for v1 (overlay keeps existing single-behavior minimal; no multi-widget UI work beyond not breaking compile).
- Add/remove on setup and on mask.

## Assumptions
- "On mask add" opens Setup screen (picker flow) over mask; returning shows updated widgets (prefs flow). "On mask remove" is a delete action on selected widget frame.
- Widget data migrated from legacy single-widget prefs to a JSON list (`widgets_json`) in DataStore.
- Each widget has: id, appWidgetId, widthDp, heightDp, offsetXDp, offsetYDp.
- Setup scroll position persisted (index+offset) in DataStore.
- Burn-in applies globally to all widgets by same horizontal delta (+ small vertical delta); selected frame not nudged differently except by global offset.

## Files to touch
- `app/src/main/java/com/oled/widgetmask/widget/MaskPrefs.kt` - data model + JSON list + migration + setup scroll prefs.
- `app/src/main/java/com/oled/widgetmask/widget/WidgetHostManager.kt` - host views for multiple widget IDs.
- `app/src/main/java/com/oled/widgetmask/SetupScreen.kt` - multi-widget list/add/remove, scroll restore, per-widget config.
- `app/src/main/java/com/oled/widgetmask/MaskActivity.kt` - render multiple widgets, selection/edit frame/delete/add button, global burn-in horizontal.
- `app/src/main/java/com/oled/widgetmask/overlay/MaskOverlayService.kt` - keep compile-safe; minimal adaptation to new prefs shape (single/first widget no-regression not required but should not crash).
- `app/src/main/res/values/strings.xml` - new strings.
- `README.md` - docs update.

## Milestones / status
- [x] M0: Inspect codebase/date/deps.
- [x] M1: Prefs model + migration + scroll prefs.
- [x] M2: WidgetHostManager multi-widget support.
- [x] M3: Setup screen multi-widget UI + scroll restore.
- [x] M4: MaskActivity multi-widget render/edit/delete/add + horizontal burn-in + mask scroll restore.
- [x] M5: Overlay service compile-safe adaptation (renders widget list).
- [x] M6: Build verification (Actions run #44) + APK download.
- [x] M7: Fix compile errors from runs #46–#53 (`matchParentSize` → `fillMaxSize`, `onCreateView` returns `AppWidgetHostView`), build green on Actions run #55 (`847360f`), download APK as `app-debug-run55-847360f-2026-12-18.apk`.

## Scroll restore fix (2026-12-18)
- Cause: run #67 (`1a820e7`) keyed restore on all prefs, so burn-in/widget updates re-ran restore and raced `scrollState.maxValue`.
- Fix pushed to GitHub `main`: `64e417a` version bump (`1.3.1-scroll-fix`, versionCode 6), `f6c3e99` (`MaskActivity.kt`: restore once on `(p != null)` + wait for measurable max + `scrollTo` clamp; persist only after `restoredScroll`).
- Build verified: GitHub Actions run **#70** (`f6c3e99`) green; APK artifact `oled-widget-mask-debug-apk`.

## Picker / crop / styling update (2026-12-18/19)
- `MaskPrefs.kt`: `MaskWidget` gained normalized crop (`cropX/cropY/cropWidth/cropHeight`, defaults = full) and `backgroundMode` (0 original / 1 transparent / 2 black) + `forceWhiteText`; JSON parse/encode extended, old data keeps defaults.
- `WidgetHostManager.kt`: `applyWidgetStyle` re-applies black/transparent background and white text after each RemoteViews update; restores originals when disabled.
- `MaskActivity.kt`: red **X** on the selected widget in edit mode removes it; crop rendered by zoom/pan (`graphicsLayer`, pivot 0) inside a clipped box; scroll-restore logic untouched.
- `SetupScreen.kt`: picker searchable + grouped by app; selected widget has **Crop & styling** dialog (live preview, draggable crop rect, sliders, background modes, white text).
- UI/icon (1.5-display-ui): app name became `Black Display`; adaptive launcher icon (`drawable/ic_launcher_foreground.xml`) with OLED-black display + widget blocks; setup screen redesigned with hero card and big full-width **Show on display** CTA.
- `app/build.gradle.kts`: versionCode 8 / `1.5-display-ui`. `applicationId` unchanged; CI restores stable debug keystore from `DEBUG_KEYSTORE_BASE64`, so APK updates over the previous install.

## Identity / GitHub discovery update (2026-12-19)
- Repo renamed `oled-widget-mask-debug` → `any-widget-on-display`; old GitHub URL redirects. `applicationId` remains `com.oled.widgetmask`.
- App label changed `Black Display` → `Any Widget on Display`; setup hero now says "Any widget, on display" and "Pick any Android widget and show it fullscreen on a pure-black OLED display."
- GitHub About filled: description, homepage, and topics (`android`, `kotlin`, `jetpack-compose`, `android-widget`, `oled`, `amoled`, `fullscreen`, `black-screen`, `mobile-app`). Social preview image uploaded.
- New repo assets: `docs/any-widget-on-display-icon.png` and `docs/social-preview.png`; README rewritten for search terms and current v1.6 info.
- `app/build.gradle.kts`: versionCode 9 / `1.6-any-widget-on-display`.
- License: MIT added in root `LICENSE` (owner chose MIT on 2026-12-19); GitHub detects it as MIT.

## Orphans & Pending
- `v40` (`1.26-crop-sliders`, CI run #211 / `51877207649` green, APK `latest-apk/any-widget-on-display-1.26-crop-sliders-v40-run211.apk`): crop sliders Left/Top = pan origin (dynamic `0..1-size` range), Width/Height = zoom by resizing crop around its center; `computeWidgetTransform` Frame-only mode now uses `nativeScaleCap / ((cw + ch) / 2f)` so both width and height always change magnification uniformly; SetupScreen dialogs aligned to `minCrop 0.02` with centered width/height resize.
- `v38` (`1.24-crash-fix`, CI run #208 / `51875451402` green, APK `latest-apk/any-widget-on-display-1.24-crash-fix-v38-run208.apk`): fix crash `IllegalArgumentException: Cannot coerce value to an empty range: maximum 0.01999998 is less than minimum 0.02` in `WidgetRenderMath.computeWidgetTransform` when `cropX≈0.98` and `cropWidth≈0.02` (clamp width/height first, then position against `1 - size`); hardened `minCrop..(1 - pos)` coercions in `SetupScreen.kt`. Device-verified over v37 via adb (no crash entering mask + editor).
- `v37` (`1.23-editor-bugfixes`, CI run #206 / `51874260484` green, APK `latest-apk/any-widget-on-display-1.23-editor-bugfixes-v37-run206.apk`): fix widget vanishing/flashing (cached `AppWidgetHostView` reuse via `onCreateView` + no `stopListening` during refresh, broadcast-only auto-sync, no-op `reattachHostView` when already attached, smooth burn-in nudge), smooth crop/zoom sliders with local drag state + absolute zoom + wider ranges, scale mode effective under crop, local `TextFieldValue` typing fix + draggable overlay text with persisted `overlayTextOffsetX/Y`.
- `v36` (`1.22-photo-editor-panel`, CI run #203 / `51869314249` green, APK `latest-apk/any-widget-on-display-1.22-photo-editor-panel-v36-run203.apk`): movable photo-editor mask panel (draggable header, Crop/Adjust/Style/Text tabs with sliders/presets/swatches/text input, Done/Undo/Reset/Help/Refresh/Remove), corner handles unchanged, existing `MaskWidget` prefs untouched + `overlayTextOffsetX/Y` added in v37 (defaults 0, backward compatible).
- `v35` (`1.21-stability-fixes`, CI run #201 / `51865905758` green, APK `latest-apk/any-widget-on-display-1.21-stability-fixes-v35-run201.apk`): shared `OledWidgetMaskApp.hostManager` with ref-counted listening, `MaskOverlayService` Compose `ViewTree*` owners + transform/style parity + API 34 FGS type, `MaskPrefs` clamp parity (`80..1200`/`60..1200`) + non-destructive `normalizeLayout`, `MaskActivity` recomposition-safe `cornerHandle` drag + single-rebind `reloadWidgets`, async `DebugLog` writer, `allowBackup="false"`.
- Note: `LockAccessibilityService.kt` / `res/xml/accessibility_lock.xml` remain unused and undeclared in manifest (Play Protect).
- Pending: on-device verification of v35 (CI run #201 / `51865905758` green, APK `latest-apk/any-widget-on-display-1.21-stability-fixes-v35-run201.apk`): mask drag/resize past 800dp, corner handles mid-nudge/refresh, auto-sync, overlay mode launch + parity, update-over-existing-install.

