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
- [ ] Push all changed source + docs to GitHub via web UI (no local git/gh); trigger CI `Build Debug APK`; wait green; report artifact.
- [ ] Update local `README.md`, `PROJECT_MAP.md`, then push those docs to GitHub after work is done.

### Resume notes
- Work stopped mid-edit is safe: each file edit is complete and compiles syntactically on its own; check the file ends/braces before continuing.
- Last action before this note: all source edits complete; README/PROJECT_MAP being finalized locally, then GitHub push + CI.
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
