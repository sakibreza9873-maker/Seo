# SKRIPZO Server-Side Security, Play Integrity & Proxy Guide

Client-side checks (`AppIntegrityGuard`, UI lock screens, R8 shrinking) raise the bar against casual tampering and repackaged APKs, **but never replace server-side authorization**. Keep every secret and entitlement decision behind your server boundary.

## 1. Secrets That MUST Stay Server-Side (Never in APK / GitHub)
- **Razorpay Key Secret & Webhook Secret**: Keep strictly inside Cloud Functions / Cloudflare Worker environment secrets. Verify every payment signature (`HMAC-SHA256(order_id + "|" + payment_id, key_secret)`) before marking orders `PAID` or activating plans.
- **Google Play Developer API Service Account**: Use server-side `purchases.subscriptionsv2.get` / `purchases.products.get` to verify purchase tokens before granting Pro status or Channel Review access.
- **Transcript / External Media API Keys**: Route `app_config/transcript_api` requests through a thin Cloudflare Worker / Cloud Function proxy that checks the caller's Firebase ID Token + App Check token + active subscription tier (`app_config/tools_access`) before forwarding to the upstream provider.

## 2. Google Cloud Console Key Restrictions (`google-services.json`)
In **Google Cloud Console → APIs & Services → Credentials → Android Key**:
1. Set Application Restriction to **Android apps**.
2. Add package name **`com.minesaf.in`**.
3. Add **both** SHA-1 and SHA-256 fingerprints:
   - Your **Upload Keystore** fingerprint (`keytool -list -v -keystore my-upload-key.jks`)
   - Your **Google Play App Signing** fingerprint (Play Console → Test & release → App integrity → App signing)
4. Also paste the uppercase hex SHA-256 values (no colons) into `app/build.gradle.kts`:
   - `buildConfigField("String", "UPLOAD_CERT_SHA256", "\"...\"")`
   - `buildConfigField("String", "PLAY_SIGNING_CERT_SHA256", "\"...\"")`

## 3. Firebase App Check & Play Integrity API
1. In **Firebase Console → App Check → Apps**, register **`com.minesaf.in`** with **Play Integrity**.
2. In **Google Play Console → App Integrity**, enable Play Integrity API linked to the same Cloud project.
3. Enforce App Check on **Cloud Firestore**, **Firebase AI Logic**, and your callable **Cloud Functions**.
4. For sensitive actions (payment verification, Pro-only cloud endpoints, withdrawal requests), decode the Play Integrity token server-side and assert:
   - `appRecognitionVerdict == "PLAY_RECOGNIZED"`
   - `requestDetails.requestPackageName == "com.minesaf.in"`
   - `deviceRecognitionVerdict` includes `"MEETS_DEVICE_INTEGRITY"`

## 4. Server-Side Entitlement Guard for `app_config/tools_access`
When any cloud endpoint receives a request for a feature ID (`seo_audio_upload`, `seo_video_upload`, `seo_mic_input`, `seo_paste_link`, `seo_generate_pack`, etc.):
1. Read `app_config/tools_access` on the server.
2. Reject immediately with HTTP `503` if the feature mode is `"disabled"`.
3. If `"pro_only"`, verify `users/{uid}.isSubscribed === true` and `subscriptionExpiresAt.toMillis() > Date.now()` using the Admin SDK before executing any paid model or transcript API call.
