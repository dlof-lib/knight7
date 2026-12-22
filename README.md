# الفارس 7 — تطبيق القراءة والنشر

تطبيق أندرويد (Kotlin + Jetpack Compose + Firebase) لقصتك:
- **قراءة الفصول** بأسلوب المانجا (يمين ← يسار) أو عمودي، تكبير بالنقر المزدوج، وحفظ مكان القراءة.
- **الأعمال المرتبطة**: شخصيات، أغلفة، فيديو (برابط)، صفحات معلومات.
- **لوحة إدارة لك أنت فقط**: رفع فصل جديد (اختيار الصفحات + ترتيبها + نشر)، رفع أعمال، حذف.
- **إشعار بالفصل الجديد** بدون خادم (فحص كل ساعة بقراءة مستند واحد).

## الإعداد (مرة واحدة)

1. أنشئ مشروعاً في Firebase Console على الخطة المجانية **Spark**، وأضف تطبيق أندرويد بالاسم `com.knight7.app`، ثم نزّل `google-services.json` وضعه في مجلد `app/`.
2. Authentication ← فعّل **Email/Password** ← أنشئ مستخدماً (بريدك وكلمة مرور).
3. Firestore Database ← أنشئ قاعدة بيانات (Production mode).
4. انسخ **UID** حسابك من Authentication، ثم:
   - ضعه في `firestore.rules` مكان `PUT_ADMIN_UID_HERE` والصق القواعد في Firestore ← Rules ← Publish.
   - ضعه في `Config.ADMIN_UID` داخل `Models.kt`.
5. افتح المشروع بـ Android Studio ← Sync ← Run.
6. من تبويب «الإدارة» سجّل الدخول وارفع الفصل الأول.

## كيف تتجنب خطة Blaze المدفوعة
- Firebase Storage يتطلب الآن خطة مدفوعة، لذلك تُخزَّن الصور **داخل Firestore** كبايتات JPEG (Blob) — نفس فكرة base64 لكن بلا زيادة 33%.
- كل صفحة تُضغَط تلقائياً (عرض ≤ 1600px، ≤ 850KB) لتناسب حد مستند Firestore (1MiB).
- الفيديو لا يُخزَّن؛ ارفعه على يوتيوب وضع الرابط في «عمل جديد».
- الإشعارات عبر WorkManager (كل ساعة) لأن FCM من الخادم يحتاج Cloud Functions المدفوعة.

## حدود الخطة المجانية (تحقق منها في صفحة التسعير)
تقريباً: 1GiB تخزين، 50 ألف قراءة/يوم، 20 ألف كتابة/يوم. الفصل بـ 28 صفحة ≈ 10–15MB، أي نحو 70–100 فصل.
التطبيق يخزّن كل صفحة على الجهاز بعد أول قراءة، فلا تُحسب قراءتها مرة ثانية.

## هيكل البيانات
```
chapters/{id}              number, title, summary, pageCount, cover, published, createdAt
chapters/{id}/pages/0000   index, data(Blob)
works/{id}                 type, title, description, link, thumb, createdAt
works/{id}/files/main      data(Blob)
meta/latest                number, title   (للإشعارات)
```

## ملاحظة
الكود كُتب دون إمكانية بنائه هنا (لا يوجد Android SDK ولا شبكة)، فقد يحتاج تصحيحات صغيرة عند أول Sync.
