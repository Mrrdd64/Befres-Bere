# بفرس بره | Befres Bere

بفرس بره یک اپلیکیشن اندرویدی مستقل برای مدیریت اتصال‌ها، ساخت اتوماسیون و زمان‌بندی ارسال‌هاست.

## هویت محصول

| مشخصه | مقدار |
|---|---|
| نام محصول | بفرس بره |
| نام انگلیسی | Befres Bere |
| Android Application ID | `ir.RSL.BefresBere` |
| مخزن | `Mrrdd64/Befres-Bere` |
| نسخه پایه | `1.0.0` |
| کانال انتشار | `stable` |

شناسه اندروید و کلید امضای انتشار پس از اولین انتشار عمومی نباید تغییر کنند.

## چهار بخش اصلی

1. **کجا بره؟** — مدیریت اتصال‌ها، حساب‌ها، APIها و مقصدهای ارسال.
2. **مُلازِم** — ساخت و مدیریت اتوماسیون‌ها.
3. **چاپارخانه** — تنظیم زمان و برنامه ارسال.
4. **آژان** — پایش اجراها و وضعیت ارسال‌ها.

این چهار بخش مرز اصلی محصول هستند؛ قابلیت‌های جدید باید در همین ساختار و به‌صورت مرحله‌ای توسعه پیدا کنند.

## فناوری‌ها

- Kotlin و Jetpack Compose
- Material 3
- معماری ماژولار Gradle
- ذخیره‌سازی امن اطلاعات حساس
- GitHub Actions برای ساخت، آزمون و انتشار APK
- مرکز به‌روزرسانی با بررسی SHA-256، شناسه بسته و گواهی امضای برنامه

## ساختار مخزن

| مسیر | مسئولیت |
|---|---|
| `:app` | پوسته و نقطه ورود اپلیکیشن |
| `:core:designsystem` | سیستم طراحی |
| `:core:module-api` | قرارداد ماژول‌ها |
| `:core:module-runtime` | مدیریت ماژول‌ها |
| `:core:ai-api` | قراردادهای اتصال هوش مصنوعی |
| `:core:ai-runtime` | ارتباط و نگهداری امن اطلاعات AI |
| `:feature:home` | صفحه اصلی |
| `:feature:settings` | تنظیمات |
| `:feature:updates` | به‌روزرسانی |
| `:feature:ai` | قابلیت‌های AI موجود در زیرساخت پایه |

## پیش‌نیاز ساخت

- JDK 17
- Android SDK 37
- Gradle Wrapper 9.6.0
- Android Gradle Plugin 9.5.3
- حداقل Android API 26

## ساخت APK آزمایشی

در ویندوز:

```powershell
.gradlew.bat :app:assembleDebug
```

در Linux یا macOS:

```bash
./gradlew :app:assembleDebug
```

فایل خروجی:

```
app/build/outputs/apk/debug/app-debug.apk
```

## تنظیمات محصول

تنظیمات هویتی و مقصد به‌روزرسانی در فایل زیر نگهداری می‌شود:

`product/app-config/product.properties`

نسخه برنامه در `app/build.gradle.kts` تعیین می‌شود. برای هر انتشار، `versionCode` باید افزایش یابد و تگ Git باید دقیقاً با الگوی `v<versionName>` مطابقت داشته باشد.

## امضای انتشار

برای این محصول باید یک keystore مستقل ساخته شود. کلید امضا یا رمزهای هیچ محصول دیگری را استفاده نکنید.

در مخزن GitHub از مسیر **Settings → Secrets and variables → Actions** این Secretها را تنظیم کنید:

- `BEFRES_BERE_KEYSTORE_BASE64`
- `BEFRES_BERE_STORE_PASSWORD`
- `BEFRES_BERE_KEY_ALIAS`
- `BEFRES_BERE_KEY_PASSWORD`

هیچ‌کدام از این اطلاعات نباید داخل مخزن یا فایل APK به‌صورت متن آشکار ذخیره شوند.

## مستندات

- [معماری](docs/ARCHITECTURE.md)
- [قرارداد ماژول‌ها](docs/MODULE_CONTRACT.md)
- [هسته AI](docs/AI_CORE.md)
- [مرکز به‌روزرسانی](docs/UPDATE_CENTER.md)
- [تنظیمات محصول](product/app-config/README.md)
- [راهنمای انتشار](docs/RELEASING.md)

## مجوز

این پروژه تحت مجوز MIT منتشر می‌شود. فایل `LICENSE` و اطلاعیه حق نشر باید حفظ شوند.
