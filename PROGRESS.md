# PROGRESS

## Work in progress (2026-12-18) — picker / mask X / crop / widget styling
- User request: organize widget picker, add X on long-pressed widget in mask to remove, support cropping a widget to an exact visible region, add best-effort force-transparent background and force-white text.
- User accepted black as a reliable fallback: per-widget `backgroundMode` = original / transparent / black (black = most reliable OLED), plus force-white text.
- Plan: local-first surgical edits; keep `PROGRESS.md` updated **continuously**; push source + docs to GitHub and trigger CI after verification.
- Constraints: third-party widget internals cannot always be forced transparent/white; styling is best-effort via view-tree overrides, documented in README.

### Checklist (update after every edit)
- [x] `MaskPrefs.kt`: `MaskWidget` gained `cropX/cropY/cropWidth/cropHeight` (normalized, defaults = full widget) + `backgroundMode` (0 original / 1 transparent / 2 black) + `forceWhiteText`; JSON parse/encode updated; all old data keeps defaults.
- [x] `WidgetHostManager.kt`: `applyWidgetStyle(view, backgroundMode, whiteText)`; `MaskAppWidgetHostView` reapplies style after every `updateAppWidget`; restores original background/text colors when toggled off; clicks stay disabled.
- [x] `MaskActivity.kt`: selected widget in edit mode now has a red **X** (TopEnd) that removes it via `MaskPrefsRepo.removeWidget` + `hostManager.deleteId`; crop applied via `graphicsLayer` (pivot 0, zoom = 1/crop, translate = -crop*size*zoom) inside a `clipToBounds` box; style applied to host view. Scroll-restore fix from run #70 left untouched.
- [x] `SetupScreen.kt`: imports added; "Crop & styling…" button + summary added to selected widget config; tip text updated (X removal + crop/style).
- [x] `SetupScreen.kt`: picker now has search box, filters by widget/app/component, groups by app label (case-insensitive sort), widget rows sorted by label.
- [x] `SetupScreen.kt`: `WidgetCropStylingDialog` added — live host-view preview, draggable crop rectangle + bottom-right resize handle, X/Y/W/H sliders, reset, Original/Transparent/Black buttons, force-white-text switch, best-effort note. Applies via `MaskPrefsRepo.updateWidget`.
- [x] `app/build.gradle.kts`: versionCode 7, versionName `1.4-picker-crop-style`.
- [x] Verified `MaskActivity.kt` and `SetupScreen.kt` structure/imports by re-reading edited regions (brace balance, keys, ranges guarded against `min > max`).
- [x] Updateability requirement (user): `applicationId` unchanged, versionCode 6 -> 7. Found GitHub workflow at run #70 did NOT have the restore step, so signature changed per run. Recovered run #70's exported `debug.keystore` from artifact `17258684166` and added it as repo secret `DEBUG_KEYSTORE_BASE64` via GitHub web UI. Pushing the local workflow that restores it so next APK updates over run #70's install.
- [x] Pushed source/docs commits to GitHub: 8d51d41, c555927, a5c4535, 92dfcd6, 92f9954.
- [x] CI runs 72-75 failed at `:app:compileDebugKotlin` (run 75: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50378241277) due to `pivot` property + missing `offset` import. Fixed locally (`transformOrigin`, added `offset` import); pushed `cf5581d`.
- [x] Run #76 green: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50458659580 (commit `cf5581d23fb28283146de08e652e287ded185118`, `Build Debug APK` success). Steps include **Restore stable debug keystore (if secret set)** = success, build/upload success.
- [x] Artifacts (run #76): `oled-widget-mask-debug-apk` (artifact 17298245485) and `oled-widget-mask-debug-keystore` (17297666913).

## Updateability (user-requested)
- `applicationId` unchanged (`com.oled.widgetmask`).
- Version bumped `versionCode 6 -> 7`, `versionName 1.3.1-scroll-fix -> 1.4-picker-crop-style` (`app/build.gradle.kts`).
- Signing: recovered run #70 debug keystore and set as GitHub repo secret `DEBUG_KEYSTORE_BASE64`; workflow restores it before build. Run #76 shows restore step succeeded, so the APK should install as an update over the run #70 install (same package + same debug key). I cannot device-verify in this environment; user should confirm on device.

## New request (2026-12-19) — icon + professional settings + big visual mask button
- User: "make for it an icon that expresses it, and a professional design in settings with a big and visual button to enter the mask with more clear words like \" on display \" or \" show on Display\" or \"fullscreen\" ..."
- Plan: add adaptive launcher icon (black OLED + widget/frame motif) in vector drawables + mipmap-anydpi; redesign `SetupScreen` top area with big primary "Show on display" CTA and clearer section layout; bump versionCode 8; push+CI.
- [x] `app/src/main/res/drawable/ic_launcher_foreground.xml`: new OLED-black display frame + widget-block motif (green/cyan/white) to express "widgets on black display".
- [x] `app/src/main/res/values/strings.xml`: app name changed to `Black Display`.
- [x] `SetupScreen.kt`: professional top hero card ("Show widgets on black"), big full-width `Show on display` button (56dp), widget count/version row, clearer "Widgets"/"Selected widget"/"OLED protection" sections.
- [x] `app/build.gradle.kts`: bumped to versionCode 8 / `1.5-display-ui` (keeps update path).
- [x] README/PROJECT_MAP updated for `Black Display`, new icon, hero CTA, v1.5; pushed with docs commit.
- [x] GitHub commits for this batch: `2de4e30` icon, `cb22658` rename, `cbf67f1` setup UI, `e2d74ac` version 8, `5a86ac4` docs.
- [x] CI run #81 green: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50459382094 (commit `5a86ac4512d46a1fbeb3cbe3f28f6682b1e904fe`). All steps success incl. **Restore stable debug keystore**, build, artifacts.
- [x] Artifacts run #81: `oled-widget-mask-debug-apk` id 17297563377, `oled-widget-mask-debug-keystore` id 17298466840.
- [x] Updateability preserved: `applicationId` unchanged, versionCode 8, same debug key restored; APK installs over previous build.
- [x] Final local `PROGRESS.md` pushed as `bbb64c...` (docs-only commit).
- [x] User rule added to `AGENTS.md`: ALWAYS provide a local APK path after any new APK; do not report CI success alone.
- [x] Latest APK downloaded locally from run #83 (`5a86ac4`, docs-only rerun of 1.5-display-ui) artifact id `17298053255`: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,772 bytes). Source ZIP kept beside it as `oled-widget-mask-debug-apk.zip`.
- [ ] Update local `README.md`, `PROJECT_MAP.md`, then push those docs to GitHub after work is done.

## New request (2026-12-19) — GitHub discovery / name / icon
- User: "organize my github data, fill the empty needed, and make this app looks good for the searchers, upload the icon and change the name to something for example like 'any widget on display'."
- Plan: rename repo + app label to **Any Widget on Display** (keep `applicationId com.oled.widgetmask`), fill GitHub About (description/topics/homepage), upload icon image into repo and set social preview, refresh README/PROJECT_MAP/PROGRESS with searchable wording, bump versionCode 9, push + CI, then download local APK. (License left untouched: choosing one is a legal decision for the owner.)
- [x] Generated `any-widget-on-display-icon.png` (512px) and `social-preview.png` (1280x640) locally.
- [x] GitHub repo renamed to `any-widget-on-display` (applicationId still `com.oled.widgetmask`; old URL redirects).
- [x] About filled: description "Any Widget on Display — show any Android AppWidget fullscreen on a pure-black OLED screen.", homepage repo link, 9 topics (android, kotlin, jetpack-compose, android-widget, oled, amoled, fullscreen, black-screen, mobile-app).
- [x] Social preview image uploaded/active (`repository-images.githubusercontent.com/1497533159/...`).
- [x] Icon + social preview PNGs uploaded to `docs/` in commit `cd90089`.
- [x] App label changed to `Any Widget on Display`; setup hero copy updated; version bumped to 9 / `1.6-any-widget-on-display`.
- [x] README/PROJECT_MAP rewritten for searchable "Any Widget on Display" wording, current v1.6 info, icon/social assets, and new repo URL.
- [x] Pushed source commits: `a2f22d9` hero copy, `8699a4d` app label, `11da5c5` overlay title, `5c381b5` version 9, `d7b112d` docs.
- [x] CI run #90 green: https://github.com/eshowneed/any-widget-on-display/actions/runs/50462084250 (commit `d7b112d27f6fc7cd6106c517ca48d0b4695424cc`). All steps success incl. stable keystore restore and APK upload.
- [x] Artifacts run #90: APK id `17298828693`, keystore id `17299796064`.
- [x] Fresh local APK downloaded: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,788 bytes); versioned copy `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.6-run90.apk`; SHA256 `FD24A8858385E867DF4028F593A2AC8D835FE3710F4474978A817DEC1F988E9F`.
- [x] Updateability preserved: same `applicationId`, versionCode 9, same debug key; install over the old APK without uninstalling.
- [x] Final docs sync pushed as `c2c3ce5`; CI run #91 green (docs-only rerun of the same v1.6 code): https://github.com/eshowneed/any-widget-on-display/actions/runs/50462557192. APK artifact id `17299142504`.
- [x] Latest local APK refreshed from run #91: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,788 bytes), versioned copy `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.6-run91.apk`; SHA256 `528D28A869491C04EEB1F560D891C8B74A6086813F4CC48E1F2107458B84FAF1`.

## License (2026-12-19)
- User asked in Arabic what a license is, then chose "أضف MIT" (add MIT).
- [x] Added root `LICENSE` with standard MIT text, copyright `2026 eshowneed`.
- [x] README/PROJECT_MAP updated to state MIT.
- [x] Pushed as `3ef420d` (LICENSE + README + PROJECT_MAP + PROGRESS). GitHub API confirms `license.spdx_id = MIT`.
- [x] CI run #92 green: https://github.com/eshowneed/any-widget-on-display/actions/runs/50463346859; APK artifact id `17299348178`.
- [x] Local APK refreshed from run #92: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,788 bytes), versioned copy `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.6-run92.apk`; SHA256 `72CBA28C1613589BFD99E199D6899A9AE7F639340EE03E3750611C8FC3AA94E6`.

### Future backlog (user said "keep for later", 2026-12-19)
- In the setup/settings page, each picked widget should show its own preview.
- Each picked widget row should have a **Settings** button next to **Remove**.
- **Remove** must ask the user to confirm before deleting.
- Move per-widget controls (width, height, crop & styling, etc.) inside that per-widget **Settings** button instead of showing them inline.
- Crop editor should have a movable square handle in **each corner**, not only one bottom-right handle.

### Resume notes
- All requested GitHub metadata/rename/icon/app-name work is done and CI-verified; final docs sync pushed in `c2c3ce5`.
- Do NOT change the `LaunchedEffect(p != null)` scroll restore in `MaskActivity.kt` (fragile, verified in run #70).

## الملخص التقني (حتى 2026-12-18)

### تم إنجازه
- الأساس (موجود على `main`): تطبيق Android/Kotlin + Jetpack Compose (`com.oled.widgetmask`) لعرض AppWidgets فوق قناع أسود OLED.
- دعم متعدد الويدجتات: تخزين قائمة ويدجتات JSON في DataStore (`widgets_json`) مع ترحيل من إعدادات الويدجت الواحد القديمة، وتمرير/استعادة موضع التمرير (Setup/Mask)، Burn-in عام (حركة أفقية مع حركة رأسية صغيرة)، وتحكمات الإضافة/الحذف/الخروج.
- إصلاحات سابقة على `main`: تطبيع layout قديم ومنع التداخل (`ab6cf70`)، إصلاح `MASK_HOST_ID` (`c58d493`)، إصلاحات تفاعل Mask (`fff8cb6`/`5ae0009`)، رفع إصدار `1.2-multiwidget-fix3` (`0509717`).
- إصلاح compile لـ run #53: `3361949` + `847360f`. بناء أخضر مرجعي سابق: run **#55** (`847360f`, artifact `oled-widget-mask-debug-apk`).

### الحالة الحالية (2026-12-18) — إصلاح استعادة تمرير القناع
- **السبب**: كان `LaunchedEffect(p)` يعيد استعادة تمرير Mask عند تغيّر prefs (مثل burn-in) وقد يسبق اكتمال القياس.
- **الإصلاح الجراحي (موجود محليًا ومندفوع على `main`)**:
  - `app/src/main/java/com/oled/widgetmask/MaskActivity.kt` (`f6c3e99`): استعادة مرة واحدة بعد توفر prefs/القياس (`LaunchedEffect(p != null)` + انتظار `scrollState.maxValue` مع `withTimeoutOrNull(1000L)` ثم `scrollTo` بعد clamp)، وحفظ فقط بعد اكتمال الاستعادة (`restoredScroll` flag). إضافة import `kotlinx.coroutines.withTimeoutOrNull`.
  - `app/build.gradle.kts` (`64e417a`): رفع الإصدار إلى `1.3.1-scroll-fix` (versionCode 6).
- **CI / APK**: GitHub Actions run **#70** (`f6c3e99`, `Build Debug APK`) **نجح** ✅
  - Run: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018
  - Artifact: `oled-widget-mask-debug-apk` (من صفحة الـ run)
- لا يوجد Android SDK/Gradle/adb محليًا؛ التحقق النهائي سلوكي على جهاز المستخدم.
- تم تحديث `README.md` و`PROJECT_MAP.md` محليًا برابط/رقم run #70 واختبار استعادة التمرير في القائمة.

## الخطوة التالية
1. تنزيل APK من run #70 (versionCode 6 / `1.3.1-scroll-fix`) وتثبيته على الجهاز.
2. اختبار جهاز فعلي: استعادة موضع التمرير بعد الخروج/الدخول، سكرول وضع العرض، عدم فتح تطبيقات الويدجت عند النقر، Edit/drag/resize، Done/خروج، ثبات المواضع.
3. تسجيل ملاحظات المستخدم؛ إصدار إصلاح جراحي إضافي فقط عند الحاجة.

### New user notes (2026-12-20, added to backlog + active fix)
- User says the scaling/crop frame still looks like it has only one square handle: must be 4 distinct corner handles, one per corner.
- ADD FOR LATER (user repeated): RTL system language breaks crop/scale direction; widget preview only shows small widgets, big widgets must fit fully; preview must be pinned above settings while settings scroll; add Arabic language for Arabic users.
- Active design pass continues: fixing 4 corner handles + LTR crop logic + scaled preview for big widgets + sticky preview + Arabic resources/localized strings.

### Design pass update (2026-12-20, before push)
- Rebuilt main setup page as futuristic control deck with live WidgetPreview on every widget card, status chips, and selected-module highlight.
- WidgetSettingsDialog now has persistent LIVE PREVIEW pinned at top + LAYOUT / CROP / STYLE tabs below it (settings scroll under preview).
- Crop editor rewritten: whole widget fitted into preview (large widgets no longer clipped), single LTR gesture detector, 4 cyan 26dp corner handles on all four corners with white borders/shadow, dimmed outside crop, RTL-safe direction.
- Local previews now size the host view to the preview container so big widgets render fully instead of being clipped by minimumWidth.
- Bumped versionCode 13 / versionName 1.9-redesign.
- Pending: push to GitHub main, trigger CI, confirm green, download APK, report exact local path + SHA256, update device-verified status.

### User repeat + new backlog item (2026-12-20)
- User repeated: scaling frame showed only one square handle; want 4 (one per corner). Fixed in local crop editor rewrite (26dp cyan handles with white borders on all 4 corners, single LTR gesture detector).
- User repeated ADD FOR LATER: RTL direction bug in crop/scale; big widgets not shown fully in preview; preview must be pinned on top layer with settings scrolling below; Arabic language.
- NEW ADD FOR LATER (user 2026-12-20): widgets must synchronize every minute (auto-refresh / RemoteViews update on a 1-minute cadence).
- Current push state: commit 0e28c7d pushed SetupScreen.kt; still pushing Theme.kt, app/build.gradle.kts, PROGRESS.md.

### Scaling vs cropping clarification + fix (2026-12-20)
- User asked difference: mask resize handle changes outer widthDp/heightDp; crop editor changes the visible window inside (cropX/Y/W/H).
- User noted resizing did not scale widget text. Fixed in MaskActivity: host view now renders at provider native min size, and the resize handle applies a visual scale transform so text/icons grow/shrink with the frame. Crop zoom/pan is combined with that scale. Pending CI + device check.

### CI failure + fix (2026-12-20)
- CI run #115 (`db5be91`) failed at Kotlin compile; run #117 (`a7e0e62`, after missing import fix) failed the same way.
- Downloaded job logs and confirmed the only compile errors were `SetupScreen.kt:1427/1428 Unresolved reference: displayW/displayH` in the new 4-corner crop frame size.
- Fixed locally by sizing the crop rectangle from `displayWpx/displayHpx` via the existing `Int.toDp(density)` helper, matching the offset/dim calculations.
- Next: push this fix, re-run CI on `main`, download the green APK, and report exact local path + SHA256.

### Pushed compile fix + CI run #120 (2026-12-20)
- Pushed `47aa60f` (`Fix crop overlay size from display pixels`) and `62bd1fd` (PROGRESS update) to GitHub `main`.
- Manually triggered `Build Debug APK`: run **#120**, ID `50680826313`, commit `62bd1fd745dc33604763234f42dbd40e9db1b503`.
- Status at trigger: queued. Waiting for green result; next step is download `oled-widget-mask-debug-apk`, extract locally, and report exact path + SHA256.

### CI run #120 green + local APK (2026-12-20)
- Run #120 (`https://github.com/eshowneed/any-widget-on-display/actions/runs/50680826313`) completed **success** on commit `62bd1fd745dc33604763234f42dbd40e9db1b503`.
- All steps green, including `Build debug APK`, `Verify APK signing certificate`, and both artifact uploads.
- Artifact `oled-widget-mask-debug-apk`: ID `17387862541`; ZIP SHA256 `74AD6DF3D850741A2C2E3515728447BD16CB745E0138AF8D69D0B61572C1CCF6` (matches GitHub digest).
- Extracted APK locally: `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.9-redesign-v13-run120.apk` (16,349,940 bytes).
- Copy also at `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk`.
- APK SHA256: `050383F9A08F807CC7EC52A5DE71BFB7DFF41FB72B331BBE3727BEB50F2DE9E1`.
- Pending: on-device verification of 4 crop corner handles, big-widget preview fitting, pinned preview, futuristic settings layout, and text scaling with mask resize. RTL crop direction and Arabic localization remain backlog; 1-minute widget sync remains backlog.

### Device feedback after run #120 (2026-12-20) — new fixes required
- User reports: (1) all previews do not show widgets properly; (2) crop settings incorrectly scale widget text; (3) mask resize frame still shows only one square handle and the frame does not move with the widget; (4) widget settings text is not organized well.
- Investigation findings (source review):
  1. `WidgetPreview` inflated the host view at the tiny preview-box size and applied `scaleX = 1/cropW` / `scaleY = 1/cropH`, so big widgets rendered cramped and crop sliders changed text size in every preview. Fix: render at the provider's native size, uniformly fit the box, and never zoom by crop; add a static crop-outline indicator instead.
  2. Crop editor already keeps a static scale, but its copy needs the same native-size fitting and clearer wording so crop never looks like text scaling.
  3. `MaskWidgetItem` selection border used `padding(10.dp)` before `size(...)`, and only one blue BottomEnd resize handle existed. Fix: single frame box sized exactly to the widget, four corner handles, resize updates width/height + offset so the frame tracks the widget.
  4. Settings text was cramped into one meta line; reorganize with clear section cards/labels and short value rows.
- Also add `WidgetHostManager.refreshHostView()` so preview host views (which can be displaced in `AppWidgetHost.mViews` by dialog previews) pull current RemoteViews on recomposition.

### Implemented fixes (2026-12-20) — versionCode 14 / 1.9-fixes
- User asked to offer both resize behaviours with icons instead of forcing one. Added per-widget `scaleContent` flag (default true = new behaviour) with two icon buttons in Layout tab: `CropFree` = Frame only, `ZoomIn` = Scale content. Persisted in JSON with backward-compatible default.
- `WidgetPreview`: renders at provider native size, uniformly fits the whole widget into the preview box, and no longer applies `1/cropW` zoom. Crop is a thin outline only in the settings preview. This fixes cramped previews and crop changing text size.
- `MaskActivity`: selection frame, content and handles now share one box sized exactly to the widget (removed the `padding(10.dp)` before `size`). Four blue corner handles resize TL/TR/BL/BR, pinning the opposite edges and updating offset + size so the frame follows the widget. Red X moved beside the TR handle. Whole item is forced LTR for direction-safe gestures.
- `scaleContent = false` keeps native text size (old behaviour); `true` grows/shrinks text/icons with the frame.
- Settings text reorganized: two short labeled rows on cards, resize-mode section with helper text, and an explicit "crop never resizes text" note. Crop editor wording updated likewise.
- Next: push these 6 files to GitHub main, trigger CI, confirm green, download APK, report exact local path + SHA256.
﻿# PROGRESS

## Work in progress (2026-12-18) — picker / mask X / crop / widget styling
- User request: organize widget picker, add X on long-pressed widget in mask to remove, support cropping a widget to an exact visible region, add best-effort force-transparent background and force-white text.
- User accepted black as a reliable fallback: per-widget `backgroundMode` = original / transparent / black (black = most reliable OLED), plus force-white text.
- Plan: local-first surgical edits; keep `PROGRESS.md` updated **continuously**; push source + docs to GitHub and trigger CI after verification.
- Constraints: third-party widget internals cannot always be forced transparent/white; styling is best-effort via view-tree overrides, documented in README.

### Checklist (update after every edit)
- [x] `MaskPrefs.kt`: `MaskWidget` gained `cropX/cropY/cropWidth/cropHeight` (normalized, defaults = full widget) + `backgroundMode` (0 original / 1 transparent / 2 black) + `forceWhiteText`; JSON parse/encode updated; all old data keeps defaults.
- [x] `WidgetHostManager.kt`: `applyWidgetStyle(view, backgroundMode, whiteText)`; `MaskAppWidgetHostView` reapplies style after every `updateAppWidget`; restores original background/text colors when toggled off; clicks stay disabled.
- [x] `MaskActivity.kt`: selected widget in edit mode now has a red **X** (TopEnd) that removes it via `MaskPrefsRepo.removeWidget` + `hostManager.deleteId`; crop applied via `graphicsLayer` (pivot 0, zoom = 1/crop, translate = -crop*size*zoom) inside a `clipToBounds` box; style applied to host view. Scroll-restore fix from run #70 left untouched.
- [x] `SetupScreen.kt`: imports added; "Crop & styling…" button + summary added to selected widget config; tip text updated (X removal + crop/style).
- [x] `SetupScreen.kt`: picker now has search box, filters by widget/app/component, groups by app label (case-insensitive sort), widget rows sorted by label.
- [x] `SetupScreen.kt`: `WidgetCropStylingDialog` added — live host-view preview, draggable crop rectangle + bottom-right resize handle, X/Y/W/H sliders, reset, Original/Transparent/Black buttons, force-white-text switch, best-effort note. Applies via `MaskPrefsRepo.updateWidget`.
- [x] `app/build.gradle.kts`: versionCode 7, versionName `1.4-picker-crop-style`.
- [x] Verified `MaskActivity.kt` and `SetupScreen.kt` structure/imports by re-reading edited regions (brace balance, keys, ranges guarded against `min > max`).
- [x] Updateability requirement (user): `applicationId` unchanged, versionCode 6 -> 7. Found GitHub workflow at run #70 did NOT have the restore step, so signature changed per run. Recovered run #70's exported `debug.keystore` from artifact `17258684166` and added it as repo secret `DEBUG_KEYSTORE_BASE64` via GitHub web UI. Pushing the local workflow that restores it so next APK updates over run #70's install.
- [x] Pushed source/docs commits to GitHub: 8d51d41, c555927, a5c4535, 92dfcd6, 92f9954.
- [x] CI runs 72-75 failed at `:app:compileDebugKotlin` (run 75: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50378241277) due to `pivot` property + missing `offset` import. Fixed locally (`transformOrigin`, added `offset` import); pushed `cf5581d`.
- [x] Run #76 green: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50458659580 (commit `cf5581d23fb28283146de08e652e287ded185118`, `Build Debug APK` success). Steps include **Restore stable debug keystore (if secret set)** = success, build/upload success.
- [x] Artifacts (run #76): `oled-widget-mask-debug-apk` (artifact 17298245485) and `oled-widget-mask-debug-keystore` (17297666913).

## Updateability (user-requested)
- `applicationId` unchanged (`com.oled.widgetmask`).
- Version bumped `versionCode 6 -> 7`, `versionName 1.3.1-scroll-fix -> 1.4-picker-crop-style` (`app/build.gradle.kts`).
- Signing: recovered run #70 debug keystore and set as GitHub repo secret `DEBUG_KEYSTORE_BASE64`; workflow restores it before build. Run #76 shows restore step succeeded, so the APK should install as an update over the run #70 install (same package + same debug key). I cannot device-verify in this environment; user should confirm on device.

## New request (2026-12-19) — icon + professional settings + big visual mask button
- User: "make for it an icon that expresses it, and a professional design in settings with a big and visual button to enter the mask with more clear words like \" on display \" or \" show on Display\" or \"fullscreen\" ..."
- Plan: add adaptive launcher icon (black OLED + widget/frame motif) in vector drawables + mipmap-anydpi; redesign `SetupScreen` top area with big primary "Show on display" CTA and clearer section layout; bump versionCode 8; push+CI.
- [x] `app/src/main/res/drawable/ic_launcher_foreground.xml`: new OLED-black display frame + widget-block motif (green/cyan/white) to express "widgets on black display".
- [x] `app/src/main/res/values/strings.xml`: app name changed to `Black Display`.
- [x] `SetupScreen.kt`: professional top hero card ("Show widgets on black"), big full-width `Show on display` button (56dp), widget count/version row, clearer "Widgets"/"Selected widget"/"OLED protection" sections.
- [x] `app/build.gradle.kts`: bumped to versionCode 8 / `1.5-display-ui` (keeps update path).
- [x] README/PROJECT_MAP updated for `Black Display`, new icon, hero CTA, v1.5; pushed with docs commit.
- [x] GitHub commits for this batch: `2de4e30` icon, `cb22658` rename, `cbf67f1` setup UI, `e2d74ac` version 8, `5a86ac4` docs.
- [x] CI run #81 green: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50459382094 (commit `5a86ac4512d46a1fbeb3cbe3f28f6682b1e904fe`). All steps success incl. **Restore stable debug keystore**, build, artifacts.
- [x] Artifacts run #81: `oled-widget-mask-debug-apk` id 17297563377, `oled-widget-mask-debug-keystore` id 17298466840.
- [x] Updateability preserved: `applicationId` unchanged, versionCode 8, same debug key restored; APK installs over previous build.
- [x] Final local `PROGRESS.md` pushed as `bbb64c...` (docs-only commit).
- [x] User rule added to `AGENTS.md`: ALWAYS provide a local APK path after any new APK; do not report CI success alone.
- [x] Latest APK downloaded locally from run #83 (`5a86ac4`, docs-only rerun of 1.5-display-ui) artifact id `17298053255`: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,772 bytes). Source ZIP kept beside it as `oled-widget-mask-debug-apk.zip`.
- [ ] Update local `README.md`, `PROJECT_MAP.md`, then push those docs to GitHub after work is done.

## New request (2026-12-19) — GitHub discovery / name / icon
- User: "organize my github data, fill the empty needed, and make this app looks good for the searchers, upload the icon and change the name to something for example like 'any widget on display'."
- Plan: rename repo + app label to **Any Widget on Display** (keep `applicationId com.oled.widgetmask`), fill GitHub About (description/topics/homepage), upload icon image into repo and set social preview, refresh README/PROJECT_MAP/PROGRESS with searchable wording, bump versionCode 9, push + CI, then download local APK. (License left untouched: choosing one is a legal decision for the owner.)
- [x] Generated `any-widget-on-display-icon.png` (512px) and `social-preview.png` (1280x640) locally.
- [x] GitHub repo renamed to `any-widget-on-display` (applicationId still `com.oled.widgetmask`; old URL redirects).
- [x] About filled: description "Any Widget on Display — show any Android AppWidget fullscreen on a pure-black OLED screen.", homepage repo link, 9 topics (android, kotlin, jetpack-compose, android-widget, oled, amoled, fullscreen, black-screen, mobile-app).
- [x] Social preview image uploaded/active (`repository-images.githubusercontent.com/1497533159/...`).
- [x] Icon + social preview PNGs uploaded to `docs/` in commit `cd90089`.
- [x] App label changed to `Any Widget on Display`; setup hero copy updated; version bumped to 9 / `1.6-any-widget-on-display`.
- [x] README/PROJECT_MAP rewritten for searchable "Any Widget on Display" wording, current v1.6 info, icon/social assets, and new repo URL.
- [x] Pushed source commits: `a2f22d9` hero copy, `8699a4d` app label, `11da5c5` overlay title, `5c381b5` version 9, `d7b112d` docs.
- [x] CI run #90 green: https://github.com/eshowneed/any-widget-on-display/actions/runs/50462084250 (commit `d7b112d27f6fc7cd6106c517ca48d0b4695424cc`). All steps success incl. stable keystore restore and APK upload.
- [x] Artifacts run #90: APK id `17298828693`, keystore id `17299796064`.
- [x] Fresh local APK downloaded: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,788 bytes); versioned copy `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.6-run90.apk`; SHA256 `FD24A8858385E867DF4028F593A2AC8D835FE3710F4474978A817DEC1F988E9F`.
- [x] Updateability preserved: same `applicationId`, versionCode 9, same debug key; install over the old APK without uninstalling.
- [x] Final docs sync pushed as `c2c3ce5`; CI run #91 green (docs-only rerun of the same v1.6 code): https://github.com/eshowneed/any-widget-on-display/actions/runs/50462557192. APK artifact id `17299142504`.
- [x] Latest local APK refreshed from run #91: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,788 bytes), versioned copy `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.6-run91.apk`; SHA256 `528D28A869491C04EEB1F560D891C8B74A6086813F4CC48E1F2107458B84FAF1`.

## License (2026-12-19)
- User asked in Arabic what a license is, then chose "أضف MIT" (add MIT).
- [x] Added root `LICENSE` with standard MIT text, copyright `2026 eshowneed`.
- [x] README/PROJECT_MAP updated to state MIT.
- [x] Pushed as `3ef420d` (LICENSE + README + PROJECT_MAP + PROGRESS). GitHub API confirms `license.spdx_id = MIT`.
- [x] CI run #92 green: https://github.com/eshowneed/any-widget-on-display/actions/runs/50463346859; APK artifact id `17299348178`.
- [x] Local APK refreshed from run #92: `C:\Users\Monib\Documents\Default Project\latest-apk\app-debug.apk` (16,300,788 bytes), versioned copy `C:\Users\Monib\Documents\Default Project\latest-apk\any-widget-on-display-1.6-run92.apk`; SHA256 `72CBA28C1613589BFD99E199D6899A9AE7F639340EE03E3750611C8FC3AA94E6`.

### Future backlog (user said "keep for later", 2026-12-19)
- In the setup/settings page, each picked widget should show its own preview.
- Each picked widget row should have a **Settings** button next to **Remove**.
- **Remove** must ask the user to confirm before deleting.
- Move per-widget controls (width, height, crop & styling, etc.) inside that per-widget **Settings** button instead of showing them inline.
- Crop editor should have a movable square handle in **each corner**, not only one bottom-right handle.

### Resume notes
- All requested GitHub metadata/rename/icon/app-name work is done and CI-verified; final docs sync pushed in `c2c3ce5`.
- Do NOT change the `LaunchedEffect(p != null)` scroll restore in `MaskActivity.kt` (fragile, verified in run #70).

## الملخص التقني (حتى 2026-12-18)

### تم إنجازه
- الأساس (موجود على `main`): تطبيق Android/Kotlin + Jetpack Compose (`com.oled.widgetmask`) لعرض AppWidgets فوق قناع أسود OLED.
- دعم متعدد الويدجتات: تخزين قائمة ويدجتات JSON في DataStore (`widgets_json`) مع ترحيل من إعدادات الويدجت الواحد القديمة، وتمرير/استعادة موضع التمرير (Setup/Mask)، Burn-in عام (حركة أفقية مع حركة رأسية صغيرة)، وتحكمات الإضافة/الحذف/الخروج.
- إصلاحات سابقة على `main`: تطبيع layout قديم ومنع التداخل (`ab6cf70`)، إصلاح `MASK_HOST_ID` (`c58d493`)، إصلاحات تفاعل Mask (`fff8cb6`/`5ae0009`)، رفع إصدار `1.2-multiwidget-fix3` (`0509717`).
- إصلاح compile لـ run #53: `3361949` + `847360f`. بناء أخضر مرجعي سابق: run **#55** (`847360f`, artifact `oled-widget-mask-debug-apk`).

### الحالة الحالية (2026-12-18) — إصلاح استعادة تمرير القناع
- **السبب**: كان `LaunchedEffect(p)` يعيد استعادة تمرير Mask عند تغيّر prefs (مثل burn-in) وقد يسبق اكتمال القياس.
- **الإصلاح الجراحي (موجود محليًا ومندفوع على `main`)**:
  - `app/src/main/java/com/oled/widgetmask/MaskActivity.kt` (`f6c3e99`): استعادة مرة واحدة بعد توفر prefs/القياس (`LaunchedEffect(p != null)` + انتظار `scrollState.maxValue` مع `withTimeoutOrNull(1000L)` ثم `scrollTo` بعد clamp)، وحفظ فقط بعد اكتمال الاستعادة (`restoredScroll` flag). إضافة import `kotlinx.coroutines.withTimeoutOrNull`.
  - `app/build.gradle.kts` (`64e417a`): رفع الإصدار إلى `1.3.1-scroll-fix` (versionCode 6).
- **CI / APK**: GitHub Actions run **#70** (`f6c3e99`, `Build Debug APK`) **نجح** ✅
  - Run: https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50371397018
  - Artifact: `oled-widget-mask-debug-apk` (من صفحة الـ run)
- لا يوجد Android SDK/Gradle/adb محليًا؛ التحقق النهائي سلوكي على جهاز المستخدم.
- تم تحديث `README.md` و`PROJECT_MAP.md` محليًا برابط/رقم run #70 واختبار استعادة التمرير في القائمة.

## الخطوة التالية
1. تنزيل APK من run #70 (versionCode 6 / `1.3.1-scroll-fix`) وتثبيته على الجهاز.
2. اختبار جهاز فعلي: استعادة موضع التمرير بعد الخروج/الدخول، سكرول وضع العرض، عدم فتح تطبيقات الويدجت عند النقر، Edit/drag/resize، Done/خروج، ثبات المواضع.
3. تسجيل ملاحظات المستخدم؛ إصدار إصلاح جراحي إضافي فقط عند الحاجة.

### New user notes (2026-12-20, added to backlog + active fix)
- User says the scaling/crop frame still looks like it has only one square handle: must be 4 distinct corner handles, one per corner.
- ADD FOR LATER (user repeated): RTL system language breaks crop/scale direction; widget preview only shows small widgets, big widgets must fit fully; preview must be pinned above settings while settings scroll; add Arabic language for Arabic users.
- Active design pass continues: fixing 4 corner handles + LTR crop logic + scaled preview for big widgets + sticky preview + Arabic resources/localized strings.

### Design pass update (2026-12-20, before push)
- Rebuilt main setup page as futuristic control deck with live WidgetPreview on every widget card, status chips, and selected-module highlight.
- WidgetSettingsDialog now has persistent LIVE PREVIEW pinned at top + LAYOUT / CROP / STYLE tabs below it (settings scroll under preview).
- Crop editor rewritten: whole widget fitted into preview (large widgets no longer clipped), single LTR gesture detector, 4 cyan 26dp corner handles on all four corners with white borders/shadow, dimmed outside crop, RTL-safe direction.
- Local previews now size the host view to the preview container so big widgets render fully instead of being clipped by minimumWidth.
- Bumped versionCode 13 / versionName 1.9-redesign.
- Pending: push to GitHub main, trigger CI, confirm green, download APK, report exact local path + SHA256, update device-verified status.

### User repeat + new backlog item (2026-12-20)
- User repeated: scaling frame showed only one square handle; want 4 (one per corner). Fixed in local crop editor rewrite (26dp cyan handles with white borders on all 4 corners, single LTR gesture detector).
- User repeated ADD FOR LATER: RTL direction bug in crop/scale; big widgets not shown fully in preview; preview must be pinned on top layer with settings scrolling below; Arabic language.
- NEW ADD FOR LATER (user 2026-12-20): widgets must synchronize every minute (auto-refresh / RemoteViews update on a 1-minute cadence).
- Current push state: commit 0e28c7d pushed SetupScreen.kt; still pushing Theme.kt, app/build.gradle.kts, PROGRESS.md.

### Scaling vs cropping clarification + fix (2026-12-20)
- User asked difference: mask resize handle changes outer widthDp/heightDp; crop editor changes the visible window inside (cropX/Y/W/H).
- User noted resizing did not scale widget text. Fixed in MaskActivity: host view now renders at provider native min size, and the resize handle applies a visual scale transform so text/icons grow/shrink with the frame. Crop zoom/pan is combined with that scale. Pending CI + device check.

### CI failure + fix (2026-12-20)
- CI run #115 (`db5be91`) failed at Kotlin compile; run #117 (`a7e0e62`, after missing import fix) failed the same way.
- Downloaded job logs and confirmed the only compile errors were `SetupScreen.kt:1427/1428 Unresolved reference: displayW/displayH` in the new 4-corner crop frame size.
- Fixed locally by sizing the crop rectangle from `displayWpx/displayHpx` via the existing `Int.toDp(density)` helper, matching the offset/dim calculations.
- Next: push this fix, re-run CI on `main`, download the green APK, and report exact local path + SHA256.
