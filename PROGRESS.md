# PROGRESS

## الملخص التقني (حتى 2026-12-18)

### تم إنجازه
- الأساس (موجود على `main`): تطبيق Android/Kotlin + Jetpack Compose (`com.oled.widgetmask`) لعرض AppWidgets فوق قناع أسود OLED.
- دعم متعدد الويدجتات تم تنفيذه ودفعه سابقًا: تخزين قائمة ويدجتات JSON في DataStore (`widgets_json`) مع ترحيل من إعدادات الويدجت الواحد القديمة، وتمرير/استعادة موضع التمرير (Setup/Mask)، Burn-in عام (حركة أفقية مع حركة رأسية صغيرة)، وتحكمات الإضافة/الحذف/الخروج.
- آخر بناء أخضر مُثبت قبل إصلاحات العطل: GitHub Actions run **#45** (`ab6cf70`, نجح) / آخر APK تم تنزيله من run **#44** (`75f35b1`, artifact `oled-widget-mask-debug-apk`).
- إصلاحات جزئية دُفعت على `main` لمحاولة معالجة بلاغ المستخدم (تداخل/انضغاط الويدجتات، عدم التمرير، النقر يفتح التطبيق، الضغط المطول للتحرير لا يعمل):
  - `ab6cf70` (MaskPrefs): تطبيع/تكديس layout قديم ومنع التداخل.
  - `c58d493` (WidgetHostManager): إصلاح مرجعية host ID (`MASK_HOST_ID`) بعد كسر compile.
  - `fff8cb6` / `5ae0009` (MaskActivity): محاولات إصلاح التفاعل (منع نقرات AppWidget، وضع Edit صريح، سكرول في وضع العرض).
  - `0509717`: رفع الإصدار إلى `1.2-multiwidget-fix3` (versionCode 4).

### الحالة الحالية
- ✅ تم استخراج سبب الفشل الفعلي من سجلات run #53 (job `154671005976`، خطوة `Build debug APK`):
  - `MaskActivity.kt:22:43` — `Unresolved reference: matchParentSize` (الاستيراد غير موجود في Compose BOM 2024.06.00).
  - `WidgetHostManager.kt:102:98` — قيمة إرجاع `onCreateView` كانت `View` بينما الدالة المُجاوَرة في `AppWidgetHost` تتطلب `AppWidgetHostView`.
- ✅ تم تطبيق الإصلاح الجراحي في النسختين (`Default Project` و`oled-widget-mask-debug`):
  - `MaskActivity.kt`: حذف استيراد/استخدامات `matchParentSize` واستبدالها بـ `fillMaxSize`؛ إبقاء `LocalDensity` داخل `MaskWidgetItem` فقط.
  - `WidgetHostManager.kt`: تغيير نوع إرجاع `onCreateView` إلى `AppWidgetHostView`.
- ✅ تم الدفع إلى `main` عبر محرر GitHub الويب (git/gh CLI غير متاح محليًا):
  - `3361949` — `Fix compile: return AppWidgetHostView from onCreateView`.
  - `847360f` — `Fix compile: replace matchParentSize with fillMaxSize and scope density`.
- ✅ البناء أخضر: GitHub Actions run **#55** (`847360f`) — [view run](https://github.com/eshowneed/oled-widget-mask-debug/actions/runs/50248541031)، artifact `oled-widget-mask-debug-apk` (id `17204804546`).
- ✅ تم تنزيل الـ artifact واستخراج APK باسم `app-debug-run55-847360f-2026-12-18.apk` في النسختين المحليتين، مع تحديث `app-debug.apk` إلى نفس النسخة.
- ✅ تم تحديث `README.md`/`PROJECT_MAP.md` محليًا بروابط run/artifact الجديدة ووصف وضع Edit الصريح.
- التحقق السلوكي النهائي ما زال يحتاج جهاز المستخدم؛ لا يوجد Android SDK/Gradle/adb محليًا.

## الخطوة التالية
1. طلب اختبار جهاز فعلي من المستخدم للسيناريوهات المبلّغ عنها: سكرول في وضع العرض، عدم فتح تطبيقات الويدجت عند النقر، الدخول بـ **Edit** ثم السحب/التحجيم، النقر خارج الإطار أو **Done** للخروج من التحرير، Add/Delete، الخروج بـ Back/Exit/النقر المزدوج، وثبات المواضع والسكرول وبعد الحركة العامة.
2. في حال ظهور سلوك مختلف، تسجيل ملاحظات المستخدم وإصدار إصلاح جراحي جديد مع بناء أخضر وAPK مرقّم.
