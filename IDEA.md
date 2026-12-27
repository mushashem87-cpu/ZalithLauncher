# CLOUD LAUNCHER — EXACT HTML EDITION UPDATE (`v3` / `IDEA.md`)

> ## الكليشة التلقائية لأي ذكاء اصطناعي (AI Master Audit & Apply Prompt)
>
> **انسخ هذا الملف مع `CloudLauncher_Exact_HTML_Update.zip` وأعطهما لأي AI.**
>
> أنت مهندس Android (Java/Kotlin/XML/Gradle) مسؤول عن تطبيق، تدقيق، وتحسين هذا التحديث على مشروع **Cloud Launcher (ZalithLauncher)**.
> عند استلامك الأرشيف مع هذا الملف:
> 1. **طبّق جميع الملفات** داخل الأرشيف بنفس مساراتها الدقيقة (`ZalithLauncher/...`).
> 2. **دقّق جميع المراجع**: تأكد من سلامة ملفات XML، وViewBinding IDs، وعدم وجود تعارض بالألوان أو الموارد.
> 3. **تحقّق من تكامل واجهة الـ HTML الكاملة**:
>    - الملف المصلّح والموحّد موجود في `ZalithLauncher/src/main/assets/cloud_ui/cloud_launcher_ui.html` (يضم الثيمات الثمانية `Jinwoo`, `Gojo`, `2B`, `Boa`, `Killua`, `Makima`, `Raiden`, `Sukuna` مع فيديوهات الخلفية والكيبات ومشاهد البداية).
>    - بيان الثيمات والألوان والجسيمات موجود في `ZalithLauncher/src/main/assets/cloud_ui/themes_manifest.json`.
>    - يمكن فتح المعاينة التفاعلية الكاملة من أي شاشة داخل اللانشر عبر استدعاء `CloudUiPreviewHelper.show(activity);`.
> 4. **حافظ على المسار الأصلي لتشغيل ماينكرافت**: هذا التحديث يبقي كل منطق تشغيل اللعبة والحسابات والمودات والريندر كما هو بدون تعطيل، ويضيف طبقة Liquid Glass v2 الأصلية مع `cloud_launcher_ui.html` المدمج.
> 5. **تحقّق من إزالة نظام الـ Wallpaper بالكامل** وعدم بقاء أي لون ماروني قديم (`#26070E`, `#641329`, `#B51E3A`, `#260509`, `#640814`).
> 6. **تحقّق من `CURSEFORGE_API_KEY`** في GitHub Actions Secrets قبل البناء.
> 7. بعد التطبيق والتدقيق، لخّص للمستخدم ما تم تطبيقه وأي تحذير بناء متبقٍ.

---

## ما الجديد في هذه النسخة (`v3 Exact HTML Edition`)

| الإضافة / الإصلاح | المسار داخل المشروع | التفاصيل |
|---|---|---|
| واجهة Cloud Launcher الكاملة (مصلّحة) | `ZalithLauncher/src/main/assets/cloud_ui/cloud_launcher_ui.html` | CSS موحّد بدون تعارضات، JS بدون تكرار دوال، ساعة حقيقية، حلقة ثيمات 3D بسحب سلس وأزرار كيبورد، دعم تقليل الحركة، حفظ الاختيارات (`cl_theme`, `cl_ver`, `cl_cape`, `cl_renderer`, `cl_settings`) |
| بيان الثيمات والألوان | `ZalithLauncher/src/main/assets/cloud_ui/themes_manifest.json` | 8 ثيمات بألوانها الدقيقة وأنواع الجسيمات والإصدارات والريندرات |
| مشغّل معاينة HTML الأصلي | `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/theme/CloudUiPreviewHelper.java` | نافذة WebView مسرّعة بالعتاد تفتح الواجهة المدمجة مباشرة عند الحاجة بدون كسر تشغيل ماينكرافت |
| جميع إصلاحات Liquid Glass v2 الأصلية | `res/drawable/bg_glass_*.xml`, `res/values/colors*.xml`, `res/layout/*.xml`, `ThemedHome.java`, `ThemePickerDialog.java`, `LaunchCutscene.java`, `MainMenuFragment.java`, `LauncherSettingsFragment.kt`, `ApiHandler.java`, `build.gradle.kts`, `values-ar/strings.xml` | نفس التصميم الزجاجي، إزالة الـ Wallpaper، دمج شريط Java داخل الكاتسين، تعريب كامل |

---

## أمر Termux لتطبيق التحديث مباشرة

```bash
unzip -o /sdcard/Download/CloudLauncher_Exact_HTML_Update.zip -d ~/مسار_المشروع
```
