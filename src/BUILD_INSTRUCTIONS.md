# SKRIPZO (`com.minesaf.in`) — v2.27.0 Build Guide

## 1. Android APK & Play Store AAB Generation
- **Application ID / Package Name:** `com.minesaf.in`
- **Version:** `2.27.0` (`versionCode = 49`)
- **Latest Downloadable Artifacts in `src/`:** `src/SKRIPZO-v2.27.0.apk`, `src/SKRIPZO-v2.27.0.aab`, and `src/SKRIPZO-Admin-Panel-v2.27.0.html` (canonical copy at `src/admin-panel/index.html`)
- **SEO & Script Engine:** VoxIQ (Audio/Video up to 1 GB) + Mic + Write Script + RankIQ, HookIQ, CutIQ & ScanIQ (Title, Description, Keywords, Hashtags; 1–50/day Hashtag Slider) with Mint Breeze • Light default theme and non-blocking startup.
- **Database & Auth:** Firebase Firestore + Google Sign-In via Jetpack Credential Manager.
- **In-App Payments & Orders:** 100% in-app Razorpay Checkout SDK (`RazorpayCheckoutBridge`) wired into both App Subscriptions (`PlansScreen`) and Pro Channel Review Orders, with Promo Code Engine (`promo_codes`), native PDF Invoices (`OrderInvoicePdfGenerator`), AI + Human Hybrid text-only Support Chat, Verified Reviews, and high-priority heads-up order notifications.

### Standard Clean Build Commands
- **Unit & Robolectric Tests:**
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Debug APK (for USB install):**
  ```bash
  gradle :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/app-debug.apk`
- **Debug AAB:**
  ```bash
  gradle :app:bundleDebug
  ```
  Output: `app/build/outputs/bundle/debug/app-debug.aab`
- **Release APK & AAB:**
  ```bash
  gradle :app:assembleRelease :app:bundleRelease
  ```

## 2. Razorpay Orders & Verification Backend (`src/backend/`)
Deploy `src/backend/` to Cloud Run, Firebase Cloud Functions v2, Render, or Railway using Node.js 20 (see `src/backend/README.md`).
- Reads `admin_secrets/razorpay` (`keyId`, `keySecret`, `webhookSecret`, `enabled`) dynamically from Firestore (`ai-studio-android-minesafa-85ea945e-56c9-46a3-bfd1-309b1f02e108`).
- Provides `GET /api/health`, `POST /api/payments/create-order`, `POST /api/payments/verify`, and `POST /api/payments/webhook`.
- Paste your deployed HTTPS base URL in the Admin Panel under **Payments -> Razorpay Gateway -> Orders Backend Base URL** (syncs to `app_config/api_providers.backendBaseUrl`).

## 3. Master Admin Panel (`src/admin-panel/index.html` & `minesaf-admin-panel.html`)
Host `src/admin-panel/index.html` via Firebase Hosting or any HTTPS static host.
- Sign in using Firebase Email/Password (`meetfreeblog@gmail.com`) or Google Sign-In; first-time Email/Password admin accounts can click **"First Time? Create / Initialize Admin Email Login"** on the login card.
- Open **Payments -> Razorpay Gateway** to enter your Razorpay Key ID (`rzp_test_...` / `rzp_live_...`), Key Secret, and Orders Backend URL, click **Verify Key & Test Gateway**, and click **Save & Connect Razorpay Gateway Live** so the Android app activates in-app checkout immediately.
