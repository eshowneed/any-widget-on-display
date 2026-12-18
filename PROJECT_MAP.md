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

## Orphans & Pending
- On-device verification by user required: view-mode scrolling, no app launch on widget tap, explicit **Edit** mode selection/move/resize, tap-empty/**Done** lock, Add/Delete, double-tap exit, setup+mask scroll persistence, burn-in horizontal.

