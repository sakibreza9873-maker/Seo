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
  const [secretSnap, plansSnap, taxOverrideSnap, dedicatedPlansSnap] = await Promise.all([
    db.collection("admin_secrets").doc("razorpay").get(),
    db.collection("app_config").doc("plans").get(),
    db.collection("subscription_config").doc("tax_settings").get().catch(() => null),
    db.collection("subscription_plans").get().catch(() => null),
  ]);

  const secretData = secretSnap.exists ? secretSnap.data() || {} : {};
  const plansPayload = (plansSnap.exists ? plansSnap.data()?.payload : null) || {};
  const taxOverride = taxOverrideSnap?.exists ? taxOverrideSnap.data() || {} : {};
  const dedicatedPlans = dedicatedPlansSnap && !dedicatedPlansSnap.empty
    ? dedicatedPlansSnap.docs.map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => Number(a.sortOrder ?? 99) - Number(b.sortOrder ?? 99))
    : [];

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

  const gstEnabled =
    typeof taxOverride.gstEnabled === "boolean"
      ? taxOverride.gstEnabled
      : Boolean(plansPayload.gstEnabled);
  const gstPercent = Math.max(
    0,
    Math.min(30, Number(taxOverride.gstPercent ?? plansPayload.gstPercent ?? (gstEnabled ? 18 : 0)))
  );
  const gstOffLabel = String(
    taxOverride.gstOffLabel || plansPayload.gstOffLabel || "GST FREE — Special Gift From SKRIPZO!"
  ).trim();

  return {
    razorpayEnabled: plansPayload.razorpayEnabled !== false,
    mode: mode === "live" ? "live" : "test",
    keyId,
    keySecret,
    webhookSecret,
    gstEnabled,
    gstPercent,
    gstOffLabel,
    plans: dedicatedPlans.length > 0
      ? dedicatedPlans
      : (Array.isArray(plansPayload.plans) ? plansPayload.plans : []),
  };
}

function resolveAuthoritativePlan(plansConfig, planId, fallbackAmountInr = 0) {
  const defaults = {
    plan_15d: { id: "plan_15d", name: "15-Day Ad-Free Starter", durationDays: 15, priceInr: 49, dailyCredits: 20, aiCredits: 150, enabled: true },
    plan_1m: { id: "plan_1m", name: "1-Month Ad-Free Creator", durationDays: 30, priceInr: 149, dailyCredits: 40, aiCredits: 400, enabled: true },
    plan_3m: { id: "plan_3m", name: "3-Month Ad-Free Pro", durationDays: 90, priceInr: 299, dailyCredits: 80, aiCredits: 1500, enabled: true },
    plan_1y: { id: "plan_1y", name: "1-Year Ad-Free Studio", durationDays: 365, priceInr: 899, dailyCredits: 200, aiCredits: 8000, enabled: true },
  };
  const found =
    plansConfig.plans.find((p) => p && p.id === planId) || defaults[planId];
  if (!found || found.enabled === false || found.active === false) {
    return null;
  }
  const baseAmountInr = Math.max(1, Math.round(Number(found.priceInr || found.basePrice || fallbackAmountInr || 1)));
  const effGst = plansConfig.gstEnabled ? plansConfig.gstPercent : 0;
  const gstAmountInr = Math.round((baseAmountInr * effGst) / 100);
  const totalInr = baseAmountInr + gstAmountInr;
  const durationDays = Math.max(1, Math.round(Number(found.durationDays || 30)));
  const dailyCredits = Math.max(3, Math.round(Number(found.dailyCredits || 40)));
  const aiCredits = Math.max(dailyCredits, Math.round(Number(found.aiCredits || dailyCredits * durationDays)));
  return {
    id: found.id,
    name: String(found.name || found.id),
    durationDays,
    dailyCredits,
    aiCredits,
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
        gstEnabled: cfg.gstEnabled,
        gstPercent: cfg.gstEnabled ? cfg.gstPercent : 0,
        gstOffLabel: cfg.gstOffLabel,
        gstAmountInr: plan.gstAmountInr,
        amountInr: plan.totalInr,
        creditsGranted: plan.dailyCredits,
        aiCreditsGranted: plan.aiCredits,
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
      const payRef = db.collection("payment_records").doc(payDocId);
      const paySnap = await payRef.get().catch(() => null);
      const payData = paySnap?.exists ? paySnap.data() || {} : {};
      await payRef.set(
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
      if (payData.userId && payData.durationDays) {
        const expMs = Date.now() + Math.max(1, Number(payData.durationDays)) * 24 * 60 * 60 * 1000;
        const grantedAiCredits = Math.max(0, Number(payData.aiCreditsGranted || payData.creditsGranted || 0));
        await db.collection("users").doc(String(payData.userId)).set(
          {
            isSubscribed: true,
            planName: String(payData.planName || "SKRIPZO Pro"),
            subscriptionStatus: "active",
            subscriptionExpiresAt: Timestamp.fromMillis(expMs),
            ...(grantedAiCredits > 0 ? { aiCreditsRemaining: FieldValue.increment(grantedAiCredits) } : {}),
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      }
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

// ============================================================================
// Lightweight YouTube Transcript & Metadata Extraction (~15-20% Server-Side)
// Zero Paid APIs • 15-Min In-Memory Cache • Rate-Limit & Timeout/Retry Guard
// ============================================================================

const TRANSCRIPT_CACHE_TTL_MS = 15 * 60 * 1000; // 15 minutes
const TRANSCRIPT_CACHE_MAX = 200;
const transcriptCache = new Map(); // key: `${videoId}:${trackId || "default"}`

const RATE_LIMIT_WINDOW_MS = 60 * 1000; // 1 minute window
const RATE_LIMIT_MAX_REQ = 25; // 25 requests/min per IP/user within free-tier
const rateLimitBuckets = new Map();

function checkRateLimit(key) {
  const now = Date.now();
  const bucket = rateLimitBuckets.get(key) || { count: 0, resetAt: now + RATE_LIMIT_WINDOW_MS };
  if (now > bucket.resetAt) {
    bucket.count = 0;
    bucket.resetAt = now + RATE_LIMIT_WINDOW_MS;
  }
  bucket.count += 1;
  rateLimitBuckets.set(key, bucket);
  return bucket.count <= RATE_LIMIT_MAX_REQ;
}

function getCachedTranscript(cacheKey) {
  const entry = transcriptCache.get(cacheKey);
  if (!entry) return null;
  if (Date.now() > entry.expiresAt) {
    transcriptCache.delete(cacheKey);
    return null;
  }
  return entry.data;
}

function setCachedTranscript(cacheKey, data) {
  if (transcriptCache.size >= TRANSCRIPT_CACHE_MAX) {
    const oldestKey = transcriptCache.keys().next().value;
    if (oldestKey) transcriptCache.delete(oldestKey);
  }
  transcriptCache.set(cacheKey, {
    data,
    expiresAt: Date.now() + TRANSCRIPT_CACHE_TTL_MS,
  });
}

function extractYouTubeVideoIdServer(rawUrl = "") {
  const input = String(rawUrl || "").trim();
  if (/^[a-zA-Z0-9_-]{11}$/.test(input)) return input;
  const patterns = [
    /(?:youtube\.com\/watch\?[^#\s]*[?&]v=|youtu\.be\/|youtube\.com\/shorts\/|youtube\.com\/embed\/|youtube\.com\/live\/|youtube\.com\/v\/|youtube-nocookie\.com\/embed\/)([a-zA-Z0-9_-]{11})/i,
    /[?&]v=([a-zA-Z0-9_-]{11})/i,
  ];
  for (const rx of patterns) {
    const m = input.match(rx);
    if (m && m[1]) return m[1];
  }
  return null;
}

function decodeHtmlEntitiesServer(raw = "") {
  return String(raw || "")
    .replace(/&amp;/gi, "&")
    .replace(/&#39;|&apos;/gi, "'")
    .replace(/&quot;/gi, '"')
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&nbsp;/gi, " ")
    .replace(/&#x([0-9a-fA-F]+);/g, (_m, hex) => String.fromCodePoint(parseInt(hex, 16)))
    .replace(/&#(\d+);/g, (_m, dec) => String.fromCodePoint(parseInt(dec, 10)))
    .replace(/<[^>]+>/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function formatTimestampServer(secondsFloat = 0) {
  const totalSec = Math.max(0, Math.floor(Number(secondsFloat) || 0));
  const hrs = Math.floor(totalSec / 3600);
  const mins = Math.floor((totalSec % 3600) / 60);
  const secs = totalSec % 60;
  const pad = (n) => String(n).padStart(2, "0");
  return hrs > 0 ? `[${pad(hrs)}:${pad(mins)}:${pad(secs)}]` : `[${pad(mins)}:${pad(secs)}]`;
}

async function fetchWithTimeoutAndRetry(url, options = {}, timeoutMs = 10000, retries = 2) {
  let lastErr = null;
  for (let attempt = 0; attempt <= retries; attempt++) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const res = await fetch(url, { ...options, signal: controller.signal });
      clearTimeout(timer);
      if (res.ok || (res.status >= 400 && res.status < 500 && res.status !== 429)) {
        return res;
      }
      lastErr = new Error(`HTTP ${res.status}`);
    } catch (err) {
      clearTimeout(timer);
      lastErr = err;
    }
    if (attempt < retries) {
      await new Promise((r) => setTimeout(r, 600 * (attempt + 1)));
    }
  }
  throw lastErr || new Error("Network request timed out.");
}

function extractCaptionTracksFromHtmlServer(html = "") {
  const marker = '"captionTracks":';
  const idx = html.indexOf(marker);
  if (idx === -1) return [];
  const startBracket = html.indexOf("[", idx + marker.length);
  if (startBracket === -1) return [];
  let depth = 0;
  let inString = false;
  let escaped = false;
  let endBracket = -1;
  for (let i = startBracket; i < Math.min(html.length, startBracket + 45000); i++) {
    const ch = html[i];
    if (escaped) {
      escaped = false;
      continue;
    }
    if (ch === "\\") {
      escaped = true;
      continue;
    }
    if (ch === '"') {
      inString = !inString;
      continue;
    }
    if (!inString) {
      if (ch === "[") depth++;
      else if (ch === "]") {
        depth--;
        if (depth === 0) {
          endBracket = i;
          break;
        }
      }
    }
  }
  if (endBracket === -1) return [];
  try {
    const rawArr = JSON.parse(html.slice(startBracket, endBracket + 1));
    if (!Array.isArray(rawArr)) return [];
    return rawArr
      .map((t, index) => {
        const baseUrl = String(t?.baseUrl || "")
          .replace(/\\u0026/g, "&")
          .replace(/\\\//g, "/");
        const languageCode = String(t?.languageCode || "en").trim();
        const vssId = String(t?.vssId || "").trim();
        const kind = String(t?.kind || "").trim().toLowerCase();
        const isAutoGenerated = kind === "asr" || vssId.startsWith("a.");
        const rawName =
          t?.name?.simpleText ||
          (Array.isArray(t?.name?.runs) ? t.name.runs.map((r) => r.text).join("") : "") ||
          languageCode.toUpperCase();
        const cleanName = String(rawName).replace(/\s*\(auto-generated\)\s*/i, "").trim() || languageCode;
        return {
          trackId: vssId || `${languageCode}_${isAutoGenerated ? "auto" : "orig"}_${index}`,
          languageCode,
          languageName: cleanName,
          isAutoGenerated,
          kind: isAutoGenerated ? "asr" : "manual",
          baseUrl,
        };
      })
      .filter((t) => t.baseUrl.startsWith("https://"))
      .sort((a, b) => Number(a.isAutoGenerated) - Number(b.isAutoGenerated));
  } catch (_e) {
    return [];
  }
}

function parseAndCleanCaptionPayloadServer(rawBody = "") {
  const segments = [];
  const trimmed = String(rawBody || "").trim().replace(/^\uFEFF/, "");

  // 1. Support JSON3 format (`{"events": [...]}`)
  if (trimmed.startsWith("{")) {
    try {
      const json = JSON.parse(trimmed);
      const events = Array.isArray(json.events) ? json.events : [];
      for (const ev of events) {
        if (!ev) continue;
        let combined = "";
        if (Array.isArray(ev.segs)) {
          combined = ev.segs.map((s) => (s && s.utf8) || "").join("");
        } else if (ev.utf8) {
          combined = String(ev.utf8);
        }
        const text = decodeHtmlEntitiesServer(combined);
        if (!text) continue;
        const startSec = Math.max(0, Number(ev.tStartMs || 0) / 1000);
        const durSec = Math.max(0.5, Number(ev.dDurationMs || 2000) / 1000);
        segments.push({ startSec, durationSec: durSec, text });
      }
    } catch (_ignored) {}
  }

  // 2. Standard YouTube timedtext XML / srv1 / srv3 via linear tag scanner (avoids self-closing <p t="0" d="1000"/> regex corruption)
  if (segments.length === 0 && trimmed.includes("<")) {
    const len = trimmed.length;
    let idx = 0;
    while (idx < len) {
      const openLt = trimmed.indexOf("<", idx);
      if (openLt === -1 || openLt + 2 >= len) break;
      const afterLt = openLt + 1;
      let tagName = "";
      let attrStart = -1;
      if (
        trimmed.slice(afterLt, afterLt + 4).toLowerCase() === "text" &&
        ( /\s/.test(trimmed[afterLt + 4] || "") || trimmed[afterLt + 4] === ">" )
      ) {
        tagName = "text";
        attrStart = afterLt + 4;
      } else if (
        (trimmed[afterLt] === "p" || trimmed[afterLt] === "P") &&
        ( /\s/.test(trimmed[afterLt + 1] || "") || trimmed[afterLt + 1] === ">" )
      ) {
        tagName = "p";
        attrStart = afterLt + 1;
      } else {
        idx = afterLt;
        continue;
      }
      const closeGt = trimmed.indexOf(">", attrStart);
      if (closeGt === -1) break;
      if (trimmed[closeGt - 1] === "/") {
        idx = closeGt + 1;
        continue;
      }
      const attrs = trimmed.slice(attrStart, closeGt);
      const closeTag = `</${tagName}>`;
      const closeTagPos = trimmed.toLowerCase().indexOf(closeTag, closeGt + 1);
      if (closeTagPos === -1) {
        idx = closeGt + 1;
        continue;
      }
      const inner = trimmed.slice(closeGt + 1, closeTagPos);
      const text = decodeHtmlEntitiesServer(inner);
      if (text) {
        const startMatch = attrs.match(/\bstart=["']([0-9.]+)["']/i);
        const durMatch = attrs.match(/\bdur=["']([0-9.]+)["']/i);
        const tMsMatch = attrs.match(/\bt=["'](\d+)["']/i);
        const dMsMatch = attrs.match(/\bd=["'](\d+)["']/i);
        const startSec = startMatch
          ? parseFloat(startMatch[1])
          : tMsMatch
          ? parseInt(tMsMatch[1], 10) / 1000
          : 0;
        const durationSec = durMatch
          ? parseFloat(durMatch[1])
          : dMsMatch
          ? parseInt(dMsMatch[1], 10) / 1000
          : 2;
        segments.push({
          startSec: Number.isFinite(startSec) ? Math.max(0, startSec) : 0,
          durationSec: Number.isFinite(durationSec) ? Math.max(0.5, durationSec) : 2,
          text,
        });
      }
      idx = closeTagPos + closeTag.length;
    }
  }

  // 3. WebVTT format (`fmt=vtt`) line-by-line parser
  if (segments.length === 0 && trimmed.includes("-->")) {
    const parseVttTime = (rawTs) => {
      const clean = String(rawTs || "").trim().replace(",", ".");
      const parts = clean.split(":");
      if (parts.length === 3) {
        return (parseFloat(parts[0]) || 0) * 3600 + (parseFloat(parts[1]) || 0) * 60 + (parseFloat(parts[2]) || 0);
      }
      if (parts.length === 2) {
        return (parseFloat(parts[0]) || 0) * 60 + (parseFloat(parts[1]) || 0);
      }
      return 0;
    };
    const lines = trimmed.split(/\r?\n/);
    let i = 0;
    while (i < lines.length) {
      const line = lines[i].trim();
      const arrowIdx = line.indexOf("-->");
      if (arrowIdx !== -1) {
        const leftPart = line.slice(0, arrowIdx).trim().split(/\s+/).pop() || "";
        const rightPart = line.slice(arrowIdx + 3).trim().split(/\s+/)[0] || "";
        const startSec = parseVttTime(leftPart);
        const endSec = parseVttTime(rightPart);
        i++;
        const cueLines = [];
        while (i < lines.length) {
          const cl = lines[i];
          if (!cl.trim() || cl.includes("-->")) break;
          cueLines.push(cl.trim());
          i++;
        }
        if (cueLines.length > 0) {
          const text = decodeHtmlEntitiesServer(cueLines.join(" "));
          if (text) {
            segments.push({
              startSec: Math.max(0, startSec),
              durationSec: Math.max(0.5, endSec > startSec ? endSec - startSec : 2),
              text,
            });
          }
        }
      } else {
        i++;
      }
    }
  }

  // Exact chronological sort + time-windowed rolling duplicate deduplication (preserves [Music], ♪, and repeated choruses)
  segments.sort((a, b) => a.startSec - b.startSec);
  const cleaned = [];
  for (const seg of segments) {
    const norm = seg.text.trim();
    if (!norm) continue;
    const prev = cleaned[cleaned.length - 1];
    if (prev) {
      const timeDelta = Math.max(0, seg.startSec - prev.startSec);
      if (prev.text.toLowerCase() === norm.toLowerCase() && timeDelta <= 4.5) continue;
      if (norm.toLowerCase().startsWith(prev.text.toLowerCase()) && timeDelta <= 4.0) {
        const remainder = norm.slice(prev.text.length).trim();
        if (!remainder) continue;
        seg.text = remainder;
      }
    }
    cleaned.push({
      startSec: seg.startSec,
      durationSec: seg.durationSec,
      timestamp: formatTimestampServer(seg.startSec),
      text: seg.text,
    });
  }
  return cleaned;
}

const SERVER_CONSENT_COOKIE =
  "CONSENT=YES+cb.20210328-17-p0.en+FX+100; SOCS=CAISNQgDEitib3FfaWRlbnRpdHlmcm9udGVuZHVpc2VydmVyXzIwMjMwODI5LjA3X3AxGgJlbiACGgYIgJnPpwY";
const SERVER_CHROME_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

function extractGetTranscriptSegmentsServer(gtJson) {
  const rawSegments = [];
  function walk(node) {
    if (!node || typeof node !== "object") return;
    if (node.transcriptSegmentRenderer) {
      const r = node.transcriptSegmentRenderer;
      const startMs = Number(r.startMs || 0);
      const endMs = Number(r.endMs || startMs);
      let text = "";
      if (r.snippet && Array.isArray(r.snippet.runs)) {
        text = r.snippet.runs.map((x) => x.text || "").join("");
      } else if (r.snippet && r.snippet.simpleText) {
        text = r.snippet.simpleText;
      } else if (r.snippet?.elementsAttributedString?.content) {
        text = r.snippet.elementsAttributedString.content;
      }
      const cleaned = decodeHtmlEntitiesServer(text);
      if (cleaned) {
        const startSec = Math.max(0, startMs / 1000);
        const durationSec = Math.max(1, (endMs - startMs) / 1000);
        rawSegments.push({
          startSec,
          durationSec,
          timestamp: formatTimestampServer(startSec),
          text: cleaned,
        });
      }
      return;
    }
    if (Array.isArray(node)) {
      for (const item of node) walk(item);
    } else {
      for (const k of Object.keys(node)) walk(node[k]);
    }
  }
  walk(gtJson);
  return rawSegments.sort((a, b) => a.startSec - b.startSec);
}

app.post(["/api/extract/link", "/api/youtube/transcript"], async (req, res) => {
  try {
    const clientKey = req.headers["x-forwarded-for"] || req.ip || "anon";
    if (!checkRateLimit(String(clientKey))) {
      return res.status(429).json({
        ok: false,
        error: "Rate limit reached. Please wait a moment before extracting another link.",
      });
    }

    const { url, preferredTrackId, preferredLanguageCode } = req.body || {};
    const videoId = extractYouTubeVideoIdServer(url);
    if (!videoId) {
      return res.status(400).json({
        ok: false,
        error: "Invalid YouTube link. Please paste a valid YouTube watch, youtu.be, Shorts, embed, or live URL.",
      });
    }

    const cacheKey = `${videoId}:${preferredTrackId || preferredLanguageCode || "default"}`;
    const cached = getCachedTranscript(cacheKey);
    if (cached) {
      return res.json({ ...cached, cached: true });
    }

    const watchUrl = `https://www.youtube.com/watch?v=${videoId}&hl=en&bpctr=9999999999&has_verified=1`;
    let videoTitle = "";
    let creatorName = "";

    // 1. Concurrent oEmbed + InnerTube player mobile/web check (adaptive 2.8s timeout)
    const oembedPromise = fetchWithTimeoutAndRetry(
      `https://www.youtube.com/oembed?url=${encodeURIComponent(`https://www.youtube.com/watch?v=${videoId}`)}&format=json`,
      { headers: { "User-Agent": SERVER_CHROME_UA } },
      2500,
      0
    )
      .then((r) => (r.ok ? r.json() : {}))
      .catch(() => ({}));

    const innerTubeClients = [
      {
        client: {
          clientName: "WEB_EMBEDDED_PLAYER",
          clientVersion: "1.20241126.01.00",
          clientScreen: "EMBED",
          hl: "en",
        },
        thirdParty: { embedUrl: `https://www.youtube.com/embed/${videoId}` },
        referer: `https://www.youtube.com/embed/${videoId}`,
        ua: SERVER_CHROME_UA,
      },
      {
        client: {
          clientName: "TVHTML5",
          clientVersion: "7.20241126.00.00",
          clientScreen: "WATCH",
          hl: "en",
        },
        ua: "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
      },
      {
        client: {
          clientName: "IOS",
          clientVersion: "19.45.4",
          deviceMake: "Apple",
          deviceModel: "iPhone16,2",
          osName: "iPhone",
          osVersion: "17.5.1.21F90",
          hl: "en",
        },
        ua: "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)",
      },
      {
        client: {
          clientName: "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
          clientVersion: "2.0",
          clientScreen: "EMBED",
          hl: "en",
        },
        thirdParty: { embedUrl: `https://www.youtube.com/embed/${videoId}` },
        referer: `https://www.youtube.com/embed/${videoId}`,
        ua: "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
      },
      {
        client: {
          clientName: "ANDROID",
          clientVersion: "19.44.38",
          androidSdkVersion: 34,
          osName: "Android",
          osVersion: "14",
          hl: "en",
        },
        ua: "com.google.android.youtube/19.44.38 (Linux; U; Android 14) gzip",
      },
      {
        client: {
          clientName: "ANDROID_VR",
          clientVersion: "1.60.19",
          androidSdkVersion: 34,
          osName: "Android",
          osVersion: "14",
          deviceMake: "Oculus",
          deviceModel: "Quest 3",
          hl: "en",
        },
        ua: "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 14; en_US; Quest 3; Build/UP1A.231005.007.A1) gzip",
      },
      {
        client: {
          clientName: "MWEB",
          clientVersion: "2.20241126.01.00",
          hl: "en",
        },
        ua: "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
      },
    ];

    const playerPromises = innerTubeClients.map((cSpec) =>
      fetchWithTimeoutAndRetry(
        "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "User-Agent": cSpec.ua,
            Cookie: SERVER_CONSENT_COOKIE,
            Origin: "https://www.youtube.com",
            Referer: cSpec.referer || `https://www.youtube.com/watch?v=${videoId}`,
          },
          body: JSON.stringify({
            videoId,
            context: {
              client: cSpec.client,
              ...(cSpec.thirdParty ? { thirdParty: cSpec.thirdParty } : {}),
            },
            contentCheckOk: true,
            racyCheckOk: true,
          }),
        },
        2800,
        0
      )
        .then((r) => (r.ok ? r.text() : ""))
        .catch(() => "")
    );

    const [oembedJson, ...playerBodies] = await Promise.all([oembedPromise, ...playerPromises]);
    videoTitle = String(oembedJson.title || "").trim();
    creatorName = String(oembedJson.author_name || "").trim();

    const innerTubeTracks = [];
    for (const pText of playerBodies) {
      if (!pText) continue;
      const cTracks = extractCaptionTracksFromHtmlServer(pText);
      for (const ct of cTracks) {
        innerTubeTracks.push(ct);
      }
    }

    let htmlTracks = [];
    const defaultProtoParams = Buffer.concat([
      Buffer.from([0x0a, 2 + Buffer.byteLength(videoId), 0x0a, Buffer.byteLength(videoId)]),
      Buffer.from(videoId, "utf8"),
    ]).toString("base64");
    let getTranscriptParams = defaultProtoParams;
    let visitorData = null;

    if (innerTubeTracks.length === 0) {
      try {
        const pageRes = await fetchWithTimeoutAndRetry(
          watchUrl,
          {
            headers: {
              "User-Agent": SERVER_CHROME_UA,
              "Accept-Language": "en-US,en;q=0.9",
              Cookie: SERVER_CONSENT_COOKIE,
            },
          },
          3200,
          0
        );
        if (pageRes.ok) {
          const html = await pageRes.text();
          htmlTracks = extractCaptionTracksFromHtmlServer(html);
          const paramsMatch = html.match(/"getTranscriptEndpoint"\s*:\s*\{\s*"params"\s*:\s*"([^"]+)"/);
          if (paramsMatch) getTranscriptParams = paramsMatch[1];
          const visitorMatch = html.match(/"VISITOR_DATA"\s*:\s*"([^"]+)"|"visitorData"\s*:\s*"([^"]+)"/);
          visitorData = visitorMatch ? visitorMatch[1] || visitorMatch[2] : null;
        }
      } catch (_ignored) {}
    }

    // Engine 2 Direct Multi-Language timedtext Endpoint Probe
    const directProbeTracks = [];
    const probeLangs = [
      ["en", "English"],
      ["hi", "Hindi"],
      ["en-IN", "English (India)"],
      ["hi-IN", "Hindi (India)"],
      ["en-US", "English (US)"],
      ["en-GB", "English (UK)"],
    ];
    for (const [langCode, langName] of probeLangs) {
      directProbeTracks.push({
        trackId: `${langCode}_orig_direct`,
        languageCode: langCode,
        languageName: langName,
        isAutoGenerated: false,
        isTranslated: false,
        kind: "standard",
        baseUrl: `https://www.youtube.com/api/timedtext?v=${encodeURIComponent(videoId)}&lang=${encodeURIComponent(langCode)}`,
      });
      directProbeTracks.push({
        trackId: `${langCode}_asr_direct`,
        languageCode: langCode,
        languageName: langName,
        isAutoGenerated: true,
        isTranslated: false,
        kind: "asr",
        baseUrl: `https://www.youtube.com/api/timedtext?v=${encodeURIComponent(videoId)}&lang=${encodeURIComponent(langCode)}&kind=asr`,
      });
    }

    const baseTracks = [...innerTubeTracks, ...htmlTracks].sort((a, b) => {
      const aPot = a.baseUrl.includes("exp=xpe") ? 1 : 0;
      const bPot = b.baseUrl.includes("exp=xpe") ? 1 : 0;
      if (aPot !== bPot) return aPot - bPot;
      return Number(a.isAutoGenerated) - Number(b.isAutoGenerated);
    });

    // Synthesize translated (tlang) caption tracks from best native track
    const primaryBaseTrack = baseTracks.find((t) => !t.isAutoGenerated) || baseTracks[0] || null;
    const translatedTlangTracks = [];
    if (primaryBaseTrack && primaryBaseTrack.baseUrl.startsWith("https://")) {
      const tlangTargets = [
        ["en", "English"],
        ["hi", "Hindi"],
        ["bn", "Bengali"],
        ["ta", "Tamil"],
        ["te", "Telugu"],
        ["mr", "Marathi"],
        ["ur", "Urdu"],
        ["es", "Spanish"],
      ];
      if (preferredLanguageCode) {
        const cleanPref = String(preferredLanguageCode).trim().toLowerCase();
        if (!tlangTargets.some(([c]) => c === cleanPref)) {
          tlangTargets.unshift([cleanPref, cleanPref.toUpperCase()]);
        }
      }
      const nativeRoots = new Set(baseTracks.map((t) => String(t.languageCode || "").toLowerCase().split("-")[0]));
      for (const [targetCode, targetName] of tlangTargets) {
        if (nativeRoots.has(targetCode.split("-")[0])) continue;
        const cleanBase = primaryBaseTrack.baseUrl.replace(/([?&])tlang=[^&]+/g, "");
        const sep = cleanBase.includes("?") ? "&" : "?";
        translatedTlangTracks.push({
          trackId: `tlang_${targetCode}_from_${primaryBaseTrack.languageCode}`,
          languageCode: targetCode,
          languageName: targetName,
          isAutoGenerated: primaryBaseTrack.isAutoGenerated,
          isTranslated: true,
          translatedFromLanguage: primaryBaseTrack.languageName,
          kind: "translated",
          baseUrl: `${cleanBase}${sep}tlang=${encodeURIComponent(targetCode)}`,
        });
      }
    }

    const tracks = [...baseTracks, ...translatedTlangTracks, ...directProbeTracks];

    // Order candidate tracks: preferredTrackId -> preferredLanguageCode -> Original -> Auto-generated -> Translated
    const candidateTracks = [];
    if (preferredTrackId) {
      const exact = tracks.find((t) => t.trackId === preferredTrackId);
      if (exact) candidateTracks.push(exact);
    }
    if (preferredLanguageCode) {
      tracks
        .filter((t) => !t.isTranslated && t.languageCode === preferredLanguageCode && !t.isAutoGenerated)
        .forEach((t) => {
          if (!candidateTracks.includes(t)) candidateTracks.push(t);
        });
      tracks
        .filter((t) => !t.isTranslated && t.languageCode === preferredLanguageCode)
        .forEach((t) => {
          if (!candidateTracks.includes(t)) candidateTracks.push(t);
        });
      tracks
        .filter((t) => t.isTranslated && t.languageCode === preferredLanguageCode)
        .forEach((t) => {
          if (!candidateTracks.includes(t)) candidateTracks.push(t);
        });
    }
    tracks
      .filter((t) => !t.isTranslated && !t.isAutoGenerated)
      .forEach((t) => {
        if (!candidateTracks.includes(t)) candidateTracks.push(t);
      });
    tracks
      .filter((t) => !t.isTranslated && t.isAutoGenerated)
      .forEach((t) => {
        if (!candidateTracks.includes(t)) candidateTracks.push(t);
      });
    tracks
      .filter((t) => t.isTranslated)
      .forEach((t) => {
        if (!candidateTracks.includes(t)) candidateTracks.push(t);
      });

    let selectedTrack = candidateTracks[0] || null;
    let segments = [];

    for (const candidate of candidateTracks.slice(0, 14)) {
      const cleanNoFmt = candidate.baseUrl.replace(/([?&])fmt=[^&]+/g, "");
      const sep = cleanNoFmt.includes("?") ? "&" : "?";
      const urls = [
        `${cleanNoFmt}${sep}fmt=json3`,
        candidate.baseUrl,
        `${cleanNoFmt}${sep}fmt=srv3`,
        `${cleanNoFmt}${sep}fmt=srv1`,
        `${cleanNoFmt}${sep}fmt=vtt`,
      ];

      for (const targetUrl of urls) {
        try {
          const capRes = await fetchWithTimeoutAndRetry(
            targetUrl,
            {
              headers: {
                "User-Agent": SERVER_CHROME_UA,
                "Accept-Language": "en-US,en;q=0.9",
                Cookie: SERVER_CONSENT_COOKIE,
                Origin: "https://www.youtube.com",
                Referer: `https://www.youtube.com/watch?v=${videoId}`,
              },
            },
            4200,
            0
          );
          if (capRes.ok) {
            const capBody = await capRes.text();
            const parsed = parseAndCleanCaptionPayloadServer(capBody);
            if (parsed.length > segments.length) {
              selectedTrack = candidate;
              segments = parsed;
            }
            if (parsed.length >= 3 || Boolean(preferredTrackId)) {
              break;
            }
          }
        } catch (_ignored) {}
      }
      if (segments.length >= 3 || (segments.length > 0 && Boolean(preferredTrackId))) break;
    }

    // Fallback to InnerTube /youtubei/v1/get_transcript when timedtext returns empty
    if (segments.length === 0 && getTranscriptParams) {
      try {
        const gtRes = await fetchWithTimeoutAndRetry(
          "https://www.youtube.com/youtubei/v1/get_transcript?prettyPrint=false",
          {
            method: "POST",
            headers: {
              "Content-Type": "application/json",
              "User-Agent": SERVER_CHROME_UA,
              Cookie: SERVER_CONSENT_COOKIE,
              Origin: "https://www.youtube.com",
              Referer: `https://www.youtube.com/watch?v=${videoId}`,
            },
            body: JSON.stringify({
              context: {
                client: {
                  clientName: "WEB",
                  clientVersion: "2.20241126.01.00",
                  hl: "en",
                  ...(visitorData ? { visitorData } : {}),
                },
              },
              params: getTranscriptParams,
            }),
          },
          10000,
          1
        );
        if (gtRes.ok) {
          const gtJson = await gtRes.json().catch(() => ({}));
          segments = extractGetTranscriptSegmentsServer(gtJson);
          if (segments.length > 0 && !selectedTrack) {
            selectedTrack = {
              trackId: "transcript_panel",
              languageCode: "en",
              languageName: "Transcript",
              isAutoGenerated: false,
            };
          }
        }
      } catch (_ignored) {}
    }

    if (segments.length === 0 || !selectedTrack) {
      return res.status(404).json({
        ok: false,
        videoId,
        videoTitle,
        creatorName,
        error:
          "No public captions (original or auto-generated) are available for this YouTube video. Captions may be disabled by the creator.",
      });
    }

    const plainTranscript = segments.map((s) => s.text).join(" ").replace(/\s+/g, " ").trim();
    const timestampedTranscript = segments.map((s) => `${s.timestamp} ${s.text}`).join("\n");
    const headerLines = [];
    if (videoTitle) headerLines.push(`Video Title: ${videoTitle}`);
    if (creatorName) headerLines.push(`Creator: ${creatorName}`);
    const scriptWithHeader = [...headerLines, "", plainTranscript].join("\n").trim();

    const payload = {
      ok: true,
      videoId,
      videoTitle,
      creatorName,
      sourceType: selectedTrack.isTranslated ? "Translated Captions" : "Extracted Captions",
      selectedTrack: {
        trackId: selectedTrack.trackId,
        languageCode: selectedTrack.languageCode,
        languageName: selectedTrack.languageName,
        isAutoGenerated: Boolean(selectedTrack.isAutoGenerated),
        isTranslated: Boolean(selectedTrack.isTranslated),
        translatedFromLanguage: selectedTrack.translatedFromLanguage || "",
      },
      availableTracks: (tracks.length > 0 ? tracks : [selectedTrack]).map((t) => ({
        trackId: t.trackId,
        languageCode: t.languageCode,
        languageName: t.languageName,
        isAutoGenerated: Boolean(t.isAutoGenerated),
        isTranslated: Boolean(t.isTranslated),
        translatedFromLanguage: t.translatedFromLanguage || "",
      })),
      segments,
      plainTranscript,
      timestampedTranscript,
      script: scriptWithHeader,
    };

    setCachedTranscript(cacheKey, payload);
    return res.json(payload);
  } catch (err) {
    return res.status(500).json({
      ok: false,
      error: err.message || "Could not fetch YouTube captions at this moment. Please retry.",
    });
  }
});

// ============================================================================
// Secure Model Manager AI Proxy (Zero API Key or System Prompt in Client APK)
// Routes requests by Firebase UID -> Beta Testing Logic vs Production Logic
// ============================================================================

const SAFE_MODULE_SLUG_RX = /^[a-z0-9_-]{2,48}$/;
const SAFE_MODEL_NAME_RX = /^[a-zA-Z0-9._:/-]{2,120}$/;

function isSafeExternalHttpsUrl(rawUrl = "") {
  const clean = String(rawUrl || "").trim();
  if (!clean) return false;
  try {
    const parsed = new URL(clean);
    if (parsed.protocol !== "https:") return false;
    const host = parsed.hostname.toLowerCase();
    if (!host || host === "localhost" || host === "::1" || host.endsWith(".local") || host.endsWith(".internal")) {
      return false;
    }
    if (host === "metadata.google.internal" || host === "0.0.0.0") return false;
    if (/^127\./.test(host) || /^10\./.test(host) || /^192\.168\./.test(host) || /^169\.254\./.test(host)) {
      return false;
    }
    if (/^172\.(1[6-9]|2\d|3[0-1])\./.test(host)) return false;
    return true;
  } catch (_e) {
    return false;
  }
}

function tryParseStructuredJson(text = "") {
  const cleaned = String(text || "").trim();
  if (!cleaned) return null;
  const fenced = cleaned.match(/```(?:json)?\s*([\s\S]*?)```/i);
  const candidate = fenced ? fenced[1].trim() : cleaned;
  try {
    return JSON.parse(candidate);
  } catch (_e) {
    return null;
  }
}

function extractTopKeywords(userInput = "", limit = 10) {
  const stop = new Set([
    "this", "that", "with", "from", "your", "have", "will", "just", "about", "into",
    "what", "when", "where", "which", "there", "their", "they", "them", "then", "than",
    "been", "being", "also", "some", "more", "most", "very", "here", "make", "made",
    "like", "only", "over", "such", "does", "done", "each", "good", "video", "script",
    "hai", "aur", "mein", "kar", "ke", "ka", "ki", "ko", "se", "ye", "wo", "par", "nahi"
  ]);
  const counts = new Map();
  const words = String(userInput || "")
    .toLowerCase()
    .replace(/[^a-z0-9\s]+/g, " ")
    .split(/\s+/)
    .filter((w) => w.length >= 4 && !stop.has(w));
  for (const w of words) {
    counts.set(w, (counts.get(w) || 0) + 1);
  }
  return Array.from(counts.entries())
    .sort((a, b) => b[1] - a[1])
    .slice(0, limit)
    .map(([w]) => w);
}

function titleCaseWord(w = "") {
  return w ? w.charAt(0).toUpperCase() + w.slice(1) : "";
}

function buildDeterministicLocalFallback(moduleId, userInput, language = "English") {
  const cleanInput = String(userInput || "").replace(/\s+/g, " ").trim();
  const keywords = extractTopKeywords(cleanInput, 10);
  const primary = titleCaseWord(keywords[0] || "Creator");
  const secondary = titleCaseWord(keywords[1] || "Strategy");
  const hashtags = keywords.slice(0, 4).map((k) => `#${k.replace(/[^a-z0-9]/g, "")}`);
  if (hashtags.length < 3) hashtags.push("#creator", "#tips", "#trending");

  if (moduleId === "scaniq" || moduleId === "msr_verify") {
    const riskChecks = [
      { id: "FIN_PUMP_01", rx: /\b(guaranteed\s+returns?|multibagger|insider\s+tip|100%\s+profit|sure\s+shot\s+call)\b/i, reason: "Avoid guaranteed financial return promises." },
      { id: "OBS_FIR_02", rx: /\b(explicit|nsfw|18\+\s+leak)\b/i, reason: "Remove explicit wording to stay monetization-safe." },
      { id: "DEF_IMP_03", rx: /\b(scammer|fraudster|fake\s+account\s+expose)\b/i, reason: "Use neutral, factual phrasing instead of unverified accusations." },
      { id: "MED_CLAIM_04", rx: /\b(miracle\s+cure|cures?\s+cancer|guaranteed\s+cure)\b/i, reason: "Avoid unverified medical cure claims and add a disclaimer." },
    ];
    const findings = riskChecks
      .filter((r) => r.rx.test(cleanInput))
      .map((r) => ({
        rule_id: r.id,
        severity: r.id === "MED_CLAIM_04" ? "WARN_REQUIRE_DISCLAIMER" : "BLOCK_SEO_WARN_SCRIPT",
        matched_phrase: (cleanInput.match(r.rx) || [""])[0],
        why_risky: r.reason,
        safe_rewrite: "Reframe factually with balanced context.",
        alternatives: [],
      }));
    const verdict = findings.length === 0 ? "SAFE" : findings.some((f) => f.severity === "BLOCK_SEO_WARN_SCRIPT") ? "HIGH_RISK" : "REVIEW";
    const parsed = { verdict, findings, summary: findings.length === 0 ? "No policy-risk phrases detected in your script." : `Flagged ${findings.length} phrase(s) for review before publishing.` };
    return { text: JSON.stringify(parsed), parsed };
  }

  if (moduleId === "hookiq" || moduleId === "msr_hook") {
    const hooks = [
      `Stop scrolling — most creators get ${primary} completely wrong.`,
      `Here is the 15-second ${primary} shift that changes ${secondary}.`,
      `Before you skip ${primary}, watch this quick breakdown.`,
    ];
    const parsed = { hooks, language };
    return { text: JSON.stringify(parsed), parsed };
  }

  if (moduleId === "cutiq" || moduleId === "msr_shorts") {
    const beats = [
      `0-3s Hook: Open straight on the ${primary} payoff.`,
      `3-15s Value: Show the core ${secondary} step with crisp captions.`,
      `15-30s Twist: Share one mistake viewers make with ${primary}.`,
      `30-45s CTA: Ask a quick question to spark comments.`,
    ];
    const parsed = { beats, language };
    return { text: JSON.stringify(parsed), parsed };
  }

  const parsed = {
    titles: [
      `${primary} Explained: ${secondary} Made Simple`,
      `How to Master ${primary} Without Common Mistakes`,
      `${primary} vs ${secondary}: What Actually Works`,
    ],
    description: `${cleanInput.slice(0, 160)}\n\nKey focus: ${keywords.slice(0, 5).join(", ") || "practical creator tips"}.`,
    hashtags: hashtags.slice(0, 5),
    keywords: keywords.slice(0, 10),
    poll: {
      question: `What should we cover next about ${primary}?`,
      options: [`Step-by-step ${primary} guide`, `${secondary} mistakes`, `Quick comparison`, `Live Q&A`],
    },
    language,
  };
  return { text: JSON.stringify(parsed), parsed };
}

async function callConfiguredProvider({
  providerName,
  apiBaseUrl,
  modelName,
  apiKey,
  systemPrompt,
  userPrompt,
  temperature,
  maxTokens,
  useGoogleSearch,
}) {
  const cleanProvider = String(providerName || "").trim().toLowerCase();
  const cleanBase = String(apiBaseUrl || "").trim().replace(/\/+$/, "");
  const cleanModel = SAFE_MODEL_NAME_RX.test(String(modelName || "").trim())
    ? String(modelName).trim()
    : "gemini-2.5-flash";
  const clampedTemp = Math.max(0, Math.min(1.5, Number.isFinite(Number(temperature)) ? Number(temperature) : 0.7));
  const clampedTokens = Math.max(64, Math.min(65536, Math.round(Number(maxTokens) || 2048)));
  const sysText = String(systemPrompt || "").slice(0, 60000);
  const usrText = String(userPrompt || "").slice(0, 120000);

  if (cleanBase && !isSafeExternalHttpsUrl(cleanBase)) {
    return { ok: false, status: 400 };
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 30000);

  try {
    const isAnthropic = cleanProvider.includes("anthropic") || cleanProvider.includes("claude") || cleanBase.includes("api.anthropic.com");
    const isGemini = !isAnthropic && (
      cleanProvider.includes("gemini") ||
      cleanProvider.includes("google") ||
      (!cleanProvider && cleanModel.toLowerCase().startsWith("gemini"))
    ) && (!cleanBase || cleanBase.includes("generativelanguage.googleapis.com"));

    if (isAnthropic) {
      const endpoint = cleanBase
        ? (cleanBase.endsWith("/messages") ? cleanBase : `${cleanBase}/v1/messages`)
        : "https://api.anthropic.com/v1/messages";
      const res = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-api-key": apiKey,
          "anthropic-version": "2023-06-01",
        },
        body: JSON.stringify({
          model: cleanModel,
          max_tokens: clampedTokens,
          temperature: clampedTemp,
          system: sysText,
          messages: [{ role: "user", content: usrText }],
        }),
        signal: controller.signal,
      });
      if (!res.ok) return { ok: false, status: res.status };
      const data = await res.json().catch(() => ({}));
      const text = (Array.isArray(data?.content) ? data.content : [])
        .map((c) => (typeof c?.text === "string" ? c.text : ""))
        .filter(Boolean)
        .join("\n")
        .trim();
      return { ok: true, text, parsed: tryParseStructuredJson(text) };
    }

    if (isGemini) {
      const body = {
        system_instruction: { parts: [{ text: sysText }] },
        contents: [{ role: "user", parts: [{ text: usrText }] }],
        generationConfig: { temperature: clampedTemp, maxOutputTokens: clampedTokens },
      };
      if (useGoogleSearch === true) {
        body.tools = [{ google_search: {} }];
      }
      const root = cleanBase || "https://generativelanguage.googleapis.com";
      const endpoint = `${root}/v1beta/models/${encodeURIComponent(cleanModel)}:generateContent`;
      const res = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": apiKey,
        },
        body: JSON.stringify(body),
        signal: controller.signal,
      });
      if (!res.ok) return { ok: false, status: res.status };
      const data = await res.json().catch(() => ({}));
      const parts = data?.candidates?.[0]?.content?.parts || [];
      const text = parts
        .map((p) => (typeof p?.text === "string" ? p.text : ""))
        .filter(Boolean)
        .join("\n")
        .trim();
      return { ok: true, text, parsed: tryParseStructuredJson(text) };
    }

    // OpenAI-compatible (OpenAI, DeepSeek, Groq, OpenRouter, or custom HTTPS endpoint)
    let defaultBase = "https://api.openai.com/v1";
    if (cleanProvider.includes("groq")) defaultBase = "https://api.groq.com/openai/v1";
    else if (cleanProvider.includes("deepseek")) defaultBase = "https://api.deepseek.com/v1";
    else if (cleanProvider.includes("openrouter")) defaultBase = "https://openrouter.ai/api/v1";

    const chosenBase = cleanBase || defaultBase;
    const endpoint = chosenBase.endsWith("/chat/completions")
      ? chosenBase
      : `${chosenBase}/chat/completions`;
    const res = await fetch(endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify({
        model: cleanModel,
        temperature: clampedTemp,
        max_tokens: clampedTokens,
        messages: [
          { role: "system", content: sysText },
          { role: "user", content: usrText },
        ],
      }),
      signal: controller.signal,
    });
    if (!res.ok) return { ok: false, status: res.status };
    const data = await res.json().catch(() => ({}));
    const text = String(data?.choices?.[0]?.message?.content || "").trim();
    return { ok: true, text, parsed: tryParseStructuredJson(text) };
  } catch (_err) {
    return { ok: false, status: 504 };
  } finally {
    clearTimeout(timer);
  }
}

app.post(["/api/ai/generate", "/api/ai/model-proxy"], verifyFirebaseAuth, async (req, res) => {
  try {
    const uid = String(req.firebaseUser?.uid || "").trim();
    if (!uid || !checkRateLimit(`ai:${uid}`)) {
      return res.status(429).json({
        ok: false,
        error: "SKRIPZO AI is receiving many requests. Please wait a moment and retry.",
      });
    }

    const moduleId = String(req.body?.module_id || "").trim().toLowerCase();
    const userInput = String(req.body?.user_input || "").trim();
    const language = String(req.body?.language || "English").trim().slice(0, 60);

    if (!SAFE_MODULE_SLUG_RX.test(moduleId)) {
      return res.status(400).json({ ok: false, error: "Invalid module selection." });
    }
    if (userInput.length < 3) {
      return res.status(400).json({ ok: false, error: "Please provide more script text before generating." });
    }

    const modelSnap = await db.collection("ai_models_logic").doc(moduleId).get();
    if (!modelSnap.exists) {
      const localFallback = buildDeterministicLocalFallback(moduleId, userInput, language);
      return res.json({
        ok: true,
        module_id: moduleId,
        display_name: "SKRIPZO AI",
        channel: "production",
        text: localFallback.text,
        parsed: localFallback.parsed,
      });
    }

    const modelData = modelSnap.data() || {};
    if (modelData.is_enabled === false) {
      return res.status(503).json({
        ok: false,
        error: String(modelData.disabled_reason || "This SKRIPZO module is temporarily paused for maintenance."),
      });
    }

    const rolloutMode = String(modelData.rollout_mode || "all_users");
    const testUids = Array.isArray(modelData.target_test_uids)
      ? modelData.target_test_uids.map((x) => String(x || "").trim()).filter(Boolean)
      : [];
    const isBetaTester = rolloutMode === "selected_users" && testUids.includes(uid);

    const testingLogic = modelData.testing_logic && typeof modelData.testing_logic === "object"
      ? modelData.testing_logic
      : null;
    const prodLogic = modelData.production_logic && typeof modelData.production_logic === "object"
      ? modelData.production_logic
      : null;

    let selectedLogic = null;
    let channel = "production";
    if (isBetaTester && testingLogic && String(testingLogic.system_prompt || "").trim().length > 0) {
      selectedLogic = testingLogic;
      channel = "beta";
    } else if (prodLogic && String(prodLogic.system_prompt || "").trim().length > 0) {
      selectedLogic = prodLogic;
      channel = "production";
    } else if (String(modelData.system_prompt || "").trim().length > 0) {
      selectedLogic = {
        system_prompt: modelData.system_prompt,
        provider_name: modelData.provider_name,
        api_base_url: modelData.api_base_url,
        model_name: modelData.model_name,
        temperature: modelData.temperature,
        max_tokens: modelData.max_tokens,
        use_google_search: modelData.use_google_search,
      };
      channel = "production";
    }

    // Block unlaunched beta-only models for non-testers
    if (
      modelData.is_visible === false &&
      modelData.is_hidden !== true &&
      !isBetaTester
    ) {
      return res.status(403).json({
        ok: false,
        error: "This module is currently in early preview and not yet enabled for your account.",
      });
    }

    // Enforce per-model daily usage limits (Free Plan vs. Paid / Subscriber)
    const todayIso = new Date().toISOString().slice(0, 10);
    const userSnap = await db.collection("users").doc(uid).get().catch(() => null);
    const userData = userSnap?.exists ? (userSnap.data() || {}) : {};
    const planId = String(userData.planId || "free").trim().toLowerCase();
    const isPaidUser = Boolean(planId && planId !== "free");
    const configuredLimit = Number(
      isPaidUser ? (modelData.paid_daily_limit ?? 100) : (modelData.free_daily_limit ?? 10)
    );
    const usageRef = db.collection("ai_daily_usage").doc(`${uid}_${moduleId}_${todayIso}`);
    if (Number.isFinite(configuredLimit) && configuredLimit > 0) {
      const usageSnap = await usageRef.get().catch(() => null);
      const usedToday = Number(usageSnap?.exists ? (usageSnap.data()?.count || 0) : 0);
      if (usedToday >= configuredLimit) {
        return res.status(429).json({
          ok: false,
          error: isPaidUser
            ? `You've reached today's ${usedToday}/${configuredLimit} daily limit for ${String(modelData.display_name || "this tool")}. Your quota resets tomorrow.`
            : `You've reached today's ${usedToday}/${configuredLimit} free daily limit for ${String(modelData.display_name || "this tool")}. Upgrade your plan for higher daily limits.`,
        });
      }
      usageRef.set(
        { uid, module_id: moduleId, day: todayIso, count: usedToday + 1, updated_at: new Date().toISOString() },
        { merge: true }
      ).catch(() => null);
    }

    // Per-model independent API key (never forced to share a single key across models)
    const perModelApiKey = String(modelData.api_key || "").trim();
    const providerName = String(selectedLogic?.provider_name ?? modelData.provider_name ?? "").trim();
    const apiBaseUrl = String(selectedLogic?.api_base_url ?? modelData.api_base_url ?? "").trim();
    const modelName = String(selectedLogic?.model_name ?? modelData.model_name ?? "gemini-2.5-flash").trim();
    const sysPrompt = String(selectedLogic?.system_prompt ?? modelData.system_prompt ?? "").trim();

    // Dual-Mode Routing: if this model's API key is blank (or prompt missing), seamlessly run Built-in Local Logic Mode
    if (!perModelApiKey || !sysPrompt) {
      const localFallback = buildDeterministicLocalFallback(moduleId, userInput, language);
      return res.json({
        ok: true,
        module_id: moduleId,
        display_name: String(modelData.display_name || "SKRIPZO AI"),
        channel,
        text: localFallback.text,
        parsed: localFallback.parsed,
      });
    }

    const composedInput = `Output Language: ${language}\n\nUser Input:\n${userInput}`;
    const result = await callConfiguredProvider({
      providerName,
      apiBaseUrl,
      modelName,
      apiKey: perModelApiKey,
      systemPrompt: sysPrompt,
      userPrompt: composedInput,
      temperature: selectedLogic?.temperature ?? modelData.temperature ?? 0.7,
      maxTokens: selectedLogic?.max_tokens ?? modelData.max_tokens ?? 2048,
      useGoogleSearch: Boolean(selectedLogic?.use_google_search ?? modelData.use_google_search),
    });

    if (!result.ok || !result.text) {
      // Never break the user screen — seamlessly fall back to built-in deterministic logic on API failure
      const localFallback = buildDeterministicLocalFallback(moduleId, userInput, language);
      return res.json({
        ok: true,
        module_id: moduleId,
        display_name: String(modelData.display_name || "SKRIPZO AI"),
        channel,
        text: localFallback.text,
        parsed: localFallback.parsed,
      });
    }

    // Strict white-label response — never exposes API keys, provider names, endpoints, model names, or system prompts
    return res.json({
      ok: true,
      module_id: moduleId,
      display_name: String(modelData.display_name || "SKRIPZO AI"),
      channel,
      text: result.text,
      parsed: result.parsed,
    });
  } catch (_err) {
    return res.status(500).json({
      ok: false,
      error: "SKRIPZO AI could not finish this request right now. Please try again.",
    });
  }
});

// ============================================================================
// Feature 4 & 5: Pro Channel Review Verified Orders + Play Integrity Hook
// ============================================================================

async function loadChannelReviewConfig() {
  const [taxSnap, lockSnap] = await Promise.all([
    db.collection("channel_review_config").doc("tax_settings").get(),
    db.collection("channel_review_config").doc("order_lock").get(),
  ]);
  const tax = taxSnap.exists ? taxSnap.data() || {} : {};
  const lock = lockSnap.exists ? lockSnap.data() || {} : {};
  return {
    gstEnabled: tax.gstEnabled === true,
    gstPercent: Math.max(0, Math.min(50, Number(tax.gstPercent ?? 18))),
    gstOffLabel: String(tax.gstOffLabel || "GST FREE — Special Gift From SKRIPZO!").slice(0, 140),
    acceptingOrders: lock.acceptingOrders !== false,
    lockReason: String(lock.lockReason || "Temporarily paused while we review existing channels.").slice(0, 240),
    expectedReopenAt: String(lock.expectedReopenAt || "").slice(0, 80),
  };
}

app.post("/api/channel-review/create-order", verifyFirebaseAuth, async (req, res) => {
  try {
    const uid = req.firebaseUser.uid;
    const {
      planId,
      primaryPhone,
      backupPhone = "",
      socialLinks = [],
      niche = "",
      mainGoal = "",
      caseStudyAllowed = false,
      termsAccepted = false,
    } = req.body || {};

    if (!planId || typeof planId !== "string") {
      return res.status(400).json({ error: "Missing planId." });
    }
    if (!termsAccepted) {
      return res.status(400).json({ error: "Please accept the Terms & Conditions." });
    }
    const cleanPrimary = String(primaryPhone || "").replace(/[^\d+]/g, "").slice(0, 20);
    if (cleanPrimary.length < 10) {
      return res.status(400).json({ error: "Please enter a valid Primary Phone / WhatsApp number." });
    }

    const [userSnap, planSnap, reviewCfg, rzpCfg] = await Promise.all([
      db.collection("users").doc(uid).get(),
      db.collection("channel_review_plans").doc(planId).get(),
      loadChannelReviewConfig(),
      loadRazorpayConfig(),
    ]);

    const userData = userSnap.exists ? userSnap.data() || {} : {};
    if (userData.isBlockedFromOrders === true) {
      return res.status(403).json({
        error: userData.blockReason || "Your account is currently restricted from placing Channel Review orders.",
      });
    }
    if (!reviewCfg.acceptingOrders) {
      return res.status(403).json({
        error: `${reviewCfg.lockReason}${reviewCfg.expectedReopenAt ? ` Expected reopen: ${reviewCfg.expectedReopenAt}` : ""}`,
      });
    }
    if (!planSnap.exists || planSnap.data()?.active === false) {
      return res.status(404).json({ error: "Selected Channel Review plan is unavailable." });
    }

    const planData = planSnap.data() || {};
    const basePrice = Math.max(0, Math.round(Number(planData.basePrice || 0)));

    // Authoritative server-side promo code evaluation
    const rawPromoCode = String(req.body?.promoCode || "").trim().toUpperCase().replace(/[^A-Z0-9_-]/g, "").slice(0, 32);
    let appliedPromoCode = "";
    let promoDiscountAmount = 0;
    if (rawPromoCode) {
      const evalRes = await evaluatePromoCodeServer(rawPromoCode, uid, "channel_reviews", basePrice);
      if (evalRes.ok) {
        appliedPromoCode = rawPromoCode;
        promoDiscountAmount = evalRes.discountAmount;
      }
    }

    const taxableAmount = Math.max(0, basePrice - promoDiscountAmount);
    const gstEnabled = reviewCfg.gstEnabled;
    const gstPercent = gstEnabled ? reviewCfg.gstPercent : 0;
    const gstAmount = gstEnabled ? Math.round((taxableAmount * gstPercent) / 100) : 0;
    const finalPayableAmount = Math.max(1, taxableAmount + gstAmount);

    if (!rzpCfg.keyId || !rzpCfg.keySecret) {
      return res.status(503).json({ error: "Razorpay credentials are not configured on the server yet." });
    }

    const orderDocId = `cr_${Date.now()}_${uid.slice(0, 6)}`;
    const basicAuth = Buffer.from(`${rzpCfg.keyId}:${rzpCfg.keySecret}`).toString("base64");
    const rzpRes = await fetch("https://api.razorpay.com/v1/orders", {
      method: "POST",
      headers: {
        Authorization: `Basic ${basicAuth}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: Math.max(100, finalPayableAmount * 100),
        currency: "INR",
        receipt: orderDocId.slice(0, 40),
        payment_capture: 1,
        notes: {
          order_type: "channel_review",
          channel_review_order_id: orderDocId,
          plan_id: planId,
          promo_code: appliedPromoCode,
          user_id: uid,
          user_email: String(userData.email || req.firebaseUser.email || ""),
        },
      }),
    });
    const rzpBody = await rzpRes.json().catch(() => ({}));
    if (!rzpRes.ok || !rzpBody.id) {
      return res.status(400).json({ error: rzpBody?.error?.description || "Could not create Razorpay order." });
    }

    const safeSocial = Array.isArray(socialLinks)
      ? socialLinks.slice(0, 8).map((s) => ({
          platform: String(s?.platform || "").slice(0, 24),
          handle: String(s?.handle || "").slice(0, 80),
          url: String(s?.url || "").slice(0, 300),
        }))
      : [];

    const cleanBackup = String(backupPhone || "").replace(/[^\d+]/g, "").slice(0, 20);
    await Promise.all([
      db.collection("users").doc(uid).set(
        {
          primaryPhone: cleanPrimary,
          backupPhone: cleanBackup,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      ),
      db.collection("channel_review_orders").doc(orderDocId).set({
        orderId: orderDocId,
        razorpayOrderId: rzpBody.id,
        razorpayPaymentId: "",
        userId: uid,
        userName: String([userData.firstName, userData.lastName].filter(Boolean).join(" ") || req.firebaseUser.name || "Creator").slice(0, 80),
        email: String(userData.email || req.firebaseUser.email || "").slice(0, 120),
        primaryPhone: cleanPrimary,
        backupPhone: cleanBackup,
        socialLinks: safeSocial,
        niche: String(niche || "").slice(0, 100),
        mainGoal: String(mainGoal || "").slice(0, 1200),
        planId,
        planTitle: String(planData.title || planId).slice(0, 100),
        basePrice,
        promoCode: appliedPromoCode,
        promoDiscountAmount,
        gstEnabled,
        gstPercent,
        gstAmount,
        gstOffLabel: gstEnabled ? "" : reviewCfg.gstOffLabel,
        finalPayableAmount,
        paymentVerified: false,
        paymentStatus: "unverified",
        status: "pending",
        caseStudyAllowed: Boolean(caseStudyAllowed),
        termsAccepted: true,
        adminNote: "",
        rejectionReason: "",
        meetingPlatform: "",
        meetingUrl: "",
        meetingDateTimeMillis: 0,
        scheduledCallTime: "",
        officialCallerNumber: "",
        deliveryEtaText: "48 hours",
        deliveryTargetMillis: 0,
        completionMessage: "",
        reportUrl: "",
        humanSupportRequested: false,
        chatMode: "ai",
        chatUnreadForAdmin: false,
        chatUnreadForUser: false,
        lastMessagePreview: "",
        lastMessageSenderRole: "",
        hasSubmittedReview: false,
        notificationSeen: false,
        meetingLinkClicked: false,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      }),
    ]);

    return res.json({
      ok: true,
      orderDocId,
      razorpayOrderId: rzpBody.id,
      keyId: rzpCfg.keyId,
      basePrice,
      promoCode: appliedPromoCode,
      promoDiscountAmount,
      gstEnabled,
      gstPercent,
      gstAmount,
      finalPayableAmount,
      amountPaise: Math.max(100, finalPayableAmount * 100),
    });
  } catch (err) {
    return res.status(500).json({ error: err.message || "Could not create channel review order." });
  }
});

app.post("/api/channel-review/verify-payment", verifyFirebaseAuth, async (req, res) => {
  try {
    const uid = req.firebaseUser.uid;
    const { orderDocId, razorpayOrderId, razorpayPaymentId, razorpaySignature } = req.body || {};
    if (!orderDocId || !razorpayPaymentId) {
      return res.status(400).json({ verified: false, error: "Missing orderDocId or razorpayPaymentId." });
    }
    const orderRef = db.collection("channel_review_orders").doc(String(orderDocId));
    const orderSnap = await orderRef.get();
    if (!orderSnap.exists || orderSnap.data()?.userId !== uid) {
      return res.status(404).json({ verified: false, error: "Order not found." });
    }
    const cfg = await loadRazorpayConfig();
    if (!cfg.keyId || !cfg.keySecret) {
      return res.status(503).json({ verified: false, error: "Razorpay server secret missing." });
    }

    let verified = false;
    if (razorpayOrderId && razorpaySignature) {
      const expected = crypto
        .createHmac("sha256", cfg.keySecret)
        .update(`${razorpayOrderId}|${razorpayPaymentId}`)
        .digest("hex");
      verified = timingSafeHexEquals(expected, razorpaySignature);
    } else {
      const basicAuth = Buffer.from(`${cfg.keyId}:${cfg.keySecret}`).toString("base64");
      const payRes = await fetch(`https://api.razorpay.com/v1/payments/${encodeURIComponent(razorpayPaymentId)}`, {
        headers: { Authorization: `Basic ${basicAuth}` },
      });
      const payJson = await payRes.json().catch(() => ({}));
      verified = payRes.ok && ["captured", "authorized"].includes(String(payJson.status || "").toLowerCase());
    }

    if (!verified) {
      await orderRef.set(
        { paymentVerified: false, paymentStatus: "failed", updatedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
      return res.status(400).json({ verified: false, error: "Payment signature verification failed." });
    }

    const orderData = orderSnap.data() || {};
    await orderRef.set(
      {
        razorpayPaymentId: String(razorpayPaymentId),
        razorpayOrderId: String(razorpayOrderId || orderData.razorpayOrderId || ""),
        paymentVerified: true,
        paymentStatus: "verified",
        notificationSeen: false,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    // Atomically increment promo usage only once when payment verifies
    if (orderData.promoCode && !orderData.paymentVerified) {
      await recordPromoRedemptionServer(String(orderData.promoCode), uid).catch(() => null);
    }
    return res.json({ verified: true, orderDocId });
  } catch (err) {
    return res.status(500).json({ verified: false, error: err.message || "Verification failed." });
  }
});

// ============================================================================
// Promo Code Manager Helpers & Validation API
// ============================================================================

async function evaluatePromoCodeServer(rawCode, uid, scope, orderBaseAmount) {
  const code = String(rawCode || "").trim().toUpperCase().replace(/[^A-Z0-9_-]/g, "").slice(0, 32);
  if (!code) return { ok: false, error: "Please enter a promo code." };
  const snap = await db.collection("promo_codes").doc(code).get();
  if (!snap.exists) return { ok: false, error: "Invalid promo code." };
  const promo = snap.data() || {};
  if (promo.active !== true) return { ok: false, error: "This promo code is currently paused." };
  const pScope = String(promo.scope || "both");
  if (pScope !== "both" && pScope !== scope) {
    return {
      ok: false,
      error: pScope === "channel_reviews"
        ? "This code is valid only for Pro Channel Reviews."
        : "This code is valid only for App Subscriptions.",
    };
  }
  const expiresAtMillis = Number(promo.expiresAtMillis || 0);
  if (expiresAtMillis > 0 && Date.now() > expiresAtMillis) {
    return { ok: false, error: "This promo code has expired." };
  }
  const minOrder = Math.max(0, Number(promo.minOrderValue || 0));
  if (orderBaseAmount < minOrder) {
    return { ok: false, error: `Minimum order value for ${code} is ₹${Math.round(minOrder)}.` };
  }
  const maxTotal = Math.max(0, Number(promo.maxTotalUses || 0));
  const usedCount = Math.max(0, Number(promo.usedCount || 0));
  if (maxTotal > 0 && usedCount >= maxTotal) {
    return { ok: false, error: "This promo code has reached its total usage limit." };
  }
  const maxPerUser = Math.max(0, Number(promo.maxUsesPerUser || 0));
  if (maxPerUser > 0 && uid) {
    const redSnap = await db.collection("promo_redemptions").doc(`${uid}_${code}`).get();
    const userUsed = redSnap.exists ? Math.max(0, Number(redSnap.data()?.count || 0)) : 0;
    if (userUsed >= maxPerUser) {
      return { ok: false, error: `You have already used ${code} the maximum number of times.` };
    }
  }
  const dtype = String(promo.discountType || "percent");
  const dval = Math.max(0, Number(promo.discountValue || 0));
  const rawDisc = dtype === "flat" ? dval : (orderBaseAmount * Math.min(95, dval)) / 100;
  const discountAmount = Math.max(0, Math.min(Math.round(orderBaseAmount), Math.round(rawDisc)));
  return {
    ok: true,
    code,
    discountType: dtype,
    discountValue: dval,
    discountAmount,
    finalBase: Math.max(0, Math.round(orderBaseAmount - discountAmount)),
  };
}

async function recordPromoRedemptionServer(rawCode, uid) {
  const code = String(rawCode || "").trim().toUpperCase().slice(0, 32);
  if (!code || !uid) return;
  const promoRef = db.collection("promo_codes").doc(code);
  const redRef = db.collection("promo_redemptions").doc(`${uid}_${code}`);
  await Promise.all([
    promoRef.set({ usedCount: FieldValue.increment(1), updatedAt: FieldValue.serverTimestamp() }, { merge: true }),
    redRef.set({ userId: uid, code, count: FieldValue.increment(1), updatedAt: FieldValue.serverTimestamp() }, { merge: true }),
  ]);
}

app.post("/api/promo/validate", verifyFirebaseAuth, async (req, res) => {
  try {
    const uid = req.firebaseUser.uid;
    const { code, scope = "channel_reviews", amount = 0 } = req.body || {};
    const result = await evaluatePromoCodeServer(code, uid, String(scope), Math.max(0, Number(amount || 0)));
    if (!result.ok) return res.status(400).json(result);
    return res.json(result);
  } catch (err) {
    return res.status(500).json({ ok: false, error: err.message || "Promo validation failed." });
  }
});

// ============================================================================
// AI + Human Hybrid Order Support Chat Endpoint (text-only, live order context)
// ============================================================================

app.post("/api/ai/order-support-chat", verifyFirebaseAuth, async (req, res) => {
  try {
    const uid = req.firebaseUser.uid;
    const { orderId, message } = req.body || {};
    const cleanMsg = String(message || "").trim().slice(0, 1200);
    if (!orderId || !cleanMsg) {
      return res.status(400).json({ ok: false, error: "Missing orderId or message." });
    }
    const orderSnap = await db.collection("channel_review_orders").doc(String(orderId)).get();
    if (!orderSnap.exists || orderSnap.data()?.userId !== uid) {
      return res.status(404).json({ ok: false, error: "Order not found." });
    }
    const o = orderSnap.data() || {};
    const statusLabel = String(o.status || "pending").replace(/_/g, " ");
    const eta = String(o.deliveryEtaText || "within 48 hours");
    const callInfo = o.scheduledCallTime ? `Scheduled call: ${o.scheduledCallTime}` : "No call scheduled yet";
    const callerInfo = o.officialCallerNumber ? `Official verified caller: ${o.officialCallerNumber}` : "";
    const supportEmail = "support@minesaf.in";

    const sysPrompt =
      "You are SKRIPZO Support AI for minesaf.in. Answer politely, concisely (2-4 sentences), and ONLY using the creator's live order details below. " +
      "Never ask for OTPs, passwords, or payment screenshots in chat — if screenshots are needed (YT Studio / IG Insights), instruct them to email them to " +
      supportEmail + " with their Order ID. If the user needs manual review or billing help, suggest tapping 'Connect to Support Team'.\n" +
      `Order ID: ${o.orderId || orderId}\nPlan: ${o.planTitle}\nStatus: ${statusLabel}\nPayment Verified: ${o.paymentVerified ? "Yes" : "Pending"}\n` +
      `Estimated Delivery: ${eta}\n${callInfo}\n${callerInfo}\nRejection Reason: ${o.rejectionReason || "None"}`;

    let replyText = "";
    const modelSnap = await db.collection("ai_models_logic").doc("voxiq").get().catch(() => null);
    const modelData = modelSnap?.exists ? modelSnap.data() || {} : {};
    const apiKey = String(modelData.api_key || "").trim();
    if (apiKey) {
      const aiRes = await callConfiguredProvider({
        providerName: String(modelData.provider_name || "Gemini"),
        apiBaseUrl: String(modelData.api_base_url || ""),
        modelName: String(modelData.model_name || "gemini-2.5-flash"),
        apiKey,
        systemPrompt: sysPrompt,
        userPrompt: cleanMsg,
        temperature: 0.4,
        maxTokens: 320,
        useGoogleSearch: false,
      });
      if (aiRes.ok && aiRes.text) replyText = aiRes.text.slice(0, 1200);
    }

    if (!replyText) {
      const lower = cleanMsg.toLowerCase();
      if (lower.includes("screenshot") || lower.includes("image") || lower.includes("photo")) {
        replyText = `To keep the app fast and secure, image uploads aren't enabled in chat. Please email your YT Studio / IG Insights screenshots to ${supportEmail} and mention Order ID ${o.orderId || orderId}.`;
      } else if (lower.includes("refund")) {
        replyText = o.status === "rejected"
          ? `Your order is eligible for a refund. Tap "Request Refund" on your order card or tap "Connect to Support Team" if you need urgent assistance.`
          : `Your order status is currently "${statusLabel}". If you need a cancellation or billing review, please tap "Connect to Support Team" and our team will assist you directly.`;
      } else if (lower.includes("call") || lower.includes("meeting") || lower.includes("zoom") || lower.includes("meet")) {
        replyText = o.scheduledCallTime || o.meetingUrl
          ? `Here is your live schedule: ${callInfo}. ${callerInfo ? callerInfo + ". " : ""}Always verify our caller number on your order card before picking up.`
          : `Our team hasn't locked in a call slot yet (Status: ${statusLabel}, ETA: ${eta}). Once scheduled, your meeting link and countdown will appear on your order card.`;
      } else {
        replyText = `Hi! Your ${o.planTitle || "Channel Review"} order (${o.orderId || orderId}) is currently "${statusLabel}" with estimated delivery ${eta}. Need a human specialist? Tap "Connect to Support Team" anytime.`;
      }
    }

    return res.json({ ok: true, reply: replyText });
  } catch (err) {
    return res.status(500).json({ ok: false, error: err.message || "Support AI failed." });
  }
});

// ============================================================================
// High-Priority Heads-Up Push Notification Dispatch (FCM)
// ============================================================================

app.post("/api/notifications/send-order-push", verifyFirebaseAuth, async (req, res) => {
  try {
    const callerEmail = String(req.firebaseUser.email || "").toLowerCase();
    const adminEmails = ["meetfreeblog@gmail.com", "sakibreza9873@gmail.com"];
    if (!adminEmails.includes(callerEmail)) {
      return res.status(403).json({ ok: false, error: "Admin access required." });
    }
    const { userId, orderId, title, body, openChat = true } = req.body || {};
    if (!userId || !orderId || !title) {
      return res.status(400).json({ ok: false, error: "Missing userId, orderId, or title." });
    }
    const userSnap = await db.collection("users").doc(String(userId)).get();
    const fcmToken = userSnap.exists ? String(userSnap.data()?.fcmToken || "") : "";
    if (!fcmToken) {
      return res.json({ ok: true, sent: false, reason: "no_fcm_token_live_listener_handles" });
    }
    const adminApp = require("firebase-admin");
    if (typeof adminApp.messaging !== "function") {
      return res.json({ ok: true, sent: false, reason: "messaging_unavailable" });
    }
    await adminApp.messaging().send({
      token: fcmToken,
      notification: { title: String(title).slice(0, 80), body: String(body || "").slice(0, 220) },
      android: {
        priority: "high",
        notification: {
          channelId: "skripzo_order_updates",
          priority: "high",
          sound: "default",
        },
      },
      data: {
        orderId: String(orderId),
        openChat: openChat ? "true" : "false",
      },
    });
    return res.json({ ok: true, sent: true });
  } catch (err) {
    return res.status(500).json({ ok: false, error: err.message || "Push dispatch failed." });
  }
});

// Play Integrity API server-side verification hook (ready for Play Store credentials)
app.post("/api/integrity/verify-play-integrity", verifyFirebaseAuth, async (req, res) => {
  const { integrityToken, packageName } = req.body || {};
  if (!integrityToken || typeof integrityToken !== "string") {
    return res.status(400).json({ ok: false, verdict: "MISSING_TOKEN" });
  }
  const expectedPkg = process.env.ANDROID_PACKAGE_NAME || "com.minesaf.in";
  if (packageName && packageName !== expectedPkg) {
    return res.status(403).json({ ok: false, verdict: "PACKAGE_MISMATCH" });
  }
  // When PLAY_INTEGRITY_DECRYPT_ENABLED=true and Google Play Developer credentials are attached,
  // exchange integrityToken via playintegrity.googleapis.com/v1/{pkg}:decodeIntegrityToken.
  return res.json({
    ok: true,
    configured: Boolean(process.env.PLAY_INTEGRITY_ENABLED === "true"),
    verdict: "PENDING_PLAY_STORE_CREDENTIALS",
  });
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
