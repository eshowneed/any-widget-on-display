# AGENTS.md

## What this repo is
- Native Android app (`com.oled.widgetmask`, Kotlin + Jetpack Compose) that hosts user-picked AppWidgets on a pure-black OLED mask.
- Single Gradle module `:app` (no `gradlew` scripts checked in; only `gradle/wrapper/gradle-wrapper.properties`). Entrypoints: `app/src/main/AndroidManifest.xml`, `MainActivity.kt`/`SetupScreen.kt` (picker/config UI), `MaskActivity.kt` (fullscreen mask, primary mode), `overlay/MaskOverlayService.kt` (optional overlay, secondary).
- Core logic: `app/src/main/java/com/oled/widgetmask/widget/MaskPrefs.kt` (Preferences DataStore model + JSON migration) and `WidgetHostManager.kt` (`AppWidgetHost`/`AppWidgetHostView` lifecycle + best-effort OLED styling).

## Environment / build (non-obvious)
- Canonical workspace: `C:\Users\Monib\Documents\Default Project`. No local `git`/`gh` CLIs and no local Android SDK/Gradle/adb in this environment; commit/build via GitHub (web editor / browser) + GitHub Actions.
- CI is the source of truth for builds: `.github/workflows/build-apk.yml` (`Build Debug APK`, push to `main`/`master` + `workflow_dispatch`). It installs JDK 17 + Android SDK 34 (`build-tools;34.0.0`) + Gradle 8.7, runs `gradle assembleDebug` (no wrapper), uploads `oled-widget-mask-debug-apk` and `oled-widget-mask-debug-keystore`.
- `gradle.properties` sets `-Xmx4096m`; 2048m previously OOM'd at `:app:mergeExtDexDebug` (D8). Keep it unless you verify otherwise.
- Signing/updateability is fragile and high-stakes: v1.5/v1.6/v1.7 APKs were signed with different certs, so installs over older builds failed with "package conflicts". The old `DEBUG_KEYSTORE_BASE64`-restore/export flow was misleading (export checked `$ANDROID_HOME/.android/debug.keystore` first). Intended fix (local files already prepared): pin debug signing in `app/build.gradle.kts` to `CI_DEBUG_KEYSTORE` (PKCS#12), make the workflow write a known-good keystore to a fixed path and pass `CI_DEBUG_KEYSTORE`, verify APK cert with `apksigner`, and confirm identical signing certs across two green runs before claiming updates work. Do not trust the exported keystore artifact alone. Remote workflow is currently broken (duplicate restore blocks, run #102 failed); push the clean local workflow.
- No automated tests/lint configured. Validation = green CI run + manual on-device check.
- ALWAYS give the user a local APK file to test after any new APK is produced. Download the `oled-widget-mask-debug-apk` artifact from the successful GitHub Actions run into the workspace and report its exact local path; do not report CI success alone.

## Project constraints / gotchas
- Keep toolchain aligned unless intentionally upgrading: AGP 8.5.2, Gradle 8.7, Kotlin 1.9.24, Compose compiler 1.5.14, Compose BOM 2024.06.00, compile/target SDK 34, minSdk 26 (Android 8.0 Oreo), Java 17 (`build.gradle.kts`, `app/build.gradle.kts`). The pinned Compose BOM has bitten builds before (e.g. `matchParentSize` unavailable; use `transformOrigin`, not `pivot`) â€” prefer APIs present in this BOM.
- App icon is adaptive-only (`app/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml`, no legacy pre-API-26 mipmap fallback), so lowering `minSdk` below 26 also requires adding fallback launcher icons and reviewing `MaskOverlayService` / `themes.xml`.
- Widget state is a JSON list (`widgets_json`) in DataStore `mask_prefs` with legacy single-widget migration/normalization in `MaskPrefs.kt`; preserve backward compat when changing prefs/schema (new crop/style fields default to full widget / original style).
- OLED behavior is intentional: pure-black canvas (`#000000`), `WidgetHostManager` defaults host view background to black (`0xFF000000`) with per-widget `backgroundMode` (0 original / 1 transparent / 2 black) and optional `forceWhiteText`; burn-in is global low-overhead nudge (small horizontal + tiny vertical), no continuous animation.
- Mask interaction is fragile: `AppWidgetHostView` clicks must NOT launch external apps (`MaskAppWidgetHostView` swallows touch events and clears click listeners). There are no visible controls in `MaskActivity`: view mode scrolls; edit mode is explicit (long-press to enter/select, drag move, bottom-right blue handle resize, TopEnd red `X` removes selected widget, tap empty space to lock/deselect, double-tap empty space exits). Keep this invariant when touching `MaskActivity`/`WidgetHostManager`.
- Mask scroll restore is fragile: `LaunchedEffect(p != null)` restores once after prefs emit + measurable `maxValue` (1s timeout), and only persists after `restoredScroll` is true. Don't reintroduce the burn-in/update restore race.
- Fullscreen mask is primary; overlay is secondary (`overlay/MaskOverlayService.kt`) but must stay compile-safe and render the widget list. Note: `MaskOverlayService` does not currently apply crop or style overrides.
- Keep `applicationId` (`com.oled.widgetmask`, even though app name is `Any Widget on Display`) and manifest permissions (`QUERY_ALL_PACKAGES`/queries, overlay/FGS/`FOREGROUND_SERVICE_SPECIAL_USE`/notification perms) intact. Bump `versionCode` and `versionName` for updateable releases; `SetupScreen` shows `v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})`.

## Working rules (always follow)
- **Update `PROGRESS.md` continuously while working** â€” after every meaningful step/finding/decision, not only at the end. The user may run out of quota without warning; `PROGRESS.md` must always show the current state, what was just done, what is pending, and exact local paths/IDs. Add short dated sections for new investigations instead of only rewriting old text.
- When the user says "keep for later", add it to both `PROGRESS.md` and the "User-requested backlog" section here immediately.

## Working notes
- Trust source + CI over docs. `README.md`, `PROJECT_MAP.md`, and `PROGRESS.md` carry project history/status; update them when a verified change makes them stale. Check `PROGRESS.md` for the latest device-verified/pending behavior before reworking mask interactions.
- Current handoff state (2026-12-20): remote `main` is on v13/`1.9-redesign` (CI run #120 green, commit `62bd1fd`; signing verification step green). Local APK: `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.9-redesign-v13-run120.apk` (SHA256 `050383F9A08F807CC7EC52A5DE71BFB7DFF41FB72B331BBE3727BEB50F2DE9E1`). Pending: on-device verification of 4 corner handles, big-widget preview, pinned preview, futuristic settings, and text scaling with mask resize. Phone was previously on v1.7-bind-fix (run #98 cert), so moving to the stable-signed line may need one uninstall.

## User-requested backlog / status
- (2026-12-20, SHIPPED in CI run #109) 2026-12-19 "keep for later" items: 4-corner crop handles; per-widget preview in Settings dialog; per-widget icon controls (Eye visibility / Settings / Remove) with remove confirmation; controls in Settings dialog; keep screen awake (FLAG_KEEP_SCREEN_ON); MaskWidget.visible persisted (default true), hidden widgets excluded from mask/overlay. APK: `latest-apk/any-widget-on-display-1.9-keep-later-v12-run109.apk`.
- (2026-12-20, SHIPPED in CI run #120; device verification pending) Design pass: live preview on each main-page widget card, organized futuristic settings UI with pinned preview, 4 distinct crop corner handles, LTR-safe crop math under RTL, big-widget fitting, and mask resize that scales widget text/icons. APK: `latest-apk/any-widget-on-display-1.9-redesign-v13-run120.apk`.
- ADD FOR LATER (user 2026-12-20, repeated; first three implemented in run #120 but still need device confirmation): RTL direction issue while scaling/cropping under RTL system language; big widgets not fully shown in preview; preview pinned top with settings scroll below. Arabic localization remains unimplemented.
- DONE (user 2026-12-23, v23): 1-minute auto-sync uses the exact force-reload path, OFF by default, opt-in toggle in Display & Power, only while mask is open (no background alarm). Avoid 24/7 background polling: user explicitly wants battery drain avoided and asked to be alerted.
- Still backlog/notes: overlay does not apply crop/zoom (style/visibility now applied); crop rendering is in MaskActivity/setup preview only.
- ADD FOR LATER (user 2026-12-23): force reload icon didn't reliably reload widget content; sometimes source app updates content but widget shows old content. Clue: exiting mask then re-entering shows new content. Investigate real sync (ACTION_APPWIDGET_UPDATE with appWidgetIds/component, notifyAppWidgetViewDataChanged, provider refresh, host view rebind/recreate, periodic sync option).


- DONE (user 2026-12-23, v23): app icon set from `C:\Users\Monib\Documents\Default Project\icon for the app 1.jpg` (old `icon for the app.jpg` was replaced by user). Adaptive `mipmap-anydpi-v26/ic_launcher*.xml` + `mipmap-xxxhdpi/ic_launcher_foreground.png` (luminance-alpha foreground) + PNG fallbacks `mipmap-mdpi..xxxhdpi`; applicationId unchanged.

- WORKING RULE (user 2026-12-23): 'keep for later that you already fix dont work on them' - items already implemented/shipped stay in the backlog as shipped/pending device verification; do NOT rework or re-verify them unless explicitly asked.
- WORKING RULE (user 2026-12-23): ALERT the user whenever a requested change may increase battery drain (before/while implementing).

