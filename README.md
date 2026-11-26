# סורק סוללה (BatteryScan)

אפליקציית אנדרואיד (Kotlin + Compose) שסורקת את הטלפון כמה ימים ומגלה מה זולל סוללה.

## איך זה עובד
- כל ~15 דקות (WorkManager) קוראת את נתוני הסוללה האמיתיים של המערכת דרך `dumpsys batterystats` (צריכה בפועל ב-mAh לכל אפליקציה ולכל רכיב: מסך, רדיו, Wi-Fi ועוד).
- שומרת צילומים ב-Room, ומחשבת הפרשים בין דגימות. המערכת מאפסת את הנתונים בכל טעינה, והאפליקציה מזהה איפוס וממשיכה לסכום.
- הדוח מציג דירוג לפי צריכה, אחוז מהסך, ופירוט יומי לכל אפליקציה.

## הרשאה חד-פעמית

**אפשרות א׳ – בלי מחשב, עם [Shizuku](https://shizuku.rikka.app/):** מתקינים ומפעילים את Shizuku, פותחים את האפליקציה ולוחצים "אשר והענק הרשאות". אחרי ההענקה האיסוף ממשיך גם כש-Shizuku לא פעיל.

**אפשרות ב׳ – עם מחשב (ADB):**
```
adb shell pm grant com.menipdf.batteryscan android.permission.DUMP
adb shell pm grant com.menipdf.batteryscan android.permission.BATTERY_STATS
adb shell pm grant com.menipdf.batteryscan android.permission.PACKAGE_USAGE_STATS
```

## בנייה
GitHub Actions בונה APK בכל push ל-`main` ומפרסם אותו ב-Releases.

קישור ישיר לגרסה האחרונה:
https://github.com/menipdf-svg/battery-device-/releases/latest/download/BatteryScan.apk
