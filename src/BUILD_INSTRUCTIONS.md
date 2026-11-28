# Minesaf AI (`com.minesaf.in`) — Classic v2.0.0 Build Guide

## 1. Android APK & Play Store AAB Generation
- **Application ID / Package Name:** `com.minesaf.in`
- **Version:** `2.0.0` (`versionCode = 20`)
- **Archive Base Name:** `Minesaf-AI`
- **Metadata Generation:** 100% on-device local SEO engine for **MSR SEO**, **MSR HOOK**, **MSR Shorts**, and **MSR Verify** (no external text API key required).
- **Database & Auth:** Firebase Firestore + Google Sign-In via Jetpack Credential Manager + Device Guard (1 Email = 1 Device).
- **Payments & Subscriptions:** Completely removed — all creator workflows run on the built-in daily quota with automatic 12:00 AM reset.

### Standard Clean Build Commands
- **Debug APK (for USB install):**
  ```bash
  gradle :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/Minesaf-AI-debug.apk`
- **Release APK:**
  ```bash
  gradle :app:assembleRelease
  ```
- **Google Play Store Release App Bundle:**
  ```bash
  gradle :app:bundleRelease
  ```

## 2. Master Admin Panel (`src/admin-panel/`)
Host `src/admin-panel/` via Firebase Hosting or any HTTPS static host to manage creator accounts, Device Unbind requests, live enable/disable toggles for **MSR SEO**, **MSR HOOK**, **MSR Shorts**, and **MSR Verify**, Paste Link lock controls, promo banners, and CMS pages.
