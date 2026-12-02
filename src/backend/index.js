/**
 * Minesaf AI (com.minesaf.in) — Razorpay Orders & Payment Verification Server
 *
 * Reads Razorpay Key ID, Key Secret & Webhook Secret dynamically from Firestore:
 *   Project: gen-lang-client-0736506839
 *   Database: ai-studio-android-minesafa-85ea945e-56c9-46a3-bfd1-309b1f02e108
 *   Secrets Doc: admin_secrets/razorpay
 *   Plans Doc: app_config/plans
 *
 * Deploy anywhere:
 *   - Google Cloud Run / Render / Railway / VPS: `npm start`
 *   - Firebase Cloud Functions v2: deploy `exports.api`
 */

const crypto = require("crypto");
const express = require("express");
const cors = require("cors");
const admin = require("firebase-admin");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");

const PROJECT_ID = process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0736506839";
const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-minesafa-85ea945e-56c9-46a3-bfd1-309b1f02e108";

if (!admin.apps.length) {
  admin.initializeApp({ projectId: PROJECT_ID });
}

const db = getFirestore(admin.app(), DATABASE_ID);
const auth = admin.auth();

const app = express();
app.use(cors({ origin: true }));

// Preserve rawBody for Razorpay webhook HMAC verification
app.use(
  express.json({
    limit: "10mb",
    verify: (req, _res, buf) => {
      req.rawBody = buf.toString("utf8");
    },
  })
);

function maskKeyId(keyId = "") {
  const clean = String(keyId).trim();
  if (clean.length <= 12) return clean ? "****" : "";
  return `${clean.slice(0, 10)}****${clean.slice(-4)}`;
}

async function loadRazorpayConfig() {
  const [secretSnap, plansSnap] = await Promise.all([
    db.collection("admin_secrets").doc("razorpay").get(),
    db.collection("app_config").doc("plans").get(),
  ]);

  const secretData = secretSnap.exists ? secretSnap.data() || {} : {};
  const plansPayload = (plansSnap.exists ? plansSnap.data()?.payload : null) || {};

  const keyId = String(
    process.env.RAZORPAY_KEY_ID ||
      secretData.keyId ||
      plansPayload.razorpayKeyId ||
      ""
  ).trim();
  const keySecret = String(
    process.env.RAZORPAY_KEY_SECRET || secretData.keySecret || ""
  ).trim();
  const webhookSecret = String(
    process.env.RAZORPAY_WEBHOOK_SECRET || secretData.webhookSecret || ""
  ).trim();
  const mode = String(
    secretData.mode ||
      plansPayload.razorpayMode ||
      (keyId.startsWith("rzp_live_") ? "live" : "test")
  ).toLowerCase();

  return {
    razorpayEnabled: plansPayload.razorpayEnabled !== false,
    mode: mode === "live" ? "live" : "test",
    keyId,
    keySecret,
    webhookSecret,
    gstEnabled: plansPayload.gstEnabled !== false,
    gstPercent: Math.max(0, Math.min(30, Number(plansPayload.gstPercent ?? 18))),
    plans: Array.isArray(plansPayload.plans) ? plansPayload.plans : [],
  };
}

function resolveAuthoritativePlan(plansConfig, planId, fallbackAmountInr = 0) {
  const defaults = {
    plan_15d: { id: "plan_15d", name: "15-Day Ad-Free Starter", durationDays: 15, priceInr: 99, dailyCredits: 20, enabled: true },
    plan_1m: { id: "plan_1m", name: "1-Month Ad-Free Creator", durationDays: 30, priceInr: 149, dailyCredits: 40, enabled: true },
    plan_3m: { id: "plan_3m", name: "3-Month Ad-Free Pro", durationDays: 90, priceInr: 299, dailyCredits: 80, enabled: true },
    plan_1y: { id: "plan_1y", name: "1-Year Ad-Free Studio", durationDays: 365, priceInr: 899, dailyCredits: 200, enabled: true },
  };
  const found =
    plansConfig.plans.find((p) => p && p.id === planId) || defaults[planId];
  if (!found || found.enabled === false) {
    return null;
  }
  const baseAmountInr = Math.max(1, Math.round(Number(found.priceInr || fallbackAmountInr || 1)));
  const effGst = plansConfig.gstEnabled ? plansConfig.gstPercent : 0;
  const gstAmountInr = Math.round((baseAmountInr * effGst) / 100);
  const totalInr = baseAmountInr + gstAmountInr;
  return {
    id: found.id,
    name: String(found.name || found.id),
    durationDays: Math.max(1, Math.round(Number(found.durationDays || 30))),
    dailyCredits: Math.max(3, Math.round(Number(found.dailyCredits || 40))),
    baseAmountInr,
    gstAmountInr,
    totalInr,
    amountPaise: totalInr * 100,
  };
}

async function verifyFirebaseAuth(req, res, next) {
  try {
    const header = String(req.headers.authorization || "");
    if (!header.startsWith("Bearer ")) {
      return res.status(401).json({ error: "Missing Firebase Authorization Bearer token." });
    }
    const idToken = header.slice(7).trim();
    const decoded = await auth.verifyIdToken(idToken);
    req.firebaseUser = decoded;
    return next();
  } catch (err) {
    return res.status(401).json({ error: "Invalid or expired Firebase session token." });
  }
}

function timingSafeHexEquals(a, b) {
  const bufA = Buffer.from(String(a || ""), "utf8");
  const bufB = Buffer.from(String(b || ""), "utf8");
  if (bufA.length === 0 || bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

app.get(["/", "/api/health"], async (_req, res) => {
  try {
    const cfg = await loadRazorpayConfig();
    return res.json({
      ok: true,
      service: "minesaf-ai-razorpay-backend",
      projectId: PROJECT_ID,
      databaseId: DATABASE_ID,
      razorpayEnabled: cfg.razorpayEnabled,
      mode: cfg.mode,
      hasKeyId: Boolean(cfg.keyId),
      keyIdMasked: maskKeyId(cfg.keyId),
      hasKeySecret: Boolean(cfg.keySecret),
      hasWebhookSecret: Boolean(cfg.webhookSecret),
      readyForOrders: Boolean(cfg.razorpayEnabled && cfg.keyId && cfg.keySecret),
    });
  } catch (err) {
    return res.status(500).json({ ok: false, error: err.message });
  }
});

app.post("/api/payments/create-order", verifyFirebaseAuth, async (req, res) => {
  try {
    const { planId, subscriptionId } = req.body || {};
    if (!planId || typeof planId !== "string") {
      return res.status(400).json({ error: "Missing planId." });
    }
    const cfg = await loadRazorpayConfig();
    if (!cfg.razorpayEnabled) {
      return res.status(403).json({ error: "Razorpay checkout is currently paused by Admin." });
    }
    if (!cfg.keyId || !cfg.keySecret) {
      return res.status(503).json({
        error: "Razorpay Key ID and Key Secret are not configured yet in the Admin Panel Vault.",
      });
    }
    if (cfg.mode === "live" && !cfg.keyId.startsWith("rzp_live_")) {
      return res.status(400).json({
        error: "Razorpay is set to LIVE mode, but Key ID does not start with rzp_live_.",
      });
    }

    const plan = resolveAuthoritativePlan(cfg, planId);
    if (!plan) {
      return res.status(404).json({ error: "Selected subscription plan is disabled or unavailable." });
    }

    const uid = req.firebaseUser.uid;
    const cleanSubId = String(subscriptionId || `MSUB-${Date.now()}`).trim().slice(0, 40);
    const basicAuth = Buffer.from(`${cfg.keyId}:${cfg.keySecret}`).toString("base64");

    const rzpResponse = await fetch("https://api.razorpay.com/v1/orders", {
      method: "POST",
      headers: {
        Authorization: `Basic ${basicAuth}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: plan.amountPaise,
        currency: "INR",
        receipt: cleanSubId,
        payment_capture: 1,
        notes: {
          subscription_id: cleanSubId,
          plan_id: plan.id,
          plan_name: plan.name,
          user_id: uid,
          user_email: req.firebaseUser.email || "",
        },
      }),
    });

    const rzpBody = await rzpResponse.json().catch(() => ({}));
    if (!rzpResponse.ok || !rzpBody.id) {
      const rzpErr =
        rzpBody?.error?.description ||
        rzpBody?.error?.code ||
        `Razorpay Orders API returned HTTP ${rzpResponse.status}`;
      return res.status(400).json({ error: `Razorpay rejected order creation: ${rzpErr}` });
    }

    const payDocId = `payrec_${cleanSubId.toLowerCase().replace(/[^a-z0-9_-]/g, "_")}`;
    const userSnap = await db.collection("users").doc(uid).get();
    const userProfile = userSnap.exists ? userSnap.data() || {} : {};
    const expMs = userProfile.planExpiresAt?.toMillis?.() || 0;
    const isQueued = Boolean(userProfile.planId && userProfile.planId !== "free" && expMs > Date.now());
    const userName = [userProfile.firstName, userProfile.lastName].filter(Boolean).join(" ") || req.firebaseUser.name || "Creator";

    await db.collection("payment_records").doc(payDocId).set(
      {
        subscriptionId: cleanSubId,
        paymentId: "",
        orderId: rzpBody.id,
        userId: uid,
        userName: String(userName).slice(0, 80),
        userEmail: String(userProfile.email || req.firebaseUser.email || "").slice(0, 120),
        planId: plan.id,
        planName: plan.name.slice(0, 80),
        durationDays: plan.durationDays,
        baseAmountInr: plan.baseAmountInr,
        gstAmountInr: plan.gstAmountInr,
        amountInr: plan.totalInr,
        creditsGranted: plan.dailyCredits,
        mode: cfg.mode,
        status: "initiated",
        queued: isQueued,
        signature: "",
        verificationMethod: "razorpay_sdk",
        adminNote: `Order ${rzpBody.id} created via server`,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return res.json({
      ok: true,
      orderId: rzpBody.id,
      keyId: cfg.keyId,
      mode: cfg.mode,
      subscriptionId: cleanSubId,
      paymentRecordDocId: payDocId,
      planId: plan.id,
      planName: plan.name,
      baseAmountInr: plan.baseAmountInr,
      gstAmountInr: plan.gstAmountInr,
      amountInr: plan.totalInr,
      amountPaise: plan.amountPaise,
      currency: "INR",
    });
  } catch (err) {
    return res.status(500).json({ error: err.message || "Order creation failed." });
  }
});

app.post("/api/payments/verify", verifyFirebaseAuth, async (req, res) => {
  try {
    const { paymentId, orderId, signature, subscriptionId } = req.body || {};
    if (!paymentId) {
      return res.status(400).json({ verified: false, error: "Missing paymentId." });
    }
    const cfg = await loadRazorpayConfig();
    if (!cfg.keyId || !cfg.keySecret) {
      return res.status(503).json({ verified: false, error: "Razorpay server credentials not configured." });
    }

    if (orderId && signature) {
      const expected = crypto
        .createHmac("sha256", cfg.keySecret)
        .update(`${orderId}|${paymentId}`)
        .digest("hex");
      if (!timingSafeHexEquals(expected, signature)) {
        return res.status(400).json({
          verified: false,
          error: "Razorpay signature verification failed. Please contact support if amount was debited.",
        });
      }
    } else {
      // Fallback: verify directly with Razorpay Payments API if orderId wasn't attached
      const basicAuth = Buffer.from(`${cfg.keyId}:${cfg.keySecret}`).toString("base64");
      const payRes = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(paymentId)}`, {
        headers: { Authorization: `Basic ${basicAuth}` },
      });
      const payJson = await payRes.json().catch(() => ({}));
      if (!payRes.ok || !["captured", "authorized"].includes(String(payJson.status || "").toLowerCase())) {
        return res.status(400).json({
          verified: false,
          error: payJson?.error?.description || `Razorpay payment status is ${payJson.status || "unverified"}.`,
        });
      }
    }

    if (subscriptionId) {
      const payDocId = `payrec_${String(subscriptionId).toLowerCase().replace(/[^a-z0-9_-]/g, "_")}`;
      await db
        .collection("payment_records")
        .doc(payDocId)
        .set(
          {
            paymentId,
            orderId: orderId || "",
            signature: signature || "",
            status: "successful",
            verificationMethod: "server_hmac",
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
    }

    return res.json({ verified: true, paymentId, orderId: orderId || "" });
  } catch (err) {
    return res.status(500).json({ verified: false, error: err.message || "Verification failed." });
  }
});

app.post("/api/payments/webhook", async (req, res) => {
  try {
    const cfg = await loadRazorpayConfig();
    const sig = String(req.headers["x-razorpay-signature"] || "");
    if (cfg.webhookSecret) {
      const expected = crypto
        .createHmac("sha256", cfg.webhookSecret)
        .update(req.rawBody || JSON.stringify(req.body || {}))
        .digest("hex");
      if (!timingSafeHexEquals(expected, sig)) {
        return res.status(400).json({ ok: false, error: "Invalid webhook signature" });
      }
    }
    const event = req.body?.event;
    const payEntity = req.body?.payload?.payment?.entity;
    const subId = payEntity?.notes?.subscription_id;
    if (subId) {
      const payDocId = `payrec_${String(subId).toLowerCase().replace(/[^a-z0-9_-]/g, "_")}`;
      if (event === "payment.captured" || event === "order.paid") {
        await db.collection("payment_records").doc(payDocId).set(
          {
            paymentId: payEntity.id || "",
            orderId: payEntity.order_id || "",
            status: "successful",
            verificationMethod: "razorpay_webhook",
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      } else if (event === "payment.failed") {
        await db.collection("payment_records").doc(payDocId).set(
          {
            paymentId: payEntity.id || "",
            orderId: payEntity.order_id || "",
            status: "failed",
            adminNote: payEntity.error_description || "Webhook: payment failed",
            verificationMethod: "razorpay_webhook",
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      }
    }
    return res.json({ ok: true });
  } catch (err) {
    return res.status(500).json({ ok: false, error: err.message });
  }
});

if (require.main === module) {
  const port = Number(process.env.PORT || 8080);
  app.listen(port, () => {
    console.log(`Minesaf AI Razorpay Backend listening on port ${port}`);
  });
}

// Optional Firebase Cloud Functions v2 export
try {
  const { onRequest } = require("firebase-functions/v2/https");
  exports.api = onRequest({ region: "asia-south1", cors: true }, app);
} catch (_ignored) {
  exports.app = app;
}
