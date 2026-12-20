<div dir="rtl" align="right">

# راهنمای کامل SmsForwarder — حالت ساده (Simple mode)

این صفحه راهنمای کامل برنامه در **حالت ساده** است؛ حالتی که به‌صورت پیش‌فرض برای کاربران عادی فعال است و همه‌چیز را در یک صفحه ساده برای نمایش و ارسال تماس‌ها خلاصه می‌کند.

> زبان: [فارسی](#fa) | [English](#en)

<a id="fa"></a>

## فهرست

- [حالت ساده چیست؟](#fa-what)
- [راه‌اندازی اولیه](#fa-setup)
- [چک‌لیست نصب دستی](#fa-install)
- [دسترسی‌های لازم](#fa-access)
- [تنظیم سرور و نام دستگاه](#fa-server)
- [صفحه اصلی (تماس‌ها)](#fa-main)
- [همگام‌سازی و ارسال تماس‌ها](#fa-sync)
- [لیست تماس‌ها و وضعیت ارسال](#fa-calls)
- [فیلتر تاریخ (تقویم شمسی)](#fa-filter)
- [منوی کناری](#fa-menu)
- [صفحه درباره برنامه](#fa-about)
- [به‌روزرسانی برنامه](#fa-update)
- [رفع مشکل](#fa-troubleshooting)
- [حریم خصوصی](#fa-privacy)

<a id="fa-what"></a>
## حالت ساده چیست؟

- حالت ساده رابط پیش‌فرض برنامه است و برای پرسنل/کاربران عادی طراحی شده است.
- در این حالت نوار تب‌های حرفه‌ای (گزارش‌ها، قوانین، ارسال‌کننده‌ها، تنظیمات) پنهان است و برنامه مستقیم صفحه **Calls** (تماس‌ها) را نشان می‌دهد.
- تنظیمات پیش‌فرض سرور و وب‌هوک‌ها به‌صورت خودکار در اولین راه‌اندازی وارد می‌شوند.
- تماس‌های ورودی و خروجی گوشی روی سرور شما همگام می‌شوند و وضعیت ارسال هر تماس در همان صفحه نمایش داده می‌شود.
- **بعد از هر به‌روزرسانی برنامه، دستگاه به‌صورت خودکار به حالت ساده برمی‌گردد.**
- برای دیدن امکانات کامل، از منوی کناری گزینه **Expert mode** را بزنید.

<a id="fa-setup"></a>
## راه‌اندازی اولیه

در اولین اجرای برنامه روی دستگاه جدید، پنجره **Initial setup** باز می‌شود:

1. **آدرس سرور (Base URL):** آدرس پایه سرور خود را وارد کنید؛ مثلاً `https://example.com` یا `example.com`.
   - اگر ابتدای آدرس `http://` یا `https://` ننوشته باشید، برنامه به‌صورت خودکار `https://` را اضافه می‌کند.
   - آدرس باید مقدار معتبری داشته باشد، فاصله و کاراکترهای `"` و `\` نداشته باشد؛ در غیر این صورت پیام `Invalid URL, please try again` نمایش داده می‌شود.
2. **نام کارشناس (فارسی):** نام و نام خانوادگی خود را فقط با حروف فارسی وارد کنید؛ اگر نام فارسی نباشد، برنامه پیام خطا نشان می‌دهد و اجازه ادامه نمی‌دهد.
   - سپس **شماره تلفن همراه** (مثلاً `09121234567`) را وارد کنید؛ سرور با این شماره نام رسمی کارشناس را از فهرست پرسنل می‌خواند.
3. بعد از تأیید، برنامه تنظیمات پیش‌فرض همراه برنامه را وارد می‌کند:
   - ارسال‌کننده‌های Webhook با آدرس‌های `{{BASE_URL}}/webhook-test/datasender` و `{{BASE_URL}}/webhook/datasender`
   - قانون تماس `SaleCall` برای ارسال همه تماس‌ها از طریق Webhook
   - آدرس یادداشت تماس: `{{BASE_URL}}/webhook/call-note`
   - آدرس هشدار شبکه: `{{BASE_URL}}/webhook/logger-alert`
   - ساعت ارسال روزانه بر اساس زمان فعلی راه‌اندازی تنظیم می‌شود (تا بار سرور بین دستگاه‌ها پخش شود).
   - حالت ساده فعال و Cactus (زنده نگه داشتن برنامه) روشن می‌شود و قفل برنامه خاموش می‌ماند.
4. پیام **Setup complete** نمایش داده می‌شود و برنامه برای اعمال تنظیمات دوباره راه‌اندازی می‌شود.
5. اگر این مرحله نیمه‌کاره رها شود، در اجرای بعدی دوباره پرسیده می‌شود. دستگاه‌هایی که قبلاً ارسال‌کننده دارند از این مرحله رد می‌شوند.

<a id="fa-install"></a>
## چک‌لیست نصب دستی

فایل نصبی، یک APK `universal` است (هم پردازنده‌های ۳۲ بیتی و هم ۶۴ بیتی) و فقط باید از صفحه‌ی انتشار رسمی دانلود شود. اگر پیام `app not installed as package appears to be invalid` یا `App not installed` دیدید، این موارد را به ترتیب چک کنید:

1. **دانلود کامل باشد:** حجم فایل حدود ۱۸ مگابایت است؛ اگر دانلود قطع شده دوباره دانلود کنید و در صورت درج `SHA-256` در صفحه‌ی انتشار، هش فایل را مقایسه کنید.
2. **سامسونگ (One UI 6.1+):** Settings → Security and privacy → **Auto Blocker** را خاموش کنید (گزینه‌ی Block apps from unauthorized sources / App security check).
3. **شیائومی / HyperOS / MIUI:** **Pure mode** را خاموش کنید؛ در Developer options، **MIUI optimization** و **Verify apps over USB** را خاموش کنید و گوشی را ریبوت کنید. برای نصب با کابل، **Install via USB** را فعال کنید.
4. **مجوز نصب:** به همان برنامه‌ای که فایل را باز می‌کند (مرورگر، فایل منیجر، تلگرام) مجوز **نصب برنامه‌های ناشناخته / Install unknown apps** بدهید.
5. **Play Protect:** اگر پیام Unverified app آمد، **Install anyway** را بزنید یا اسکن Play Protect را موقتاً خاموش کنید.
6. **نسخه‌ی قبلی:** شناسه‌ی برنامه `cn.ppps.forwarder` است؛ وجود نسخه‌ی رسمی یا قدیمی با امضای متفاوت مانع نصب می‌شود. اول آن را حذف کنید (از تنظیمات خود برنامه بکاپ بگیرید).
7. **فضای داخلی:** حدود ۲۰۰ مگابایت فضای آزاد داخلی لازم است؛ برنامه روی SD کارت نصب نمی‌شود.
8. **Android 13+:** بعد از نصب، اطلاعات برنامه ← منوی سه‌نقطه ← **Allow restricted settings** را بزنید (بخش [دسترسی‌های لازم](#fa-access)).

اگر بعد از نصب پیام `SmsForwarder keeps stopping` آمد، آخرین نسخه‌ی منتشرشده را نصب کنید؛ گزارش کرش در `Android/data/cn.ppps.forwarder/files/logs/` ذخیره می‌شود تا بررسی شود.

<a id="fa-access"></a>
## دسترسی‌های لازم

برنامه برای کار کردن در پس‌زمینه و نمایش/ارسال تماس‌ها به دسترسی‌های زیر نیاز دارد. پنجره **Required access** را می‌توانید با زدن آیکون چرخ‌دنده (بالا سمت راست) یا نوار هشدار قرمز **Setup needed** باز کنید.

| مورد | چرا لازم است | کار لازم |
| --- | --- | --- |
| Notifications | سرویس همیشه‌فعال و اطلاع‌رسانی به‌روزرسانی | اجازه دادن به اعلان‌ها |
| Phone state | تشخیص تماس ورودی و خروجی | اجازه دادن به وضعیت تلفن |
| Call log | خواندن تماس‌های گوشی و ارسال به سرور | اجازه دادن به گزارش تماس‌ها |
| Contacts | نمایش نام مخاطب در لیست تماس‌ها | اجازه دادن به مخاطبین |
| Battery optimization off | جلوگیری از توقف همگام‌سازی وقتی صفحه خاموش است | خاموش کردن بهینه‌سازی باتری برای برنامه |
| Autostart | روشن ماندن برنامه درگوشی‌های مختلف | باز شدن تنظیمات مخصوص گوشی و اجازه دادن به اجرای خودکار |
| Cactus keep-alive | زنده نگه داشتن برنامه در پس‌زمینه | به‌صورت خودکار فعال می‌شود؛ اگر تازه فعال شد، برنامه را دوباره باز کنید |
| Restricted settings | محدودیت نصب‌های جانبی در Android 13 و بالاتر | اطلاعات برنامه ← منوی سه‌نقطه ← «Allow restricted settings» |

- دکمه **Allow permissions** درخواست دسترسی‌های عادی (اعلان، وضعیت تلفن، گزارش تماس، مخاطبین) را یک‌جا نمایش می‌دهد.
- روی هر ردیف بزنید تا مستقیم به صفحه تنظیمات همان مورد بروید. علامت سبز یعنی فعال است و علامت قرمز یعنی نیاز به اقدام دارد.
- اگر دسترسی‌ای را دائماً رد کرده باشید، برنامه شما را به صفحه تنظیمات سیستم هدایت می‌کند.
- بعد از انجام موارد دستی (اجرای خودکار/تنظیمات محدود)، می‌توانید **I enabled the rest** را بزنید تا برنامه آن‌ها را تأییدشده در نظر بگیرد.
- در بالای همین پنجره ردیف **Server & device** قرار دارد که برای تغییر نام دستگاه و آدرس سرور استفاده می‌شود.

<a id="fa-server"></a>
## تنظیم سرور و نام دستگاه

- برای تغییر سریع نام و شماره تلفن، در صفحه اصلی کنار نام روی آیکون مداد (تغییر نام و شماره تلفن) بزنید.
- برای تغییر سرور یا هر سه مورد، در پنجره **Required access** روی ردیف **Server & device** (یا **Edit**) بزنید.
- پنجره **Server & device** سه فیلد دارد:
  - **نام کارشناس:** فقط حروف فارسی، حداقل دو حرف (حداکثر ۴۰ کاراکتر، نباید خالی باشد).
  - **شماره تلفن:** شماره موبایل معتبر ایران (مثلاً `09121234567`).
  - **Base URL:** آدرس پایه سرور (مثلاً `https://example.com`).
- اگر نام ذخیره‌شده فارسی نباشد یا شماره تلفن ثبت نشده باشد، صفحه اصلی پنجره نام و شماره تلفن را باز می‌کند و تا اصلاح آن اجازه ادامه نمی‌دهد.
- با ذخیره کردن، نام و شماره تلفن ذخیره می‌شود و **همه آدرس‌های ذخیره‌شده** (یادداشت تماس، هشدار شبکه، Webhook ارسال‌کننده‌ها و نسخه‌های داخل قوانین) از سرور قبلی به سرور جدید منتقل می‌شوند؛ مسیر و کوئری آدرس‌ها حفظ می‌شود.
- آدرس نامعتبر، نام غیرفارسی یا شماره نامعتبر باعث نمایش خطا و باز ماندن پنجره می‌شود. بعد از ذخیره موفق پیام **Server settings saved** نمایش داده می‌شود.
- نام، شماره و سرور در صفحه اصلی به شکل `Phone: ...` و `Server: ...` دیده می‌شوند.

<a id="fa-main"></a>
## صفحه اصلی (تماس‌ها)

صفحه اصلی حالت ساده از بالا به پایین شامل این بخش‌هاست:

1. **نوار بالا:** دکمه منو (سه خط، سمت چپ) — عنوان **Calls** — آیکون چرخ‌دنده (سمت راست) برای باز کردن پنجره دسترسی‌ها و تنظیم سرور.
2. **کادر اطلاعات دستگاه (پس‌زمینه آبی روشن):**
   - نام دستگاه همراه آیکون مداد برای تغییر نام دستگاه
   - آدرس سرور (`Server: ...` یا `Not configured` اگر تنظیم نشده باشد)
   - **Last sync:** آخرین همگام‌سازی موفق (نمایش «Just now»، «N min ago» یا تاریخ و ساعت شمسی)
   - **Last online:** آخرین گزارش آنلاین بودن دستگاه به سرور
   - دکمه **Sync now** برای همگام‌سازی دستی
3. **وضعیت دسترسی‌ها:**
   - سبز: **All required access is enabled**
   - قرمز: **Setup needed: N item(s) — tap to fix**؛ با زدن آن پنجره **Required access** باز می‌شود.
4. **توضیح زمان ارسال:** مثلاً «Calls are sent as soon as they end»، «Unsent calls are sent together daily at HH:MM» یا «Unsent calls are sent together every N minutes».
5. **نوار فیلتر و شمارش:** دکمه فیلتر تاریخ در سمت چپ و تعداد تماس‌های نمایش‌داده‌شده در سمت راست (مثلاً `12 calls`).
6. **لیست تماس‌ها:** جدیدترین تماس‌ها در بالا، حداکثر ۵۰۰ تماس اخیر. اگر تماسی نباشد پیام **No calls** و اگر دسترسی گزارش تماس داده نشده باشد پیام **Call log permission is required to show calls** نمایش داده می‌شود.
7. لیست هر ۱۰ ثانیه در حالی که صفحه باز است به‌روز می‌شود.

<a id="fa-sync"></a>
## همگام‌سازی و ارسال تماس‌ها

- با باز کردن برنامه یا زدن **Sync now**، برنامه به سرور گزارش آنلاین می‌دهد، گزارش‌های ارسال‌نشده را می‌فرستد و تماس‌هایی که از آخرین بار جا افتاده‌اند را برای ارسال صف می‌کند.
- بعد از راه‌اندازی اولیه، یک‌بار کل تاریخچه تماس‌ها به‌صورت کامل بارگذاری و ارسال می‌شود.
- **Sync now:** وضعیت به `Syncing…` تغییر می‌کند و در صورت موفقیت پیام `Synced just now` و در صورت خطا `Sync failed. Check the connection and server.` نمایش داده می‌شود. اگر تا ۲۰ ثانیه پاسخی نرسد، پیام `Waiting for a network connection…` نمایش داده می‌شود.
- همگام‌سازی خودکار هنگام باز شدن برنامه حداکثر هر ۲۰ ثانیه یک‌بار انجام می‌شود.
- اگر ارسال تماس‌ها به‌صورت دسته‌ای/روزانه تنظیم شده باشد، تماس‌های ارسال‌نشده تا زمان مقرر در صف می‌مانند (وضعیت **Pending**). در غیر این صورت تماس‌ها بلافاصله پس از پایان تماس ارسال می‌شوند.

<a id="fa-calls"></a>
## لیست تماس‌ها و وضعیت ارسال

هر ردیف لیست شامل این موارد است:

- آیکون نوع تماس (ورودی، خروجی، بی‌پاسخ و...)
- نام مخاطب؛ اگر در مخاطبین نباشد شماره و اگر آن هم نباشد **Unknown number**
- شماره زیر نام (وقتی نام مخاطب موجود باشد)
- نوع تماس و تاریخ/ساعت شمسی
- مدت تماس یا مدت زنگ خوردن (برای تماس‌های بی‌پاسخ/زنگ)
- وضعیت ارسال:
  - **Sent** (سبز): با موفقیت ارسال شده است.
  - **Pending** (نارنجی): در انتظار ارسال است (مثلاً در صف ارسال دسته‌ای یا بدون اتصال).
  - **Not sent** (قرمز): ارسال ناموفق بوده است.

<a id="fa-filter"></a>
## فیلتر تاریخ (تقویم شمسی)

- دکمه فیلتر به‌صورت پیش‌فرض **All dates** است؛ یعنی همه تماس‌ها نمایش داده می‌شوند.
- با زدن آن پنجره **Select date range** باز می‌شود:
  - دکمه **Today** برای انتخاب سریع امروز
  - فلش‌های ماه قبل/بعد برای جابه‌جایی ماه (تقویم شمسی)
  - تاریخ را با زدن روز اول و سپس روز آخر بازه انتخاب کنید؛ یا با فیلدهای **From** و **To**
  - دکمه **Apply** برای اعمال فیلتر
- بعد از انتخاب، روی دکمه فیلتر بازه انتخاب‌شده نمایش داده می‌شود (مثلاً `Date: ...`) و تعداد تماس‌های فیلترشده در کنار آن می‌آید.

<a id="fa-menu"></a>
## منوی کناری

با زدن آیکون سه‌خط بالا سمت چپ، منوی کناری باز می‌شود. در حالت ساده فقط این گزینه‌ها وجود دارد:

- **Expert mode:** رابط را به حالت حرفه‌ای تغییر می‌دهد (در حالت حرفه‌ای همین گزینه **Simple mode** نام دارد). برگرداندن به حالت ساده از منوی همان حالت حرفه‌ای انجام می‌شود.
- **Help:** همین صفحه راهنما را در مرورگر داخلی برنامه باز می‌کند.
- **About:** صفحه درباره برنامه (نسخه، بررسی به‌روزرسانی، پاک کردن حافظه موقت، توافق‌نامه کاربری و حریم خصوصی).

> بعد از هر به‌روزرسانی برنامه، حالت ساده دوباره پیش‌فرض می‌شود حتی اگر روی حالت حرفه‌ای بوده باشید.

<a id="fa-about"></a>
## صفحه درباره برنامه

در حالت ساده، صفحه **About** شامل این بخش‌هاست:

- **AppVer:** نسخه فعلی برنامه (مثلاً `3.5.12 (1405/09/24 10:22)`). با زدن روی آن جزئیات نسخه، کد نسخه، زمان ساخت و شناسه کامیت نمایش داده می‌شود.
- **Auto check:** تیک بررسی خودکار به‌روزرسانی؛ در صورت فعال بودن، هنگام باز شدن برنامه به‌روزرسانی بررسی می‌شود.
- **Check:** بررسی دستی به‌روزرسانی؛ در صورت وجود نسخه جدید دانلود شده و نصب‌کننده باز می‌شود.
- **Cache Size:** حجم حافظه موقت و دکمه **Clear** برای پاک کردن آن.
- **User Agreement:** توافق‌نامه کاربری
- **Privacy Policy:** سیاست حریم خصوصی

<a id="fa-update"></a>
## به‌روزرسانی برنامه

- اگر **Auto check** فعال باشد، هنگام باز شدن برنامه (حداکثر هر ۱۰ دقیقه یک‌بار) به‌روزرسانی بررسی می‌شود. با دکمه **Check** هم می‌توانید دستی بررسی کنید.
- اگر نسخه جدید باشد، دانلود شده و صفحه نصب سیستم باز می‌شود.
- **هر به‌روزرسانی، برنامه را به حالت ساده برمی‌گرداند** و یک بار همگام‌سازی کامل انجام می‌شود.

<a id="fa-troubleshooting"></a>
## رفع مشکل

- **تماسی نمایش داده نمی‌شود یا نمی‌رسد:**
  - پنجره **Required access** را باز کنید و همه موارد (به‌ویژه Call log، Phone state، Battery optimization و Autostart) را تأیید کنید.
  - در گوشی‌های مختلف ممکن است تنظیمات اجرای خودکار در بخش باتری یا امنیت گوشی باشد.
  - اینترنت و آدرس سرور را بررسی کنید و **Sync now** را بزنید.
  - اگر نوشته `Call log permission is required to show calls` را دیدید، دسترسی Call log را بدهید.
- **وضعیت Pending یا Not sent:**
  - Pending یعنی هنوز در صف است (مثلاً زمان ارسال دسته‌ای نرسیده یا اینترنت قطع است). با وصل شدن اینترنت و زدن **Sync now** یا رسیدن زمان ارسال، ارسال می‌شود.
  - Not sent یعنی تلاش ارسال ناموفق بوده؛ اتصال و تنظیمات سرور/Webhook را بررسی کنید.
- **پیام Sync failed:** اتصال اینترنت، درستی آدرس سرور در **Server & device** و در دسترس بودن سرور را بررسی کنید.
- **پیام Invalid URL:** آدرس را با `https://` یا `http://` و نام دامنه معتبر وارد کنید؛ فاصله و کوتیشن نداشته باشد.
- **نام دستگاه اشتباه است:** کنار نام دستگاه در صفحه اصلی آیکون مداد را بزنید و نام جدید را ذخیره کنید.
- **سرور عوض شده:** از چرخ‌دنده صفحه اصلی، ردیف **Server & device** را باز کنید و مقدار جدید را ذخیره کنید.
- **برنامه در پس‌زمینه متوقف می‌شود:** بهینه‌سازی باتری را خاموش کنید، اجرای خودکار (Autostart) را فعال کنید و مطمئن شوید Cactus keep-alive روشن است.
- **برنامه به حالت حرفه‌ای رفته و می‌خواهید برگردید:** از منوی کناری در حالت حرفه‌ای گزینه **Simple mode** را انتخاب کنید. با به‌روزرسانی بعدی هم خودکار به حالت ساده برمی‌گردد.
- **محدودیت تنظیمات در Android 13+:** اگر در پنجره دسترسی‌ها گزینه **Restricted settings** قرمز است، به اطلاعات برنامه بروید، منوی سه‌نقطه را باز کنید و **Allow restricted settings** را بزنید.

- **`app not installed` / `package appears to be invalid` یا `SmsForwarder keeps stopping`:** [چک‌لیست نصب دستی](#fa-install) را مرحله‌به‌مرحله انجام دهید و آخرین نسخه‌ی منتشرشده را نصب کنید؛ لاگ کرش در `Android/data/cn.ppps.forwarder/files/logs/` ذخیره می‌شود.

<a id="fa-privacy"></a>
## حریم خصوصی

- اطلاعات تماس‌ها، نام دستگاه، گزارش آنلاین و هشدارها فقط به سرور تنظیم‌شده توسط شما (آدرس Base URL) ارسال می‌شوند.
- برنامه داده تحلیلی یا تبلیغاتی جمع‌آوری نمی‌کند و برای بررسی به‌روزرسانی فقط از مخزن انتشار استفاده می‌کند.
- قفل برنامه به‌صورت پیش‌فرض در راه‌اندازی اولیه وارد نمی‌شود.

</div>

---

<div dir="ltr" align="left">

<a id="en"></a>

# SmsForwarder Help — Simple Mode

This page is the complete guide for the app in **Simple mode**, the default interface for regular users that keeps call viewing and sending on one plain screen.

## Contents

- [What is Simple mode?](#en-what)
- [First-time setup](#en-setup)
- [Installation checklist](#en-install)
- [Required access](#en-access)
- [Server and device settings](#en-server)
- [Main screen (Calls)](#en-main)
- [Syncing and sending calls](#en-sync)
- [Call list and delivery status](#en-calls)
- [Date filter (Persian calendar)](#en-filter)
- [Side menu](#en-menu)
- [About screen](#en-about)
- [App updates](#en-update)
- [Troubleshooting](#en-troubleshooting)
- [Privacy](#en-privacy)

<a id="en-what"></a>
## What is Simple mode?

- Simple mode is the app's default UI and is designed for regular personnel/users.
- The expert tab bar (Logs, Rules, Senders, Settings) is hidden and the app opens directly on the **Calls** screen.
- Default server and webhook settings are imported automatically during first-time setup.
- Incoming and outgoing calls from the phone are synchronized to your server and each call's delivery status is shown on the same screen.
- **Every app update automatically returns the device to Simple mode.**
- To see all advanced features, tap **Expert mode** in the side menu.

<a id="en-setup"></a>
## First-time setup

On the first launch on a new device, the **Initial setup** dialog opens:

1. **Server base URL:** Enter your server base address, for example `https://example.com` or `example.com`.
   - If the address does not start with `http://` or `https://`, the app adds `https://` automatically.
   - The address must be valid and must not contain spaces, `"` or `\`; otherwise `Invalid URL, please try again` is shown.
2. **Expert name (Persian):** Enter your full name using Persian letters only; a non-Persian name shows an error and the app does not continue.
   - Then enter the **mobile phone number** (for example `09121234567`); the server uses it to look up the expert's official name in the personnel directory.
3. After confirmation, the app imports the bundled default configuration:
   - Webhook senders at `{{BASE_URL}}/webhook-test/datasender` and `{{BASE_URL}}/webhook/datasender`
   - Call rule `SaleCall` that forwards all calls through Webhook
   - Call-note URL: `{{BASE_URL}}/webhook/call-note`
   - Network-alert URL: `{{BASE_URL}}/webhook/logger-alert`
   - The daily sending time is set from the current setup time so load is spread across devices.
   - Simple mode and Cactus keep-alive are enabled and the app lock stays off.
4. The **Setup complete** message is shown and the app restarts to apply the settings.
5. If setup is abandoned halfway, it is asked again on the next launch. Devices that already have senders skip this step.

<a id="en-install"></a>
## Installation checklist

The release is a single `universal` APK (works on both 32-bit and 64-bit phones) and should only be downloaded from the official releases page. If you see `app not installed as package appears to be invalid` or `App not installed`, check these in order:

1. **Complete download:** the file is about 18 MB; re-download if truncated and compare its SHA-256 with the release digest when available.
2. **Samsung (One UI 6.1+):** Settings → Security and privacy → turn off **Auto Blocker** (Block apps from unauthorized sources / App security check).
3. **Xiaomi / HyperOS / MIUI:** turn off **Pure mode**; in Developer options turn off **MIUI optimization** and **Verify apps over USB**, then reboot. For cable installs enable **Install via USB**.
4. **Install permission:** grant **Install unknown apps** to the app that opens the file (browser, file manager, Telegram).
5. **Play Protect:** choose **Install anyway** on the Unverified app prompt, or temporarily disable Play Protect scanning.
6. **Previous version:** the package id is `cn.ppps.forwarder`; an official or older build signed with a different key blocks installation, so uninstall it first (back up settings from inside the app).
7. **Internal storage:** keep about 200 MB free; the app cannot be installed on an SD card.
8. **Android 13+:** after installing, open App info → three-dot menu → **Allow restricted settings** (see [Required access](#en-access)).

If `SmsForwarder keeps stopping` appears after installation, install the latest published release; crash reports are written to `Android/data/cn.ppps.forwarder/files/logs/`.

<a id="en-access"></a>
## Required access

The app needs the following access items to work in the background and to show/send calls. Open the **Required access** dialog with the gear icon (top right) or the red **Setup needed** bar.

| Item | Why it is needed | What to do |
| --- | --- | --- |
| Notifications | Always-on service and update notifications | Allow notifications |
| Phone state | Recognize incoming and outgoing calls | Allow phone state |
| Call log | Read the phone's calls and send them to the server | Allow call log |
| Contacts | Show contact names in the call list | Allow contacts |
| Battery optimization off | Prevent Android from stopping syncing while the screen is off | Turn off battery optimization for the app |
| Autostart | Keep the app running on different phone brands | Open the device-specific settings and allow autostart |
| Cactus keep-alive | Keep the app alive in the background | Enabled automatically; if it was just enabled, reopen the app |
| Restricted settings | Sideloaded-app restriction on Android 13+ | App info → three-dot menu → "Allow restricted settings" |

- The **Allow permissions** button requests the normal runtime permissions (notifications, phone state, call log, contacts) in one system prompt.
- Tap any row to open the system settings screen for that item. A green check means enabled; a red mark means action is needed.
- If you permanently denied a permission, the app takes you to the system permission screen.
- After completing manual items (autostart/restricted settings), you can tap **I enabled the rest** so the app treats them as confirmed.
- The **Server & device** row at the top of this dialog is used to change the Persian expert name, phone number and server base URL.

<a id="en-server"></a>
## Server and device settings

- To change the name and phone quickly, tap the pencil icon (Edit name and phone) next to the name on the main screen.
- To change the server or all three values, tap the **Server & device** row (or **Edit**) in the **Required access** dialog.
- The **Server & device** dialog has three fields:
  - **Expert name:** Persian letters only, at least two letters (up to 40 characters, cannot be empty).
  - **Phone number:** a valid Iranian mobile number (for example `09121234567`).
  - **Base URL:** the server base address (for example `https://example.com`).
- If the saved name is not Persian or no phone number is stored, the main screen opens the name/phone dialog and blocks use until it is fixed.
- Saving stores the name and phone and moves **all stored addresses** (call-note URL, network-alert URL, sender Webhooks and the copies inside rules) from the old server to the new one while keeping each path and query.
- An invalid URL, non-Persian name or invalid phone keeps the dialog open with an error. A successful save shows **Server settings saved**.
- The phone and server are shown on the main screen as `Phone: ...` and `Server: ...`.

<a id="en-main"></a>
## Main screen (Calls)

From top to bottom, the Simple mode main screen contains:

1. **Top bar:** menu button (three lines, left) — title **Calls** — gear icon (right) to open the access and server dialog.
2. **Device info card (light blue background):**
   - Device name with a pencil icon to edit it
   - Server address (`Server: ...` or `Not configured` if not set)
   - **Last sync:** last successful sync ("Just now", "N min ago", or Persian date and time)
   - **Last online:** last online report sent to the server
   - **Sync now** button for a manual sync
3. **Access status:**
   - Green: **All required access is enabled**
   - Red: **Setup needed: N item(s) — tap to fix**; tapping opens the **Required access** dialog.
4. **Sending schedule description:** for example "Calls are sent as soon as they end", "Unsent calls are sent together daily at HH:MM", or "Unsent calls are sent together every N minutes".
5. **Filter and count bar:** date filter button on the left and number of displayed calls on the right (for example `12 calls`).
6. **Call list:** newest calls first, up to the latest 500 calls. If there are no calls it shows **No calls**; if call-log permission is missing it shows **Call log permission is required to show calls**.
7. The list refreshes every 10 seconds while the screen is visible.

<a id="en-sync"></a>
## Syncing and sending calls

- Opening the app or tapping **Sync now** reports online to the server, sends pending logs, and queues calls that were missed since the last sync.
- After initial setup, the entire call history is uploaded once on the next sync.
- **Sync now:** the state changes to `Syncing…`; success shows `Synced just now` and failure shows `Sync failed. Check the connection and server.` If no response arrives within 20 seconds, `Waiting for a network connection…` is shown.
- Automatic sync on app open runs at most once every 20 seconds.
- If calls are scheduled in batch/daily mode, unsent calls stay queued until the configured time (status **Pending**). Otherwise calls are sent immediately after they end.

<a id="en-calls"></a>
## Call list and delivery status

Each list row shows:

- Call type icon (incoming, outgoing, missed, etc.)
- Contact name; if not in contacts, the number; if neither is available, **Unknown number**
- Number below the name (when a contact name exists)
- Call type and Persian date/time
- Call duration or ring duration (for unanswered/ringing calls)
- Delivery status:
  - **Sent** (green): delivered successfully.
  - **Pending** (orange): waiting to be sent (for example in batch queue or offline).
  - **Not sent** (red): delivery failed.

<a id="en-filter"></a>
## Date filter (Persian calendar)

- The filter button defaults to **All dates**, showing all calls.
- Tapping it opens the **Select date range** dialog:
  - **Today** button for a quick selection of today
  - Previous/next month arrows to move between months (Persian calendar)
  - Select the range by tapping the first day and then the last day, or using the **From** and **To** fields
  - **Apply** button to apply the filter
- After selection, the filter button shows the chosen range (for example `Date: ...`) and the count of filtered calls is shown next to it.

<a id="en-menu"></a>
## Side menu

Tap the three-line button at the top left to open the side menu. In Simple mode it only contains:

- **Expert mode:** switches the UI to expert mode (in expert mode the same item is named **Simple mode**). Switching back to Simple mode is done from that expert-mode menu.
- **Help:** opens this help page in the app's built-in browser.
- **About:** the About screen (version, update check, clear cache, user agreement, privacy policy).

> After every app update, Simple mode becomes the default again even if the device was in Expert mode.

<a id="en-about"></a>
## About screen

In Simple mode, the **About** screen contains:

- **AppVer:** current app version (for example `3.5.12 (1405/09/24 10:22)`). Tapping it shows version details, version code, build time and commit ID.
- **Auto check:** automatic update check toggle; when enabled, updates are checked when the app opens.
- **Check:** manual update check; if a newer version exists it is downloaded and the installer opens.
- **Cache Size:** cache size and **Clear** button to clear it.
- **User Agreement**
- **Privacy Policy**

<a id="en-update"></a>
## App updates

- When **Auto check** is enabled, the app checks for updates when opened (at most once every 10 minutes). You can also check manually with **Check**.
- If a newer version exists, it is downloaded and the system installer opens.
- **Every update returns the app to Simple mode** and triggers a full sync once.

<a id="en-troubleshooting"></a>
## Troubleshooting

- **No calls shown or delivered:**
  - Open **Required access** and enable every item (especially Call log, Phone state, Battery optimization and Autostart).
  - On some phone brands, autostart settings are under battery or security settings.
  - Check internet and server address, then tap **Sync now**.
  - If you see `Call log permission is required to show calls`, grant Call log permission.
- **Pending or Not sent status:**
  - Pending means the call is still queued (for example batch send time has not arrived or there is no internet). It is sent when the connection returns, after **Sync now**, or when the scheduled time arrives.
  - Not sent means delivery attempts failed; check the connection and server/Webhook settings.
- **Sync failed message:** check internet, the server address in **Server & device**, and that the server is reachable.
- **Invalid URL message:** enter a valid address with `https://` or `http://` and a valid host name; no spaces or quotes.
- **Wrong device name:** tap the pencil icon next to the device name on the main screen and save the new name.
- **Changed server:** open **Server & device** from the gear icon on the main screen and save the new address.
- **App stops in the background:** turn off battery optimization, enable Autostart, and make sure Cactus keep-alive is on.
- **App is in expert mode and you want to return:** choose **Simple mode** in the expert-mode side menu. The next app update also returns to Simple mode automatically.
- **Restricted settings on Android 13+:** if **Restricted settings** is red in the access dialog, open App info, tap the three-dot menu, and choose **Allow restricted settings**.

- **`app not installed` / `package appears to be invalid` or `SmsForwarder keeps stopping`:** follow the [Installation checklist](#en-install) step by step and install the latest published release; crash reports are saved under `Android/data/cn.ppps.forwarder/files/logs/`.

<a id="en-privacy"></a>
## Privacy

- Call information, device name, online reports, and alerts are sent only to the server you configured (the Base URL).
- The app collects no analytics or advertising data and only uses the release feed for update checks.
- The app lock is not imported during initial setup.

</div>
