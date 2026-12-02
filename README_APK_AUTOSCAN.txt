دليل بناء تطبيق نغمة (APK) مع أذونات قراءة الموسيقى والفحص عند كل تشغيل

1. انسخ محتويات مجلد www/ إلى مجلد src/main/assets/ داخل مشروع أندرويد في Android Studio.
2. استبدل ملف AndroidManifest.xml و activity_main.xml و MainActivity.java بالملفات الموجودة داخل android-template/.
3. عند فتح التطبيق أو إعادة تشغيله بعد إغلاقه نهائياً:
   - يطلب MainActivity أذونات القراءة المحلية باسم تطبيق "نغمة" (READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE).
   - يستعلم مباشرة عن ملفات الصوت في ذاكرة الجهاز ويرسلها إلى واجهة نغمة لتحديث المكتبة تلقائياً دون إنترنت أو متصفح.
4. من Android Studio اختر:
   Build -> Build Bundle(s) / APK(s) -> Build APK(s)
