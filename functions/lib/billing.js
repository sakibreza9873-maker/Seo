"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
exports.adminRevokeGiftSubscription = exports.adminGiftSubscription = exports.adminResetTrialEligibility = exports.playRtdnWebhook = exports.verifyPlaySubscription = exports.checkTrialEligibility = exports.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON = void 0;
const admin = __importStar(require("firebase-admin"));
const firestore_1 = require("firebase-admin/firestore");
const https_1 = require("firebase-functions/v2/https");
const params_1 = require("firebase-functions/params");
const crypto = __importStar(require("node:crypto"));
const DATABASE_ID = "ai-studio-android-minesafa-85ea945e-56c9-46a3-bfd1-309b1f02e108";
const REGION = "us-central1";
const PACKAGE_NAME = "com.minesaf.in";
const DAY_MS = 86_400_000;
const SUPER_ADMIN_EMAILS = new Set([
    "meetfreeblog@gmail.com",
    "sakibreza9873@gmail.com",
]);
// Google Play Service Account stored strictly in Firebase Secret Manager (never in APK or HTML)
exports.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON = (0, params_1.defineSecret)("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON");
function getDb() {
    if (admin.apps.length === 0)
        admin.initializeApp();
    return (0, firestore_1.getFirestore)(admin.app(), DATABASE_ID);
}
function sha256Hex(input) {
    return crypto.createHash("sha256").update(input.trim().toLowerCase(), "utf8").digest("hex");
}
function normalizeEmail(email) {
    return typeof email === "string" ? email.trim().toLowerCase() : "";
}
function isSafeDocId(id) {
    return typeof id === "string" && id.length >= 1 && id.length <= 128 && /^[a-zA-Z0-9_-]+$/.test(id);
}
async function verifyAdminCallerLocal(request) {
    if (!request.auth) {
        throw new https_1.HttpsError("unauthenticated", "Admin authentication required.");
    }
    const uid = request.auth.uid;
    const tokenEmail = normalizeEmail(request.auth.token?.email);
    const emailVerified = request.auth.token?.email_verified === true;
    if (tokenEmail && emailVerified && SUPER_ADMIN_EMAILS.has(tokenEmail)) {
        return { uid, email: tokenEmail };
    }
    const adminDoc = await getDb().collection("admins").doc(uid).get();
    if (adminDoc.exists) {
        const role = String(adminDoc.get("role") || "");
        if (role === "super_admin" || role === "moderator") {
            return { uid, email: tokenEmail || String(adminDoc.get("email") || uid) };
        }
    }
    throw new https_1.HttpsError("permission-denied", "Caller is not authorized as a SKRIPZO administrator.");
}
function parsePlanDoc(raw, fallbackId = "") {
    const id = String(raw.id || fallbackId || "").trim();
    const parsedDays = Number(raw.validityDays ?? raw.durationDays ?? raw.planValidityDays ?? 30);
    const durationDays = Number.isFinite(parsedDays) ? Math.max(1, Math.round(parsedDays)) : 30;
    const priceInr = Math.max(0, Number(raw.priceInr ?? raw.price ?? 0));
    const rawRec = Number(raw.recurringPriceInr ?? 0);
    const recurringPriceInr = rawRec > 0 ? Math.max(0, rawRec) : priceInr;
    const dailyCredits = Math.max(3, Math.round(Number(raw.dailyCredits ?? 40)));
    const aiCredits = Math.max(dailyCredits, Math.round(Number(raw.aiCredits ?? dailyCredits)));
    const gpObj = (raw.googlePlay && typeof raw.googlePlay === "object")
        ? raw.googlePlay
        : {};
    return {
        id,
        name: String(raw.name || "Pro Plan").trim(),
        durationDays,
        priceInr,
        recurringPriceInr: recurringPriceInr > 0 ? recurringPriceInr : priceInr,
        dailyCredits,
        aiCredits,
        googlePlayProductId: String(raw.googlePlayProductId || gpObj.productId || "").trim(),
        googlePlayBasePlanId: String(raw.autoPayBasePlanId || raw.googlePlayBasePlanId || gpObj.basePlanId || "").trim(),
        googlePlayOfferId: String(raw.googlePlayOfferId || gpObj.offerId || "").trim(),
        googlePlayTrialOfferId: String(raw.googlePlayTrialOfferId || gpObj.trialOfferId || "").trim(),
        trialEnabled: Boolean(raw.trialEnabled),
        trialFeeInr: Math.max(0, Number(raw.trialFeeInr ?? 0)),
        trialDays: Math.max(0, Math.round(Number(raw.trialDays ?? 0))),
        endTrialImmediatelyOnCancel: raw.endTrialImmediatelyOnCancel !== false,
        enabled: raw.enabled !== false && raw.active !== false,
        googlePlayEnabled: raw.googlePlayEnabled !== false,
        taxMode: String(raw.taxMode || "inherit").trim().toLowerCase(),
        gstPercent: Math.max(0, Number(raw.gstPercent ?? 0)),
    };
}
async function loadAuthoritativePlan(planId) {
    const db = getDb();
    const cleanId = planId.trim();
    if (!cleanId || !isSafeDocId(cleanId))
        return null;
    const subDoc = await db.collection("subscription_plans").doc(cleanId).get();
    if (subDoc.exists) {
        return parsePlanDoc(subDoc.data() || {}, subDoc.id);
    }
    const plansCfgDoc = await db.collection("app_config").doc("plans").get();
    const payload = (plansCfgDoc.data()?.payload || plansCfgDoc.data() || {});
    const list = Array.isArray(payload.plans) ? payload.plans : [];
    for (const item of list) {
        if (item && typeof item === "object") {
            const m = item;
            if (String(m.id || "").trim() === cleanId) {
                return parsePlanDoc(m, cleanId);
            }
        }
    }
    return null;
}
function base64UrlEncode(input) {
    return Buffer.from(input)
        .toString("base64")
        .replace(/=/g, "")
        .replace(/\+/g, "-")
        .replace(/\//g, "_");
}
async function getGooglePlayAccessToken(serviceAccountJsonRaw) {
    let creds;
    try {
        creds = JSON.parse(serviceAccountJsonRaw);
    }
    catch {
        throw new https_1.HttpsError("failed-precondition", "Invalid GOOGLE_PLAY_SERVICE_ACCOUNT_JSON secret.");
    }
    const clientEmail = String(creds.client_email || "").trim();
    const privateKey = String(creds.private_key || "").replace(/\\n/g, "\n");
    const tokenUri = String(creds.token_uri || "https://oauth2.googleapis.com/token").trim();
    if (!clientEmail || !privateKey) {
        throw new https_1.HttpsError("failed-precondition", "Service account credentials missing client_email or private_key.");
    }
    const nowSec = Math.floor(Date.now() / 1000);
    const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
    const claim = base64UrlEncode(JSON.stringify({
        iss: clientEmail,
        scope: "https://www.googleapis.com/auth/androidpublisher",
        aud: tokenUri,
        iat: nowSec,
        exp: nowSec + 3600,
    }));
    const unsigned = `${header}.${claim}`;
    const signer = crypto.createSign("RSA-SHA256");
    signer.update(unsigned);
    const signature = base64UrlEncode(signer.sign(privateKey));
    const jwt = `${unsigned}.${signature}`;
    const tokenResp = await fetch(tokenUri, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({
            grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
            assertion: jwt,
        }).toString(),
    });
    const tokenJson = (await tokenResp.json());
    if (!tokenResp.ok || !tokenJson.access_token) {
        throw new https_1.HttpsError("failed-precondition", `Play OAuth token error: ${tokenJson.error_description || tokenJson.error || tokenResp.status}`);
    }
    return tokenJson.access_token;
}
async function fetchPlaySubscriptionV2(purchaseToken, accessToken) {
    const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE_NAME}/purchases/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`;
    const resp = await fetch(url, {
        method: "GET",
        headers: { "Authorization": `Bearer ${accessToken}` },
    });
    const text = await resp.text();
    if (!resp.ok) {
        throw new https_1.HttpsError("failed-precondition", `Google Play verification failed (${resp.status}): ${text.slice(0, 240)}`);
    }
    return JSON.parse(text);
}
async function acknowledgePlaySubscriptionIfPending(productId, purchaseToken, accessToken, acknowledgementState) {
    if (acknowledgementState === "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED" || !productId)
        return;
    const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE_NAME}/purchases/subscriptions/${encodeURIComponent(productId)}/tokens/${encodeURIComponent(purchaseToken)}:acknowledge`;
    await fetch(url, {
        method: "POST",
        headers: {
            "Authorization": `Bearer ${accessToken}`,
            "Content-Type": "application/json",
        },
        body: JSON.stringify({ developerPayload: "skripzo_server_verified" }),
    }).catch((e) => console.warn("Play acknowledge non-fatal warning:", e));
}
async function checkEmailTrialEligibilityInternal(email, uid) {
    const db = getDb();
    const cleanEmail = normalizeEmail(email);
    if (!cleanEmail) {
        return { eligible: false, emailHash: "", hasUsedTrial: true, reason: "Verified account email is required for introductory trial." };
    }
    const emailHash = sha256Hex(cleanEmail);
    const trialSnap = await db.collection("trial_usage").doc(emailHash).get();
    if (trialSnap.exists) {
        return {
            eligible: false,
            emailHash,
            hasUsedTrial: true,
            reason: "Introductory trial already used on this email.",
        };
    }
    if (uid && isSafeDocId(uid)) {
        const userSnap = await db.collection("users").doc(uid).get();
        if (userSnap.exists && userSnap.get("hasUsedTrial") === true) {
            return {
                eligible: false,
                emailHash,
                hasUsedTrial: true,
                reason: "Introductory trial already used on this account.",
            };
        }
    }
    return { eligible: true, emailHash, hasUsedTrial: false, reason: "Eligible for introductory trial." };
}
function round2(n) {
    return Math.round((n + Number.EPSILON) * 100) / 100;
}
function computeNetExclGst(params) {
    const gross = round2(Math.max(0, Number(params.grossAmountPaid || 0)));
    if (gross <= 0) {
        return { grossAmount: 0, gstAmount: 0, netAmount: 0 };
    }
    const gstPct = Math.max(0, Number(params.gstPercent || 0));
    if (params.explicitGstAmount !== undefined && params.explicitGstAmount !== null && Number.isFinite(Number(params.explicitGstAmount))) {
        const gst = round2(Math.min(gross, Math.max(0, Number(params.explicitGstAmount))));
        const net = round2(Math.max(0, gross - gst));
        return { grossAmount: gross, gstAmount: gst, netAmount: net };
    }
    if (gstPct <= 0) {
        return { grossAmount: gross, gstAmount: 0, netAmount: gross };
    }
    const net = round2(gross / (1 + gstPct / 100));
    const gst = round2(Math.max(0, gross - net));
    return { grossAmount: gross, gstAmount: gst, netAmount: net };
}
async function resolveEffectiveGstPercent(plan) {
    if (plan && plan.taxMode === "exempt")
        return 0;
    if (plan && plan.taxMode === "custom" && plan.gstPercent >= 0)
        return plan.gstPercent;
    const db = getDb();
    const plansCfgSnap = await db.collection("app_config").doc("plans").get().catch(() => null);
    const plansPayload = (plansCfgSnap?.data()?.payload || plansCfgSnap?.data() || {});
    const globalGstEnabled = plansPayload.gstEnabled === true;
    if (!globalGstEnabled)
        return 0;
    const rawPct = Number(plansPayload.gstPercent);
    return Number.isFinite(rawPct) && rawPct >= 0 ? rawPct : 18;
}
async function creditReferralCommissionForVerifiedPayment(params) {
    const db = getDb();
    const { payerUid, orderId, purchaseToken, plan, source } = params;
    const uniqueKey = String(orderId || "").trim() || purchaseToken;
    if (!uniqueKey || !isSafeDocId(payerUid)) {
        return { credited: false, reason: "invalid_key" };
    }
    // Load live dynamic referral settings from Admin Panel
    const refCfgSnap = await db.collection("app_config").doc("referral").get().catch(() => null);
    const refCfg = (refCfgSnap?.data()?.payload || refCfgSnap?.data() || {});
    if (refCfg.globalEnabled === false) {
        return { credited: false, reason: "referrals_disabled" };
    }
    const rawCommPct = Number(refCfg.commissionPercent);
    const commissionPct = Number.isFinite(rawCommPct) ? Math.max(0, Math.min(90, rawCommPct)) : 10;
    if (commissionPct <= 0) {
        return { credited: false, reason: "zero_commission_pct" };
    }
    const payerSnap = await db.collection("users").doc(payerUid).get();
    if (!payerSnap.exists)
        return { credited: false, reason: "payer_missing" };
    const payerData = payerSnap.data() || {};
    const referrerUid = String(payerData.referredByUid || "").trim();
    const referrerCode = String(payerData.referredByCode || "").trim();
    if (!referrerUid || !isSafeDocId(referrerUid)) {
        return { credited: false, reason: "no_referrer" };
    }
    if (referrerUid === payerUid) {
        return { credited: false, reason: "self_referral_uid" };
    }
    const referrerRef = db.collection("users").doc(referrerUid);
    const referrerSnap = await referrerRef.get();
    if (!referrerSnap.exists) {
        return { credited: false, reason: "referrer_missing" };
    }
    const referrerData = referrerSnap.data() || {};
    if (referrerData.blocked === true || referrerData.isBlocked === true || referrerData.referralBlocked === true) {
        return { credited: false, reason: "referrer_blocked" };
    }
    // Fraud guards: block same email or same active device binding
    const payerEmailNorm = normalizeEmail(params.payerEmail || payerData.email);
    const referrerEmailNorm = normalizeEmail(referrerData.email);
    if (payerEmailNorm && referrerEmailNorm && payerEmailNorm === referrerEmailNorm) {
        return { credited: false, reason: "self_referral_email" };
    }
    const payerDevice = String(payerData.activeDeviceId || "").trim();
    const referrerDevice = String(referrerData.activeDeviceId || "").trim();
    if (payerDevice && referrerDevice && payerDevice === referrerDevice) {
        return { credited: false, reason: "self_referral_device" };
    }
    // GST-excluded net calculation
    const gstPct = await resolveEffectiveGstPercent(plan);
    const { grossAmount, gstAmount, netAmount } = computeNetExclGst({
        grossAmountPaid: params.grossAmountPaid,
        gstPercent: gstPct,
        explicitGstAmount: params.explicitGstAmount,
    });
    const commissionEarned = round2(netAmount * (commissionPct / 100));
    if (netAmount <= 0 || commissionEarned <= 0) {
        return { credited: false, reason: "zero_net_amount" };
    }
    const idempHash = sha256Hex(`refcomm_${payerUid}_${uniqueKey}_${source}`).slice(0, 28);
    const idempRef = db.collection("webhook_events").doc(`refcomm_${idempHash}`);
    const commDocId = `rc_${idempHash}`;
    const payerName = `${String(payerData.firstName || "")} ${String(payerData.lastName || "")}`.trim() || payerEmailNorm || "Creator";
    const referrerName = `${String(referrerData.firstName || "")} ${String(referrerData.lastName || "")}`.trim() || referrerEmailNorm || "Creator";
    const resolvedPlanId = plan?.id || params.planIdFallback || "pro";
    const resolvedPlanName = plan?.name || params.planNameFallback || "Pro Studio";
    let didCredit = false;
    await db.runTransaction(async (tx) => {
        const idempSnap = await tx.get(idempRef);
        if (idempSnap.exists)
            return;
        const freshReferrer = await tx.get(referrerRef);
        const prevBal = Number(freshReferrer.get("referralBalance") || 0);
        const prevEarned = Number(freshReferrer.get("commissionEarned") || 0);
        tx.set(idempRef, {
            source: "referral_commission",
            commDocId,
            payerUid,
            referrerUid,
            orderId: uniqueKey,
            paymentSource: source,
            grossAmount,
            gstAmount,
            netAmount,
            commissionPct,
            commissionEarned,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
        const recordPayload = {
            id: commDocId,
            source,
            isTrial: source === "TRIAL",
            isRenewal: source === "RENEWAL",
            referrerUid,
            referrerEmail: referrerEmailNorm,
            referrerName,
            referrerCode,
            referredUid: payerUid,
            refereeUid: payerUid,
            referredEmail: payerEmailNorm,
            refereeName: payerName,
            planId: resolvedPlanId,
            planName: resolvedPlanName,
            paymentId: uniqueKey,
            orderId: orderId || uniqueKey,
            grossAmount,
            gstAmount,
            gstPercent: gstPct,
            netAmount,
            commissionPct,
            commissionPercent: commissionPct,
            commissionEarned,
            commissionCredited: commissionEarned,
            paidAmountInr: grossAmount,
            commissionBaseAmount: netAmount,
            bonusInr: commissionEarned,
            status: "unlocked",
            unlocksAtMillis: Date.now(),
            createdAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        };
        tx.set(referrerRef.collection("referrals").doc(commDocId), recordPayload, { merge: true });
        tx.set(db.collection("referral_rewards").doc(commDocId), recordPayload, { merge: true });
        tx.set(db.collection("referrals").doc(commDocId), recordPayload, { merge: true });
        tx.set(referrerRef, {
            referralBalance: round2(prevBal + commissionEarned),
            commissionEarned: round2(prevEarned + commissionEarned),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        didCredit = true;
    });
    if (!didCredit)
        return { credited: false, reason: "duplicate_payment_id" };
    return { credited: true, commissionEarned, commDocId };
}
// ============================================================================
// 1. CHECK TRIAL ELIGIBILITY (1 Trial Per Email Across All Plans & Lifetimes)
// ============================================================================
exports.checkTrialEligibility = (0, https_1.onCall)({ region: REGION, cors: true }, async (request) => {
    if (!request.auth) {
        throw new https_1.HttpsError("unauthenticated", "Authentication required.");
    }
    const uid = request.auth.uid;
    const userDoc = await getDb().collection("users").doc(uid).get();
    const email = normalizeEmail(request.auth.token?.email || userDoc.get("email"));
    const res = await checkEmailTrialEligibilityInternal(email, uid);
    return {
        ok: true,
        eligible: res.eligible,
        hasUsedTrial: res.hasUsedTrial,
        emailHash: res.emailHash,
        reason: res.reason,
    };
});
// ============================================================================
// 2. VERIFY GOOGLE PLAY SUBSCRIPTION (subscriptionsv2 + Acknowledge + Grant)
// ============================================================================
exports.verifyPlaySubscription = (0, https_1.onCall)({
    region: REGION,
    cors: true,
    secrets: [exports.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON],
}, async (request) => {
    if (!request.auth) {
        throw new https_1.HttpsError("unauthenticated", "Authentication required.");
    }
    const uid = request.auth.uid;
    const payload = (request.data || {});
    const purchaseToken = String(payload.purchaseToken || "").trim();
    const productId = String(payload.productId || "").trim();
    const planId = String(payload.planId || "").trim();
    const txId = String(payload.txId || "").trim();
    const paidAmountHint = Math.max(0, Number(payload.amountInr || 0));
    if (!purchaseToken || purchaseToken.length < 10) {
        throw new https_1.HttpsError("invalid-argument", "Valid Google Play purchaseToken is required.");
    }
    const saJson = exports.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON.value().trim();
    if (!saJson) {
        throw new https_1.HttpsError("failed-precondition", "Google Play Service Account secret is not configured.");
    }
    const accessToken = await getGooglePlayAccessToken(saJson);
    const playSub = await fetchPlaySubscriptionV2(purchaseToken, accessToken);
    const subState = String(playSub.subscriptionState || "");
    const isPlayActive = [
        "SUBSCRIPTION_STATE_ACTIVE",
        "SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
    ].includes(subState);
    const lineItem = playSub.lineItems?.[0];
    const resolvedProductId = lineItem?.productId || productId;
    const expiryIso = String(lineItem?.expiryTime || "");
    const parsedExpiryMs = expiryIso ? Date.parse(expiryIso) : 0;
    const autoRenewEnabled = Boolean(lineItem?.autoRenewingPlan?.autoRenewEnabled);
    const offerId = String(lineItem?.offerDetails?.offerId || "");
    const plan = await loadAuthoritativePlan(planId);
    const db = getDb();
    const userRef = db.collection("users").doc(uid);
    const userSnap = await userRef.get();
    const email = normalizeEmail(request.auth.token?.email || userSnap.get("email"));
    const emailHash = email ? sha256Hex(email) : "";
    if (isPlayActive && resolvedProductId) {
        await acknowledgePlaySubscriptionIfPending(resolvedProductId, purchaseToken, accessToken, playSub.acknowledgementState);
    }
    const nowMs = Date.now();
    const isTrialOffer = Boolean(offerId && plan?.googlePlayTrialOfferId && offerId === plan.googlePlayTrialOfferId) || Boolean(offerId && offerId.toLowerCase().includes("trial"));
    const fallbackDays = Math.max(1, Math.round(isTrialOffer && (plan?.trialDays || 0) > 0 ? plan.trialDays : (plan?.durationDays || 30)));
    const effectiveExpiresMs = Number.isFinite(parsedExpiryMs) && parsedExpiryMs > 0
        ? parsedExpiryMs
        : nowMs + fallbackDays * DAY_MS;
    const isActuallyValid = isPlayActive && effectiveExpiresMs > nowMs;
    const computedValidityDays = isTrialOffer && (plan?.trialDays || 0) > 0
        ? plan.trialDays
        : Math.max(1, Math.round(plan?.durationDays || 30));
    const statusMapped = (() => {
        if (!isActuallyValid) {
            if (subState === "SUBSCRIPTION_STATE_EXPIRED")
                return "expired";
            if (subState === "SUBSCRIPTION_STATE_CANCELED")
                return "cancelled";
            if (subState === "SUBSCRIPTION_STATE_ON_HOLD")
                return "on_hold";
            return "expired";
        }
        if (isTrialOffer)
            return "trialing";
        return autoRenewEnabled ? "autopay_active" : "active";
    })();
    const playOrderId = String(playSub.latestOrderId || purchaseToken.slice(0, 32));
    await db.runTransaction(async (tx) => {
        const freshUser = await tx.get(userRef);
        const prevData = freshUser.data() || {};
        const trialRef = emailHash ? db.collection("trial_usage").doc(emailHash) : null;
        const trialSnap = trialRef ? await tx.get(trialRef) : null;
        if (trialRef && isActuallyValid && isTrialOffer && (!trialSnap || !trialSnap.exists)) {
            tx.set(trialRef, {
                emailHash,
                email,
                uid,
                gateway: "google_play",
                planId: plan?.id || resolvedProductId,
                orderId: playOrderId,
                usedAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
        const prevLastPay = String(prevData.lastPaymentId || "");
        const alreadyApplied = prevLastPay === playOrderId;
        const grantAi = plan?.aiCredits || 40;
        const grantDaily = plan?.dailyCredits || 40;
        if (isActuallyValid) {
            tx.set(userRef, {
                isSubscribed: true,
                isTrialActive: isTrialOffer,
                hasUsedTrial: isTrialOffer || Boolean(prevData.hasUsedTrial) || Boolean(trialSnap?.exists),
                subscriptionStatus: statusMapped,
                planId: plan?.id || resolvedProductId,
                planName: plan?.name || "Pro Studio",
                activePlanId: plan?.id || resolvedProductId,
                activePlanName: plan?.name || "Pro Studio",
                planValidityDays: computedValidityDays,
                startedAtMillis: alreadyApplied ? Number(prevData.startedAtMillis || nowMs) : nowMs,
                dailyPlanQuota: grantDaily,
                dailyFreeCredits: Math.max(Number(prevData.dailyFreeCredits || 0), grantDaily),
                aiCreditsRemaining: alreadyApplied
                    ? Number(prevData.aiCreditsRemaining || 0)
                    : Number(prevData.aiCreditsRemaining || 0) + grantAi,
                expiresAtMillis: effectiveExpiresMs,
                planExpiresAt: firestore_1.Timestamp.fromMillis(effectiveExpiresMs),
                subscriptionExpiresAt: firestore_1.Timestamp.fromMillis(effectiveExpiresMs),
                activeGateway: "google_play",
                billingSource: "google_play",
                autoRenewEnabled,
                isAutoPay: autoRenewEnabled,
                cancelAtCycleEnd: !autoRenewEnabled,
                activeGooglePlayProductId: resolvedProductId,
                purchaseToken,
                lastPaymentId: playOrderId,
                totalPaidInr: alreadyApplied ? Number(prevData.totalPaidInr || 0) : Number(prevData.totalPaidInr || 0) + paidAmountHint,
                successfulPaymentsCount: alreadyApplied ? Number(prevData.successfulPaymentsCount || 0) : Number(prevData.successfulPaymentsCount || 0) + 1,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
        }
        else {
            tx.set(userRef, {
                isSubscribed: false,
                isTrialActive: false,
                subscriptionStatus: statusMapped,
                autoRenewEnabled: false,
                isAutoPay: false,
                planId: "free",
                planName: "Free Plan",
                activePlanId: "free",
                activePlanName: "Free Plan",
                planValidityDays: 0,
                dailyPlanQuota: 3,
                expiresAtMillis: effectiveExpiresMs,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
        }
        const cleanTxId = isSafeDocId(txId) ? txId : `tx_gp_${sha256Hex(purchaseToken).slice(0, 20)}`;
        tx.set(userRef.collection("transactions").doc(cleanTxId), {
            txId: cleanTxId,
            type: "subscription",
            gateway: "google_play",
            planId: plan?.id || resolvedProductId,
            planName: plan?.name || "Pro Studio",
            productId: resolvedProductId,
            basePlanId: String(lineItem?.offerDetails?.basePlanId || plan?.googlePlayBasePlanId || ""),
            billingType: "autopay",
            durationDays: computedValidityDays,
            amountInr: paidAmountHint,
            status: isActuallyValid ? "SUCCESS" : "FAILED",
            purchaseToken,
            orderId: playOrderId,
            isTrial: isTrialOffer,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        tx.set(db.collection("payment_records").doc(cleanTxId), {
            paymentId: playOrderId,
            orderId: playOrderId,
            subscriptionId: playOrderId,
            userId: uid,
            userEmail: email,
            planId: plan?.id || resolvedProductId,
            planName: plan?.name || "Pro Studio",
            durationDays: computedValidityDays,
            amountInr: paidAmountHint,
            status: isActuallyValid ? "successful" : "failed",
            gateway: "google_play",
            type: "subscription",
            isTrial: isTrialOffer,
            purchaseToken,
            verificationMethod: "google_play_subscriptionsv2",
            createdAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
    });
    // Server-verified dynamic referral commission (strictly excl. GST, idempotent)
    let referralCommission = { credited: false };
    if (isActuallyValid) {
        const authoritativeGrossAmount = paidAmountHint > 0
            ? paidAmountHint
            : (isTrialOffer ? (plan?.trialFeeInr || 0) : (plan?.recurringPriceInr || plan?.priceInr || 0));
        if (authoritativeGrossAmount > 0) {
            referralCommission = await creditReferralCommissionForVerifiedPayment({
                payerUid: uid,
                payerEmail: email,
                orderId: playOrderId,
                purchaseToken,
                plan,
                planIdFallback: resolvedProductId,
                planNameFallback: plan?.name || "Pro Studio",
                grossAmountPaid: authoritativeGrossAmount,
                source: isTrialOffer ? "TRIAL" : "RENEWAL",
            }).catch((err) => {
                console.warn("verifyPlaySubscription referral commission warning:", err);
                return { credited: false, reason: "commission_error" };
            });
        }
    }
    return {
        ok: true,
        isSubscribed: isActuallyValid,
        subscriptionStatus: statusMapped,
        isTrialActive: isTrialOffer && isActuallyValid,
        isAutoPay: autoRenewEnabled,
        autoRenewEnabled,
        planId: plan?.id || resolvedProductId,
        planName: plan?.name || "Pro Studio",
        planValidityDays: computedValidityDays,
        expiresAtMillis: effectiveExpiresMs,
        referralCommission,
    };
});
// ============================================================================
// 3. GOOGLE PLAY RTDN PUB/SUB WEBHOOK (Real-Time Developer Notifications)
// ============================================================================
exports.playRtdnWebhook = (0, https_1.onRequest)({
    region: REGION,
    secrets: [exports.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON],
}, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).send("Method Not Allowed");
        return;
    }
    const envelope = (req.body || {});
    const rawB64 = envelope.message?.data;
    if (!rawB64) {
        res.status(200).json({ ok: true, ignored: true });
        return;
    }
    let decoded = {};
    try {
        decoded = JSON.parse(Buffer.from(rawB64, "base64").toString("utf8"));
    }
    catch {
        res.status(400).send("Invalid base64 Pub/Sub payload");
        return;
    }
    const subNotif = decoded.subscriptionNotification;
    const purchaseToken = String(subNotif?.purchaseToken || "").trim();
    const nType = Number(subNotif?.notificationType || 0);
    if (!purchaseToken) {
        res.status(200).json({ ok: true, nonSubscription: true });
        return;
    }
    const db = getDb();
    const eventId = envelope.message?.messageId
        ? `play_${envelope.message.messageId}`
        : `play_${sha256Hex(`${purchaseToken}_${nType}_${decoded.eventTimeMillis || ""}`).slice(0, 28)}`;
    const eventRef = db.collection("webhook_events").doc(eventId);
    let alreadyProcessed = false;
    await db.runTransaction(async (tx) => {
        const snap = await tx.get(eventRef);
        if (snap.exists) {
            alreadyProcessed = true;
            return;
        }
        tx.set(eventRef, {
            source: "google_play_rtdn",
            notificationType: nType,
            productId: String(subNotif?.subscriptionId || ""),
            receivedAt: firestore_1.FieldValue.serverTimestamp(),
        });
    });
    if (alreadyProcessed) {
        res.status(200).json({ ok: true, duplicate: true });
        return;
    }
    const usersSnap = await db.collection("users").where("purchaseToken", "==", purchaseToken).limit(1).get();
    if (usersSnap.empty) {
        res.status(200).json({ ok: true, userNotFound: true });
        return;
    }
    const saJson = exports.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON.value().trim();
    if (!saJson) {
        res.status(200).json({ ok: false, missingSecret: true });
        return;
    }
    const accessToken = await getGooglePlayAccessToken(saJson);
    const playSub = await fetchPlaySubscriptionV2(purchaseToken, accessToken);
    const subState = String(playSub.subscriptionState || "");
    const lineItem = playSub.lineItems?.[0];
    const expiryMs = lineItem?.expiryTime ? Date.parse(lineItem.expiryTime) : 0;
    const autoRenewEnabled = Boolean(lineItem?.autoRenewingPlan?.autoRenewEnabled);
    const userDoc = usersSnap.docs[0];
    const isActive = ["SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"].includes(subState)
        && (expiryMs <= 0 || expiryMs > Date.now());
    const nextStatus = (() => {
        if (nType === 12 || subState === "SUBSCRIPTION_STATE_REVOKED")
            return "revoked";
        if (nType === 13 || subState === "SUBSCRIPTION_STATE_EXPIRED")
            return "expired";
        if (nType === 5 || subState === "SUBSCRIPTION_STATE_ON_HOLD")
            return "on_hold";
        if (nType === 10 || subState === "SUBSCRIPTION_STATE_PAUSED")
            return "paused";
        if (nType === 6 || subState === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD")
            return "grace";
        if (nType === 3 && !isActive)
            return "cancelled";
        if (isActive)
            return autoRenewEnabled ? "autopay_active" : "active";
        return "expired";
    })();
    await userDoc.ref.set({
        isSubscribed: isActive,
        isTrialActive: nType === 2 ? false : Boolean(userDoc.get("isTrialActive") && isActive),
        subscriptionStatus: nextStatus,
        autoRenewEnabled,
        isAutoPay: autoRenewEnabled,
        cancelAtCycleEnd: !autoRenewEnabled && isActive,
        ...(expiryMs > 0 ? {
            expiresAtMillis: expiryMs,
            planExpiresAt: firestore_1.Timestamp.fromMillis(expiryMs),
            subscriptionExpiresAt: firestore_1.Timestamp.fromMillis(expiryMs),
        } : {}),
        ...(!isActive ? {
            planId: "free",
            planName: "Free Plan",
            activePlanId: "free",
            activePlanName: "Free Plan",
            planValidityDays: 0,
            dailyPlanQuota: 3,
        } : {}),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    if ((nType === 2 || nType === 4) && isActive && playSub.latestOrderId) {
        const userPlanId = String(userDoc.get("activePlanId") || userDoc.get("planId") || "").trim();
        const userPlanName = String(userDoc.get("activePlanName") || userDoc.get("planName") || "Pro Studio").trim();
        const userEmail = normalizeEmail(userDoc.get("email"));
        const authPlan = userPlanId ? await loadAuthoritativePlan(userPlanId).catch(() => null) : null;
        const offerId = String(lineItem?.offerDetails?.offerId || "");
        const isTrialEvent = Boolean((nType === 4 && offerId && authPlan?.googlePlayTrialOfferId && offerId === authPlan.googlePlayTrialOfferId) ||
            (nType === 4 && offerId.toLowerCase().includes("trial")));
        const grossPaid = isTrialEvent
            ? Number(authPlan?.trialFeeInr || 0)
            : Number(authPlan?.recurringPriceInr || authPlan?.priceInr || 0);
        const renTxId = `tx_gp_${isTrialEvent ? "tr" : "ren"}_${sha256Hex(playSub.latestOrderId).slice(0, 18)}`;
        await userDoc.ref.collection("transactions").doc(renTxId).set({
            txId: renTxId,
            type: "subscription",
            gateway: "google_play",
            planId: userPlanId,
            planName: userPlanName,
            productId: String(lineItem?.productId || subNotif?.subscriptionId || ""),
            billingType: "autopay",
            amountInr: grossPaid,
            status: "SUCCESS",
            purchaseToken,
            orderId: playSub.latestOrderId,
            isTrial: isTrialEvent,
            isRenewal: !isTrialEvent,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        await db.collection("payment_records").doc(renTxId).set({
            paymentId: playSub.latestOrderId,
            orderId: playSub.latestOrderId,
            subscriptionId: playSub.latestOrderId,
            userId: userDoc.id,
            userEmail,
            planId: userPlanId,
            planName: userPlanName,
            amountInr: grossPaid,
            status: "successful",
            gateway: "google_play",
            type: "subscription",
            isTrial: isTrialEvent,
            isRenewal: !isTrialEvent,
            purchaseToken,
            verificationMethod: "google_play_rtdn",
            createdAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        if (grossPaid > 0) {
            await creditReferralCommissionForVerifiedPayment({
                payerUid: userDoc.id,
                payerEmail: userEmail,
                orderId: playSub.latestOrderId,
                purchaseToken,
                plan: authPlan,
                planIdFallback: userPlanId,
                planNameFallback: userPlanName,
                grossAmountPaid: grossPaid,
                source: isTrialEvent ? "TRIAL" : "RENEWAL",
            }).catch((err) => {
                console.warn("playRtdnWebhook referral commission warning:", err);
            });
        }
    }
    res.status(200).json({ ok: true, nextStatus });
});
// ============================================================================
// 4. ADMIN RESET TRIAL ELIGIBILITY (Deletes trial_usage/{emailHash} + Audit)
// ============================================================================
exports.adminResetTrialEligibility = (0, https_1.onCall)({ region: REGION, cors: true }, async (request) => {
    const caller = await verifyAdminCallerLocal(request);
    const payload = (request.data || {});
    const targetUid = String(payload.targetUid || "").trim();
    let email = normalizeEmail(payload.targetEmail);
    const reason = String(payload.reason || "Admin reset introductory trial eligibility").trim().slice(0, 240);
    const db = getDb();
    if (!email && isSafeDocId(targetUid)) {
        const userSnap = await db.collection("users").doc(targetUid).get();
        email = normalizeEmail(userSnap.get("email"));
    }
    if (!email) {
        throw new https_1.HttpsError("invalid-argument", "Target user email or valid UID is required.");
    }
    const emailHash = sha256Hex(email);
    await db.collection("trial_usage").doc(emailHash).delete().catch(() => { });
    if (isSafeDocId(targetUid)) {
        const userRef = db.collection("users").doc(targetUid);
        const snap = await userRef.get();
        if (snap.exists) {
            await userRef.set({
                hasUsedTrial: false,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
        }
    }
    await db.collection("admin_audit_logs").add({
        action: "admin_reset_trial",
        targetId: targetUid || emailHash,
        adminUid: caller.uid,
        adminEmail: caller.email,
        mode: "n/a",
        summary: `Reset introductory trial eligibility for ${email}. Reason: ${reason}`,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    return {
        ok: true,
        email,
        emailHash,
        message: `Introductory trial reset for ${email}.`,
    };
});
// ============================================================================
// 5. ADMIN GIFT SUBSCRIPTION (Never touches trial_usage/{emailHash})
// ============================================================================
exports.adminGiftSubscription = (0, https_1.onCall)({ region: REGION, cors: true }, async (request) => {
    const caller = await verifyAdminCallerLocal(request);
    const payload = (request.data || {});
    const targetUid = String(payload.targetUid || "").trim();
    const planId = String(payload.planId || "").trim();
    const rawDuration = Number(payload.durationDays ?? 0);
    const rawAiCredits = payload.aiCredits !== undefined && payload.aiCredits !== null && payload.aiCredits !== ""
        ? Number(payload.aiCredits)
        : null;
    const note = String(payload.note || "Gifted by Admin").trim().slice(0, 280);
    if (!isSafeDocId(targetUid)) {
        throw new https_1.HttpsError("invalid-argument", "Valid targetUid is required.");
    }
    const db = getDb();
    const userRef = db.collection("users").doc(targetUid);
    const userSnap = await userRef.get();
    if (!userSnap.exists) {
        throw new https_1.HttpsError("not-found", "Target user profile not found.");
    }
    const plan = planId ? await loadAuthoritativePlan(planId) : null;
    const durationDays = Number.isFinite(rawDuration) && rawDuration >= 1
        ? Math.min(3650, Math.round(rawDuration))
        : Math.max(1, Math.round(plan?.durationDays || 30));
    const aiCreditsToAdd = rawAiCredits !== null && Number.isFinite(rawAiCredits) && rawAiCredits >= 0
        ? Math.min(500000, Math.round(rawAiCredits))
        : Math.max(0, Math.round(plan?.aiCredits || 0));
    const dailyCredits = Math.max(3, Math.round(plan?.dailyCredits || 40));
    const resolvedPlanId = plan?.id || planId || `gift_${durationDays}d`;
    const resolvedPlanName = plan?.name || `Gifted Pro (${durationDays} Days)`;
    const nowMs = Date.now();
    const expiresAtMillis = nowMs + durationDays * DAY_MS;
    const userEmail = normalizeEmail(userSnap.get("email"));
    const userName = `${String(userSnap.get("firstName") || "")} ${String(userSnap.get("lastName") || "")}`.trim() || "Creator";
    const txId = `tx_gift_${nowMs}_${crypto.randomBytes(3).toString("hex")}`;
    await db.runTransaction(async (tx) => {
        const freshUser = await tx.get(userRef);
        const prev = freshUser.data() || {};
        const prevAi = Number(prev.aiCreditsRemaining || 0);
        const prevDaily = Number(prev.dailyFreeCredits || 0);
        // Strictly do NOT modify trial_usage/{emailHash} or hasUsedTrial!
        tx.set(userRef, {
            isSubscribed: true,
            isTrialActive: false,
            subscriptionStatus: "ACTIVE",
            activeGateway: "ADMIN_GIFT",
            billingSource: "ADMIN_GIFT",
            autoRenewEnabled: false,
            isAutoPay: false,
            cancelAtCycleEnd: false,
            planId: resolvedPlanId,
            planName: resolvedPlanName,
            activePlanId: resolvedPlanId,
            activePlanName: resolvedPlanName,
            planValidityDays: durationDays,
            startedAtMillis: nowMs,
            expiresAtMillis,
            planExpiresAt: firestore_1.Timestamp.fromMillis(expiresAtMillis),
            subscriptionExpiresAt: firestore_1.Timestamp.fromMillis(expiresAtMillis),
            dailyPlanQuota: dailyCredits,
            dailyFreeCredits: Math.max(prevDaily, dailyCredits),
            aiCreditsRemaining: prevAi + aiCreditsToAdd,
            giftNote: note,
            giftedBy: caller.email,
            giftedAtMillis: nowMs,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        tx.set(userRef.collection("transactions").doc(txId), {
            txId,
            type: "GIFT",
            gateway: "ADMIN_GIFT",
            planId: resolvedPlanId,
            planName: resolvedPlanName,
            productId: resolvedPlanId,
            billingType: "gift",
            durationDays,
            amount: 0,
            amountInr: 0,
            aiCreditsGranted: aiCreditsToAdd,
            status: "SUCCESS",
            note,
            giftedBy: caller.email,
            isTrial: false,
            isRenewal: false,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        tx.set(db.collection("payment_records").doc(txId), {
            subscriptionId: txId,
            paymentId: txId,
            orderId: txId,
            userId: targetUid,
            userName,
            userEmail,
            planId: resolvedPlanId,
            planName: resolvedPlanName,
            durationDays,
            baseAmountInr: 0,
            gstAmountInr: 0,
            amountInr: 0,
            creditsGranted: dailyCredits,
            aiCreditsGranted: aiCreditsToAdd,
            mode: "gift",
            status: "successful",
            gateway: "ADMIN_GIFT",
            type: "GIFT",
            note,
            adminNote: `Gifted by ${caller.email}: ${note}`,
            verificationMethod: "admin_gift",
            createdAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
    });
    await db.collection("users").doc(targetUid).collection("notifications").add({
        title: "You Received a Gifted Pro Plan!",
        message: `${resolvedPlanName} is now active for ${durationDays} days${aiCreditsToAdd > 0 ? ` (+${aiCreditsToAdd} AI Credits)` : ""}. ${note}`,
        category: "subscription",
        read: false,
        sentBy: caller.email,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    }).catch(() => { });
    await db.collection("admin_audit_logs").add({
        action: "admin_gift_subscription",
        targetId: targetUid,
        adminUid: caller.uid,
        adminEmail: caller.email,
        mode: "gift",
        summary: `Gifted ${resolvedPlanName} (${durationDays}d, +${aiCreditsToAdd} AI credits) to ${userEmail || targetUid}. Note: ${note}`,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    return {
        ok: true,
        targetUid,
        txId,
        planId: resolvedPlanId,
        planName: resolvedPlanName,
        durationDays,
        aiCreditsAdded: aiCreditsToAdd,
        expiresAtMillis,
        message: `Gifted ${resolvedPlanName} for ${durationDays} days to ${userEmail || targetUid}.`,
    };
});
// ============================================================================
// 6. ADMIN REVOKE GIFTED SUBSCRIPTION
// ============================================================================
exports.adminRevokeGiftSubscription = (0, https_1.onCall)({ region: REGION, cors: true }, async (request) => {
    const caller = await verifyAdminCallerLocal(request);
    const payload = (request.data || {});
    const targetUid = String(payload.targetUid || "").trim();
    const reason = String(payload.reason || "Gifted subscription revoked by Admin").trim().slice(0, 280);
    if (!isSafeDocId(targetUid)) {
        throw new https_1.HttpsError("invalid-argument", "Valid targetUid is required.");
    }
    const db = getDb();
    const userRef = db.collection("users").doc(targetUid);
    const userSnap = await userRef.get();
    if (!userSnap.exists) {
        throw new https_1.HttpsError("not-found", "Target user profile not found.");
    }
    const gw = String(userSnap.get("activeGateway") || userSnap.get("billingSource") || "").toUpperCase();
    if (gw !== "ADMIN_GIFT") {
        throw new https_1.HttpsError("failed-precondition", "This user's active plan is not an Admin Gift.");
    }
    const nowMs = Date.now();
    const userEmail = normalizeEmail(userSnap.get("email"));
    await userRef.set({
        isSubscribed: false,
        isTrialActive: false,
        subscriptionStatus: "expired",
        activeGateway: "",
        billingSource: "",
        autoRenewEnabled: false,
        isAutoPay: false,
        cancelAtCycleEnd: false,
        planId: "free",
        planName: "Free Plan",
        activePlanId: "free",
        activePlanName: "Free Plan",
        planValidityDays: 0,
        dailyPlanQuota: 3,
        expiresAtMillis: nowMs,
        planExpiresAt: firestore_1.Timestamp.fromMillis(nowMs),
        subscriptionExpiresAt: firestore_1.Timestamp.fromMillis(nowMs),
        giftRevokedBy: caller.email,
        giftRevokedAtMillis: nowMs,
        giftRevokeReason: reason,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    await db.collection("admin_audit_logs").add({
        action: "admin_revoke_gift",
        targetId: targetUid,
        adminUid: caller.uid,
        adminEmail: caller.email,
        mode: "gift",
        summary: `Revoked gifted plan for ${userEmail || targetUid}. Reason: ${reason}`,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    return {
        ok: true,
        targetUid,
        message: `Gifted plan revoked for ${userEmail || targetUid}.`,
    };
});
//# sourceMappingURL=billing.js.map