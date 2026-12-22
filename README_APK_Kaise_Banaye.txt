========================================================================
  PRINCE COMPUTER - BANSAWALI MOBILE SCANNER & AFFIDAVIT APP (v12.3)
  Android APK Build Guide (2 Aasaan Tareeke)
========================================================================

IS PROJECT MEIN KYA-KYA HAI:
- Poora mobile-first Android interface (Bottom Navigation: Scan AI, Vivaran, Bansawali, Preview/Print)
- Direct Rear Camera capture button
- Built-in Document Scanner Filter Cleaner (Magic Scan white-bg shadow removal, B&W Crystal, Gray Clean, Color Boost, Rotate, Touch Crop)
- Cleaned scan se seedha Gemini AI Bansawali auto-fill + automatic Preview
- Native Android Print/PDF (A4) + Direct Word (.docx) & Clean Scan Save/Share
- Slash left officer (Karyapalak Dandadhikari/Notary Public, Hathua) + Point 4 show/hide toggle + 3 office types dropdown
- Prince Computer ka apna custom App Icon

------------------------------------------------------------------------
TAREEKA 1: BINA ANDROID STUDIO KE FREE .APK BANAYEIN (2 MINUTE — GITHUB)
------------------------------------------------------------------------
Agar aapke PC par Android Studio install nahi hai, to yeh sabse aasaan hai:

1. github.com par free account banayein ya login karein.
2. Naya Repository banayein (naam rakhein: prince-bansawali-apk).
3. Is ZIP ko Extract karke iske andar ki saari files aur folders
   (app, .github, build.gradle, settings.gradle, gradle.properties)
   upload karke Commit kar dein.
4. Upar "Actions" tab par click karein -> "Build Prince Bansawali APK"
   workflow apne aap chal jayega (ya "Run workflow" dabayein).
5. ~2 minute baad green tick aane par uspe click karein -> neeche
   Artifacts mein "Prince_Computer_Bansawali_v12.3_APK" download karein!
6. Us .apk ko apne Android mobile par bhej kar install kar lein.

------------------------------------------------------------------------
TAREEKA 2: ANDROID STUDIO SE APNE PC PAR .APK BANAYEIN
------------------------------------------------------------------------
1. PC mein Android Studio kholein -> "Open" par click karein aur
   is extracted folder ko select karein.
2. Gradle sync poora hone dein (1-2 minute).
3. Upar menu mein: Build -> Build Bundle(s) / APK(s) -> Build APK(s).
4. Taiyar APK yahan milega:
   app\build\outputs\apk\debug\app-debug.apk
   (ya release build: app\build\outputs\apk\release\app-release.apk)
5. Ise mobile mein transfer karke install karein!
