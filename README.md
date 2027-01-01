<div align="center">

# 📅 SmartCal Native (`v2.0.6`)

**نسخه کاملاً نیتیو اندروید تقویم هوشمند — Kotlin + Jetpack Compose، بدون WebView — با برابری ۱۰۰٪ امکانات نسخه وب و موتور انیمیشن فنری ZedSecure**

[![Release](https://img.shields.io/github/v/release/Siavicii/SmartCalender-Native?style=for-the-badge&color=0EA5E9&label=Release)](https://github.com/Siavicii/SmartCalender-Native/releases/latest)
[![Android](https://img.shields.io/badge/Android-7.0%2B-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Siavicii/SmartCalender-Native/releases/latest)
[![Languages](https://img.shields.io/badge/Languages-FA%20%7C%20KU%20%7C%20EN-8B5CF6?style=for-the-badge)](#)

![SmartCal Native](docs/images/hero.svg)

</div>

---

## ✨ امکانات کلیدی نسخه `v2.0.6`

![Features](docs/images/features.svg)

- **تقویم سه‌گانه واقعی (شمسی، کوردی ۲۷۲۶ و میلادی):** نمای ماهانه و سالانه، سوایپ افقی، تنظیم روز اول هفته و روزهای تعطیل آخر هفته، تمام ۱۳۳ مناسبت ملی/شمسی، مناسبت‌های کوردی، روزهای جهانی و آرشیو دائمی تعطیلات و غیرحضوری‌های اضطراری با ذکر علت و منبع خبری
- **موتور انیمیشن ۶۰/۱۲۰ هرتز سبک ZedSecure:** داک شناور شیشه‌ای با کپسول مایع کشسان (`Stretching Liquid Capsule`) و قابلیت لغزش افقی (`Hold & Scrub`)، گذار فضایی بین تب‌ها، آبشار فنری ورود کارت‌ها، هاله راداری و اتمسفر زنده آب‌وهوا/فصل در تمام تب‌ها بدون افت فریم
- **سه‌زبانه کامل (`فارسی / کوردی / English`):** ۲۱ پوسته طراحی + هماهنگی با رنگ گوشی (**Material You** در اندروید ۱۲ به بالا)، ۷ خانواده فونت اصیل و مقیاس فونت نیتیو ۹۰ تا ۱۱۸٪
- **هواشناسی، میکروکلایمت و اوقات شرعی دقیق:** تشخیص مکان بدون نیاز به مجوز GPS، شاخص‌های دمای حسی، رطوبت، احتمال بارش، اشعه UV، نوار رنگی کیفیت هوا (AQI + توکن اختیاری WAQI) و اوقات شرعی نجومی دقیق بر اساس مختصات شهر
- **استودیو حرفه‌ای دارایی‌ها:** نرخ زنده طلا، سکه، نقره و ارز با درصد تغییر یکدست برای همه آیتم‌ها (تغییر صفر معتبر «۰٫۰۰٪» و مقدار تقریبی با «~»)، لیست اولویت (`★`)، **سبد دارایی با نمودار دونات**، **هشدار قیمت با تبدیل عدد به حروف** و **مبدل چنددارایی**
- **استودیو هوشمند یادداشت، تمرکز و عادت:** چک‌لیست تعاملی، دسته‌بندی و اولویت رنگی، خروجی `.ics` و تقویم گوگل، تایمر پومودورو با **صدای محیطی ۱۰۰٪ آفلاین (`باران، موج دریا، نویز عمیق`)**، ردیاب چندعادت ۷ روزه و یادآورهای تکرارشونده اقساط
- **ابزارها، حریم خصوصی و ویجت‌ها:** مبدل دوطرفه تاریخ، فاصله دو تاریخ، محاسبه سن دقیق و آمار عمر، ساعت جهانی، روزشمارهای شخصی، قفل ۴ رقمی، پشتیبان کامل JSON، ۳ ویجت صفحه اصلی و آیکن پویای عدد روز

![Native](docs/images/native.svg)

## 📥 دانلود

آخرین فایل نصبی `SmartCal-Native-v2.0.6.apk` را از [GitHub Releases](https://github.com/Siavicii/SmartCalender-Native/releases/latest) دانلود و نصب کنید (اندروید ۷.۰ به بالا). این نسخه در کنار نسخه وب نصب می‌شود و تداخلی ایجاد نمی‌کند. APK با کلید ریلیز امضا می‌شود و روی v2.0.2 و v2.0.3 به‌روزرسانی می‌شود؛ اگر نسخه قدیمی‌تر دیباگ‌امضا نصب است اول حذفش کنید.

## 🔗 نسخه‌های دیگر

- نسخه اندروید (WebView): [SmartCalender-Android](https://github.com/Siavicii/SmartCalender-Android)
- وب‌اپلیکیشن پیش‌رونده (PWA): [SmartCalender-PWA](https://github.com/Siavicii/SmartCalender-PWA)

## 🛠️ ساخت از سورس

```bash
python3 generate_icons.py
./gradlew testReleaseUnitTest lintRelease assembleRelease
```

## 📄 مجوز

MIT — [LICENSE](LICENSE)
