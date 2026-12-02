# Minesaf AI — Razorpay Orders & Verification Backend

This backend connects securely to Firebase project `gen-lang-client-0736506839` (database `ai-studio-android-minesafa-85ea945e-56c9-46a3-bfd1-309b1f02e108`), reads your **Razorpay Key ID & Key Secret** live from `admin_secrets/razorpay` saved in the Admin Panel, and handles:

1. `POST /api/payments/create-order` — Verifies user Firebase ID Token, computes authoritative base + GST plan price from `app_config/plans`, creates a real Razorpay Order (`order_...`) via `https://api.razorpay.com/v1/orders`, and logs it in `payment_records`.
2. `POST /api/payments/verify` — Verifies Razorpay HMAC SHA-256 signature (`orderId|paymentId`) using `keySecret`.
3. `POST /api/payments/webhook` — Handles `payment.captured`, `order.paid`, and `payment.failed` Razorpay webhooks.
4. `GET /api/health` — Live connection status check (also called from the Admin Panel **Verify Key & Test Gateway** button).

## Quick Deploy Options

### Option A: Google Cloud Run (Recommended)
```bash
cd src/backend
gcloud run deploy minesaf-razorpay-api \
  --source . \
  --project gen-lang-client-0736506839 \
  --region asia-south1 \
  --allow-unauthenticated
```

### Option B: Local Test / VPS
```bash
cd src/backend
npm install
npm start
```

After deploying, paste the HTTPS URL (for example `https://minesaf-razorpay-api-xxxxx-el.a.run.app`) into the Admin Panel under **Subscriptions -> Razorpay Gateway Connection -> Backend Orders Server URL** and click **Save & Connect Razorpay Gateway Live**.
