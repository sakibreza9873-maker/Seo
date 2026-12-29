import * as admin from "firebase-admin";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getAuth } from "firebase-admin/auth";
import { getMessaging, MulticastMessage } from "firebase-admin/messaging";
import { HttpsError, onCall, CallableRequest } from "firebase-functions/v2/https";
import * as crypto from "node:crypto";

const DATABASE_ID = "ai-studio-android-minesafa-85ea945e-56c9-46a3-bfd1-309b1f02e108";
const REGION = "us-central1";
const SUPER_ADMIN_EMAILS = new Set([
  "meetfreeblog@gmail.com",
  "sakibreza9873@gmail.com",
]);

if (admin.apps.length === 0) {
  admin.initializeApp();
}

const db = getFirestore(admin.app(), DATABASE_ID);
const auth = getAuth(admin.app());
const messaging = getMessaging(admin.app());

function sha256Hex(input: string): string {
  return crypto.createHash("sha256").update(input.trim().toLowerCase(), "utf8").digest("hex");
}

function normalizeEmail(email: unknown): string {
  return typeof email === "string" ? email.trim().toLowerCase() : "";
}

function isSafeDocId(id: string): boolean {
  return typeof id === "string" && id.length >= 1 && id.length <= 128 && /^[a-zA-Z0-9_-]+$/.test(id);
}

async function verifyAdminCaller(request: CallableRequest<unknown>): Promise<{ uid: string; email: string }> {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Admin authentication required.");
  }
  const uid = String(request.auth.uid || "").trim();
  const tokenEmail = normalizeEmail(request.auth.token?.email);
  const emailVerified = request.auth.token?.email_verified === true;

  if (tokenEmail && emailVerified && SUPER_ADMIN_EMAILS.has(tokenEmail)) {
    return { uid, email: tokenEmail };
  }

  try {
    const adminDoc = await db.collection("admins").doc(uid).get();
    if (adminDoc.exists) {
      const role = String(adminDoc.get("role") || "");
      if (role === "super_admin" || role === "moderator") {
        return { uid, email: tokenEmail || String(adminDoc.get("email") || uid) };
      }
    }
  } catch (err: unknown) {
    const msg = (err as Error)?.message || String(err);
    console.warn("verifyAdminCaller Firestore lookup warning:", msg);
    throw new HttpsError("failed-precondition", `Admin role lookup failed: ${msg}`);
  }

  throw new HttpsError(
    "permission-denied",
    "Caller is not authorized as a SKRIPZO administrator."
  );
}

async function writeAdminAuditLog(params: {
  action: string;
  targetId?: string;
  adminUid: string;
  adminEmail: string;
  summary: string;
}) {
  try {
    await db.collection("admin_audit_logs").add({
      action: params.action.slice(0, 80),
      targetId: (params.targetId || "").slice(0, 160),
      adminUid: params.adminUid,
      adminEmail: params.adminEmail.slice(0, 120),
      mode: "n/a",
      summary: params.summary.slice(0, 400),
      createdAt: FieldValue.serverTimestamp(),
    });
  } catch (err) {
    console.warn("Audit log write warning:", err);
  }
}

async function deleteQueryDocs(
  queryRef: FirebaseFirestore.Query,
  useRecursive = false
): Promise<number> {
  let count = 0;
  while (true) {
    const snap = await queryRef.limit(400).get();
    if (snap.empty) break;
    if (useRecursive) {
      for (const doc of snap.docs) {
        await db.recursiveDelete(doc.ref);
        count++;
      }
    } else {
      const batch = db.batch();
      for (const doc of snap.docs) {
        batch.delete(doc.ref);
        count++;
      }
      await batch.commit();
    }
    if (snap.size < 400) break;
  }
  return count;
}

function normalizeTxnStatus(rawStatus: unknown): "SUCCESS" | "PENDING" | "FAILED" | "CANCELLED" {
  const s = String(rawStatus || "").trim().toUpperCase();
  if (s === "SUCCESS" || s === "SUCCESSFUL" || s === "VERIFIED" || s === "PAID" || s === "CAPTURED") {
    return "SUCCESS";
  }
  if (s === "FAILED" || s === "ERROR" || s === "PAYMENT_FAILED") {
    return "FAILED";
  }
  if (s === "CANCELLED" || s === "CANCELED" || s === "USER_CANCELLED") {
    return "CANCELLED";
  }
  return "PENDING";
}

function normalizeTxnGateway(data: FirebaseFirestore.DocumentData): "google_play" | "admin_gift" {
  const gw = String(data.gateway || "").trim().toLowerCase();
  if (gw === "admin_gift" || gw === "gift") return "admin_gift";
  return "google_play";
}

function normalizeTxnType(data: FirebaseFirestore.DocumentData): "subscription" | "gift" {
  const t = String(data.type || "").trim().toLowerCase();
  if (t === "gift") return "gift";
  return "subscription";
}

function extractCreatedAtMillis(data: FirebaseFirestore.DocumentData): number {
  const ts = data.createdAt || data.updatedAt;
  if (ts && typeof ts.toMillis === "function") return ts.toMillis();
  if (ts && typeof ts.seconds === "number") return ts.seconds * 1000;
  if (typeof ts === "number") return ts;
  return 0;
}

// ============================================================================
// 1. HARD DELETE USER ACCOUNT (Auth + Firestore + Subcollections + Linked Docs)
// ============================================================================
const ADMIN_DELETE_PIN_FALLBACK = "9826";

async function safeDeleteQuery(
  label: string,
  queryBuilder: () => FirebaseFirestore.Query,
  useRecursive: boolean,
  deletedCounts: Record<string, number>,
  collectionsCleared: Set<string>,
  warnings: string[]
): Promise<number> {
  try {
    const count = await deleteQueryDocs(queryBuilder(), useRecursive);
    if (count > 0) {
      deletedCounts[label] = (deletedCounts[label] || 0) + count;
      collectionsCleared.add(label);
    }
    return count;
  } catch (err: unknown) {
    const msg = (err as Error)?.message || String(err);
    console.warn(`adminDeleteUser query warning [${label}]:`, msg);
    warnings.push(`${label}: ${msg.slice(0, 140)}`);
    return 0;
  }
}

async function deleteKnownUserSubcollectionsFallback(
  userRef: FirebaseFirestore.DocumentReference,
  warnings: string[]
): Promise<number> {
  const knownSubs = [
    "transactions",
    "referrals",
    "credit_logs",
    "sessions",
    "wallet_ledger_chain",
    "project_backups",
    "notifications",
    "scripts",
    "notes",
  ];
  let total = 0;
  for (const subName of knownSubs) {
    try {
      total += await deleteQueryDocs(userRef.collection(subName));
    } catch (err: unknown) {
      warnings.push(`users/{uid}/${subName}: ${(err as Error)?.message || String(err)}`);
    }
  }
  try {
    await userRef.delete();
    total += 1;
  } catch (err: unknown) {
    warnings.push(`users/{uid}: ${(err as Error)?.message || String(err)}`);
  }
  return total;
}

export const adminDeleteUser = onCall({ region: REGION, cors: true }, async (request) => {
  try {
    const caller = await verifyAdminCaller(request);
    const payload = (request.data || {}) as Record<string, unknown>;
    const targetUid = String(payload.targetUid || "").trim();
    const adminPin = String(payload.adminPin ?? payload.confirmPin ?? "").trim();
    const alsoBlockEmail = payload.alsoBlockEmail === true;
    const alsoResetTrial = payload.alsoResetTrial === true;
    const reason = String(payload.reason || "Account permanently deleted by administrator").trim().slice(0, 300);

    if (!isSafeDocId(targetUid)) {
      throw new HttpsError("invalid-argument", "Valid targetUid is required.");
    }
    if (targetUid === caller.uid) {
      throw new HttpsError("failed-precondition", "Administrators cannot delete their own signed-in account.");
    }

    const expectedPin = String(process.env.ADMIN_DELETE_PIN || ADMIN_DELETE_PIN_FALLBACK).trim();
    if (adminPin !== expectedPin) {
      throw new HttpsError("permission-denied", "Invalid Admin PIN.");
    }

    const warnings: string[] = [];
    const deletedCounts: Record<string, number> = {};
    const collectionsCleared = new Set<string>();

    const userRef = db.collection("users").doc(targetUid);
    let userExists = false;
    const rawInputEmail = String(payload.targetEmail || "").trim();
    let resolvedEmail = normalizeEmail(rawInputEmail);
    let rawProfileEmail = "";
    let storedReferralCode = "";
    try {
      const userSnap = await userRef.get();
      userExists = userSnap.exists;
      if (userSnap.exists) {
        rawProfileEmail = String(userSnap.get("email") || "").trim();
        if (!resolvedEmail) {
          resolvedEmail = normalizeEmail(rawProfileEmail);
        }
        storedReferralCode = String(userSnap.get("referralCode") || "").trim();
      }
    } catch (err: unknown) {
      const msg = (err as Error)?.message || String(err);
      warnings.push(`userRead: ${msg.slice(0, 140)}`);
    }
    const emailVariants = Array.from(new Set([resolvedEmail, rawInputEmail, rawProfileEmail].filter(Boolean)));

    // Count user transactions prior to delete for reporting
    let userTxPreCount = 0;
    try {
      const userTxSnap = await userRef.collection("transactions").get();
      userTxPreCount = userTxSnap.size;
    } catch (err: unknown) {
      warnings.push(`userTxCount: ${(err as Error)?.message || String(err)}`);
    }

    let txDeleted = userTxPreCount;
    let referralsDeleted = 0;
    let deletedDocsCount = 0;

    // 1. Delete Firebase Auth account safely
    let authDeleted = false;
    try {
      const authUser = await auth.getUser(targetUid);
      if (!resolvedEmail && authUser.email) {
        resolvedEmail = normalizeEmail(authUser.email);
      }
      await auth.deleteUser(targetUid);
      authDeleted = true;
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code || "";
      const msg = (err as Error)?.message || String(err);
      if (code === "auth/user-not-found") {
        authDeleted = false;
      } else {
        warnings.push(`authDelete (${code || "err"}): ${msg.slice(0, 160)}`);
      }
    }

    // 2. Delete users/{uid} + all nested subcollections (recursiveDelete with safe fallback)
    try {
      await db.recursiveDelete(userRef);
      const count = (userExists ? 1 : 0) + userTxPreCount;
      deletedDocsCount += count;
      if (count > 0 || userExists) {
        deletedCounts["users"] = (deletedCounts["users"] || 0) + count;
        collectionsCleared.add("users");
      }
    } catch (err: unknown) {
      const msg = (err as Error)?.message || String(err);
      console.warn("adminDeleteUser recursiveDelete failed, running manual fallback:", msg);
      warnings.push(`recursiveDelete fallback: ${msg.slice(0, 140)}`);
      const fallbackCount = await deleteKnownUserSubcollectionsFallback(userRef, warnings);
      deletedDocsCount += fallbackCount;
      if (fallbackCount > 0) {
        deletedCounts["users"] = (deletedCounts["users"] || 0) + fallbackCount;
        collectionsCleared.add("users");
      }
    }

    // 3. Delete all linked global collections with independent safe try/catch per query
    const payUidDel = await safeDeleteQuery(
      "payment_records",
      () => db.collection("payment_records").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += payUidDel;
    txDeleted += payUidDel;
    if (resolvedEmail) {
      const payEmailDel = await safeDeleteQuery(
        "payment_records",
        () => db.collection("payment_records").where("userEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      deletedDocsCount += payEmailDel;
      txDeleted += payEmailDel;
    }

    const txGlobalDel = await safeDeleteQuery(
      "transactions",
      () => db.collection("transactions").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += txGlobalDel;
    txDeleted += txGlobalDel;
    if (resolvedEmail) {
      const txEmailDel = await safeDeleteQuery(
        "transactions",
        () => db.collection("transactions").where("userEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      deletedDocsCount += txEmailDel;
      txDeleted += txEmailDel;
    }

    const billingTxDel = await safeDeleteQuery(
      "billing_transactions",
      () => db.collection("billing_transactions").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += billingTxDel;
    txDeleted += billingTxDel;
    if (resolvedEmail) {
      const btxEmailDel = await safeDeleteQuery(
        "billing_transactions",
        () => db.collection("billing_transactions").where("userEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      deletedDocsCount += btxEmailDel;
      txDeleted += btxEmailDel;
    }

    const billingTxShortDel = await safeDeleteQuery(
      "billing_tx",
      () => db.collection("billing_tx").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += billingTxShortDel;
    txDeleted += billingTxShortDel;
    if (resolvedEmail) {
      const btxShortEmailDel = await safeDeleteQuery(
        "billing_tx",
        () => db.collection("billing_tx").where("userEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      deletedDocsCount += btxShortEmailDel;
      txDeleted += btxShortEmailDel;
    }

    const paymentsDel = await safeDeleteQuery(
      "payments",
      () => db.collection("payments").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += paymentsDel;
    txDeleted += paymentsDel;
    if (resolvedEmail) {
      const payEmailGlobalDel = await safeDeleteQuery(
        "payments",
        () => db.collection("payments").where("userEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      deletedDocsCount += payEmailGlobalDel;
      txDeleted += payEmailGlobalDel;
    }

    const subOrdDel = await safeDeleteQuery(
      "subscription_orders",
      () => db.collection("subscription_orders").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += subOrdDel;
    txDeleted += subOrdDel;

    deletedDocsCount += await safeDeleteQuery(
      "credit_logs",
      () => db.collection("credit_logs").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );

    deletedDocsCount += await safeDeleteQuery(
      "sessions",
      () => db.collection("sessions").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );

    deletedDocsCount += await safeDeleteQuery(
      "refund_requests",
      () => db.collection("refund_requests").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "verified_reviews",
      () => db.collection("verified_reviews").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );

    referralsDeleted += await safeDeleteQuery(
      "referral_codes",
      () => db.collection("referral_codes").where("ownerUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    referralsDeleted += await safeDeleteQuery(
      "referral_codes",
      () => db.collection("referral_codes").where("uid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    if (storedReferralCode) {
      try {
        const codeRef = db.collection("referral_codes").doc(storedReferralCode);
        const codeSnap = await codeRef.get();
        if (codeSnap.exists && String(codeSnap.get("ownerUid") || codeSnap.get("uid") || "") === targetUid) {
          await codeRef.delete();
          referralsDeleted += 1;
          deletedCounts["referral_codes"] = (deletedCounts["referral_codes"] || 0) + 1;
          collectionsCleared.add("referral_codes");
        }
      } catch (err: unknown) {
        warnings.push(`referral_codes/${storedReferralCode}: ${(err as Error)?.message || String(err)}`);
      }
    }
    referralsDeleted += await safeDeleteQuery(
      "referral_rewards",
      () => db.collection("referral_rewards").where("referrerUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    referralsDeleted += await safeDeleteQuery(
      "referral_rewards",
      () => db.collection("referral_rewards").where("refereeUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    referralsDeleted += await safeDeleteQuery(
      "referral_rewards",
      () => db.collection("referral_rewards").where("referredUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    referralsDeleted += await safeDeleteQuery(
      "referrals",
      () => db.collection("referrals").where("referrerUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    referralsDeleted += await safeDeleteQuery(
      "referrals",
      () => db.collection("referrals").where("refereeUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    referralsDeleted += await safeDeleteQuery(
      "referrals",
      () => db.collection("referrals").where("referredUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    if (resolvedEmail) {
      referralsDeleted += await safeDeleteQuery(
        "referral_rewards",
        () => db.collection("referral_rewards").where("referrerEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      referralsDeleted += await safeDeleteQuery(
        "referral_rewards",
        () => db.collection("referral_rewards").where("referredEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      referralsDeleted += await safeDeleteQuery(
        "referrals",
        () => db.collection("referrals").where("referrerEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
      referralsDeleted += await safeDeleteQuery(
        "referrals",
        () => db.collection("referrals").where("referredEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
    }
    deletedDocsCount += referralsDeleted;

    deletedDocsCount += await safeDeleteQuery(
      "promo_redemptions",
      () => db.collection("promo_redemptions").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "withdrawal_requests",
      () => db.collection("withdrawal_requests").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "withdrawals",
      () => db.collection("withdrawals").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    if (resolvedEmail) {
      deletedDocsCount += await safeDeleteQuery(
        "withdrawals",
        () => db.collection("withdrawals").where("userEmail", "==", resolvedEmail),
        false, deletedCounts, collectionsCleared, warnings
      );
    }
    deletedDocsCount += await safeDeleteQuery(
      "unbind_requests",
      () => db.collection("unbind_requests").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "help_support_tickets",
      () => db.collection("help_support_tickets").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "team_memberships",
      () => db.collection("team_memberships").where("ownerUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "team_memberships",
      () => db.collection("team_memberships").where("memberUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "team_access_codes",
      () => db.collection("team_access_codes").where("ownerUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "device_bindings",
      () => db.collection("device_bindings").where("boundUid", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    deletedDocsCount += await safeDeleteQuery(
      "device_bindings",
      () => db.collection("device_bindings").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );
    for (const ev of emailVariants) {
      deletedDocsCount += await safeDeleteQuery(
        "device_bindings",
        () => db.collection("device_bindings").where("email", "==", ev),
        false, deletedCounts, collectionsCleared, warnings
      );
      deletedDocsCount += await safeDeleteQuery(
        "credit_logs",
        () => db.collection("credit_logs").where("userEmail", "==", ev),
        false, deletedCounts, collectionsCleared, warnings
      );
      deletedDocsCount += await safeDeleteQuery(
        "withdrawal_requests",
        () => db.collection("withdrawal_requests").where("userEmail", "==", ev),
        false, deletedCounts, collectionsCleared, warnings
      );
    }
    deletedDocsCount += await safeDeleteQuery(
      "security_tamper_alerts",
      () => db.collection("security_tamper_alerts").where("userId", "==", targetUid),
      false, deletedCounts, collectionsCleared, warnings
    );

    // 4. Optional trial reset
    let trialReset = false;
    if (alsoResetTrial && resolvedEmail) {
      try {
        const emailHash = sha256Hex(resolvedEmail);
        const trialSnap = await db.collection("trial_usage").doc(emailHash).get();
        if (trialSnap.exists) {
          await db.collection("trial_usage").doc(emailHash).delete();
          deletedDocsCount += 1;
          deletedCounts["trial_usage"] = 1;
          collectionsCleared.add("trial_usage");
          trialReset = true;
        }
      } catch (err: unknown) {
        warnings.push(`trial_usage: ${(err as Error)?.message || String(err)}`);
      }
    }

    // 5. Optional email block
    let emailBlocked = false;
    try {
      if (alsoBlockEmail && resolvedEmail) {
        const emailHash = sha256Hex(resolvedEmail);
        const blockPayload = {
          uid: targetUid,
          email: resolvedEmail,
          emailHash,
          blocked: true,
          permanentAfterDelete: true,
          reason,
          blockedBy: caller.email,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        };
        await db.collection("blocked_users").doc(emailHash).set(blockPayload, { merge: true });
        await db.collection("blocked_users").doc(targetUid).set(blockPayload, { merge: true });
        emailBlocked = true;
      } else {
        await db.collection("blocked_users").doc(targetUid).delete().catch(() => {});
        if (resolvedEmail) {
          await db.collection("blocked_users").doc(sha256Hex(resolvedEmail)).delete().catch(() => {});
        }
      }
    } catch (err: unknown) {
      warnings.push(`blocked_users: ${(err as Error)?.message || String(err)}`);
    }

    // 6. Verify user doc is gone
    let verifiedGone = true;
    try {
      const verifySnap = await userRef.get();
      verifiedGone = !verifySnap.exists;
    } catch (err: unknown) {
      warnings.push(`verifyGone: ${(err as Error)?.message || String(err)}`);
    }

    await writeAdminAuditLog({
      action: "admin_delete_user",
      targetId: targetUid,
      adminUid: caller.uid,
      adminEmail: caller.email,
      summary: `Deleted user ${resolvedEmail || targetUid} (authDeleted=${authDeleted}, docsCleaned=${deletedDocsCount}, txDeleted=${txDeleted}, referralsDeleted=${referralsDeleted}, emailBlocked=${emailBlocked}, trialReset=${trialReset}, warnings=${warnings.length}).`,
    });

    return {
      success: true,
      ok: true,
      deletedUid: targetUid,
      email: resolvedEmail,
      authDeleted,
      deletedDocsCount,
      collectionsCleared: Array.from(collectionsCleared),
      deletedCounts,
      warnings,
      txDeleted,
      referralsDeleted,
      trialReset,
      emailBlocked,
      verifiedGone,
    };
  } catch (err: unknown) {
    if (err instanceof HttpsError) throw err;
    const msg = (err as Error)?.message || String(err) || "Unexpected server error during user deletion.";
    console.error("adminDeleteUser fatal error:", err);
    throw new HttpsError("failed-precondition", `Delete failed: ${msg}`);
  }
});

// ============================================================================
// 2. BLOCK / UNBLOCK USER (Auth Disable + Revoke Tokens + blocked_users + sessions)
// ============================================================================
export const adminBlockUser = onCall({ region: REGION, cors: true }, async (request) => {
  const caller = await verifyAdminCaller(request);
  const payload = (request.data || {}) as Record<string, unknown>;
  const targetUid = String(payload.targetUid || "").trim();
  const reason = String(payload.reason || "").trim().slice(0, 300);

  if (!isSafeDocId(targetUid)) {
    throw new HttpsError("invalid-argument", "Valid targetUid is required.");
  }
  if (targetUid === caller.uid) {
    throw new HttpsError("failed-precondition", "Administrators cannot block their own account.");
  }
  if (reason.length < 3) {
    throw new HttpsError("invalid-argument", "Please provide a clear block reason (minimum 3 characters).");
  }

  const userRef = db.collection("users").doc(targetUid);
  const userSnap = await userRef.get();
  let resolvedEmail = normalizeEmail(payload.targetEmail || userSnap.get("email"));

  let authDisabled = false;
  try {
    const authUser = await auth.getUser(targetUid);
    if (!resolvedEmail && authUser.email) {
      resolvedEmail = normalizeEmail(authUser.email);
    }
    await auth.updateUser(targetUid, { disabled: true });
    await auth.revokeRefreshTokens(targetUid);
    authDisabled = true;
  } catch (err: unknown) {
    const code = (err as { code?: string })?.code || "";
    if (code !== "auth/user-not-found") {
      throw new HttpsError("internal", `Failed to disable Firebase Auth user: ${(err as Error).message}`);
    }
  }

  const blockDoc: Record<string, unknown> = {
    uid: targetUid,
    email: resolvedEmail,
    blocked: true,
    permanentAfterDelete: false,
    reason,
    blockedBy: caller.email,
    updatedAt: FieldValue.serverTimestamp(),
    createdAt: FieldValue.serverTimestamp(),
  };

  await db.collection("blocked_users").doc(targetUid).set(blockDoc, { merge: true });
  if (resolvedEmail) {
    const emailHash = sha256Hex(resolvedEmail);
    await db.collection("blocked_users").doc(emailHash).set({
      ...blockDoc,
      emailHash,
    }, { merge: true });
  }

  if (userSnap.exists) {
    await userRef.set({
      blocked: true,
      isBlocked: true,
      blockReason: reason,
      blockedBy: caller.email,
      blockedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });

    // Revoke active device sessions immediately
    const sessionsSnap = await userRef.collection("sessions").get();
    if (!sessionsSnap.empty) {
      const batch = db.batch();
      sessionsSnap.docs.forEach((doc) => {
        batch.set(doc.ref, { revoked: true }, { merge: true });
      });
      await batch.commit();
    }
  }

  await writeAdminAuditLog({
    action: "admin_block_user",
    targetId: targetUid,
    adminUid: caller.uid,
    adminEmail: caller.email,
    summary: `Blocked ${resolvedEmail || targetUid}. Reason: ${reason}`,
  });

  return {
    ok: true,
    targetUid,
    email: resolvedEmail,
    blocked: true,
    authDisabled,
    reason,
  };
});

export const adminUnblockUser = onCall({ region: REGION, cors: true }, async (request) => {
  const caller = await verifyAdminCaller(request);
  const payload = (request.data || {}) as Record<string, unknown>;
  const targetUid = String(payload.targetUid || "").trim();
  const note = String(payload.reason || "Unblocked by administrator").trim().slice(0, 300);

  if (!isSafeDocId(targetUid)) {
    throw new HttpsError("invalid-argument", "Valid targetUid is required.");
  }

  const userRef = db.collection("users").doc(targetUid);
  const userSnap = await userRef.get();
  let resolvedEmail = normalizeEmail(payload.targetEmail || userSnap.get("email"));

  let authReEnabled = false;
  try {
    const authUser = await auth.getUser(targetUid);
    if (!resolvedEmail && authUser.email) {
      resolvedEmail = normalizeEmail(authUser.email);
    }
    await auth.updateUser(targetUid, { disabled: false });
    authReEnabled = true;
  } catch (err: unknown) {
    const code = (err as { code?: string })?.code || "";
    if (code !== "auth/user-not-found") {
      throw new HttpsError("internal", `Failed to re-enable Firebase Auth user: ${(err as Error).message}`);
    }
  }

  await db.collection("blocked_users").doc(targetUid).delete().catch(() => {});
  if (resolvedEmail) {
    await db.collection("blocked_users").doc(sha256Hex(resolvedEmail)).delete().catch(() => {});
  }

  if (userSnap.exists) {
    await userRef.set({
      blocked: false,
      isBlocked: false,
      blockReason: "",
      unblockedBy: caller.email,
      unblockedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  }

  await writeAdminAuditLog({
    action: "admin_unblock_user",
    targetId: targetUid,
    adminUid: caller.uid,
    adminEmail: caller.email,
    summary: `Unblocked ${resolvedEmail || targetUid}. Note: ${note}`,
  });

  return {
    ok: true,
    targetUid,
    email: resolvedEmail,
    blocked: false,
    authReEnabled,
  };
});

// ============================================================================
// 3. FILTERED BULK TRANSACTION PURGE (With Active Subscription Token Guard)
// ============================================================================
export const adminPurgeTransactions = onCall({ region: REGION, cors: true }, async (request) => {
  try {
    const caller = await verifyAdminCaller(request);
    const payload = (request.data || {}) as Record<string, unknown>;
    const adminPin = String(payload.adminPin ?? payload.confirmPin ?? "").trim();
    const protectActiveSubscriptions = payload.protectActiveSubscriptions !== false;
    const selectedDocPaths = Array.isArray(payload.selectedDocPaths)
      ? payload.selectedDocPaths.map((p) => String(p || "").trim()).filter(Boolean)
      : [];
    const filters = (payload.filters || {}) as Record<string, unknown>;

    const expectedPin = String(process.env.ADMIN_DELETE_PIN || ADMIN_DELETE_PIN_FALLBACK).trim();
    if (adminPin !== expectedPin) {
      throw new HttpsError("permission-denied", "Invalid Admin PIN.");
    }

    const warnings: string[] = [];
    const deletedCounts: Record<string, number> = {};

    // Collect protected active unexpired subscription tokens/payment IDs
    const protectedTokens = new Set<string>();
    const protectedPaymentIds = new Set<string>();
    const protectedSubscriptionIds = new Set<string>();

    if (protectActiveSubscriptions) {
      try {
        const nowMs = Date.now();
        const usersSnap = await db.collection("users").get();
        for (const uDoc of usersSnap.docs) {
          const u = uDoc.data();
          const expTs = u.planExpiresAt || u.subscriptionExpiresAt;
          const expMs = expTs && typeof expTs.toMillis === "function" ? expTs.toMillis() : 0;
          const planId = String(u.planId || "free").trim();
          const isActiveSub = (planId !== "free" && planId !== "" && expMs > nowMs) ||
            (u.isSubscribed === true && expMs > nowMs) ||
            (u.isAutoPay === true && (expMs === 0 || expMs > nowMs));
          if (isActiveSub) {
            if (typeof u.purchaseToken === "string" && u.purchaseToken.trim()) {
              protectedTokens.add(u.purchaseToken.trim());
            }
            if (typeof u.lastPaymentId === "string" && u.lastPaymentId.trim()) {
              protectedPaymentIds.add(u.lastPaymentId.trim());
            }
            if (typeof u.activeSubscriptionId === "string" && u.activeSubscriptionId.trim()) {
              protectedSubscriptionIds.add(u.activeSubscriptionId.trim());
            }
          }
        }
      } catch (err: unknown) {
        warnings.push(`protectedUsersScan: ${(err as Error)?.message || String(err)}`);
      }
    }

    function isDocProtected(data: FirebaseFirestore.DocumentData): boolean {
      if (!protectActiveSubscriptions) return false;
      const status = normalizeTxnStatus(data.status);
      if (status !== "SUCCESS") return false;
      const token = String(data.purchaseToken || "").trim();
      const pId = String(data.paymentId || data.orderId || "").trim();
      const subId = String(data.subscriptionId || "").trim();
      if (token && protectedTokens.has(token)) return true;
      if (pId && protectedPaymentIds.has(pId)) return true;
      if (subId && protectedSubscriptionIds.has(subId)) return true;
      return false;
    }

    const refsToDelete: FirebaseFirestore.DocumentReference[] = [];
    let skippedActiveCount = 0;

    if (selectedDocPaths.length > 0) {
      const allowedTopPathRe = /^(payment_records|billing_transactions|billing_tx|payments|transactions)\/[a-zA-Z0-9._-]{1,160}$/;
      const userTxPathRe = /^users\/[a-zA-Z0-9._-]{1,128}\/transactions\/[a-zA-Z0-9._-]{1,160}$/;
      const uniquePaths = Array.from(new Set(selectedDocPaths)).filter(
        (p) => !p.includes("..") && (allowedTopPathRe.test(p) || userTxPathRe.test(p))
      );
      if (uniquePaths.length === 0) {
        throw new HttpsError("invalid-argument", "No valid transaction document paths were provided.");
      }
      const docRefs = uniquePaths.map((p) => db.doc(p));
      for (let i = 0; i < docRefs.length; i += 200) {
        try {
          const chunk = docRefs.slice(i, i + 200);
          const snaps = await db.getAll(...chunk);
          for (const snap of snaps) {
            if (!snap.exists) continue;
            const data = snap.data() || {};
            if (isDocProtected(data)) {
              skippedActiveCount++;
              continue;
            }
            refsToDelete.push(snap.ref);
          }
        } catch (err: unknown) {
          warnings.push(`readChunk: ${(err as Error)?.message || String(err)}`);
        }
      }
    } else {
      const allowedStatuses = Array.isArray(filters.statuses) && filters.statuses.length > 0
        ? new Set(filters.statuses.map((s) => String(s || "").trim().toUpperCase()))
        : null;
      const gatewayFilter = String(filters.gateway || "all").trim().toLowerCase();
      const typeFilter = String(filters.type || "all").trim().toLowerCase();
      const startDateMs = typeof filters.startDateMs === "number" ? filters.startDateMs : 0;
      const endDateMs = typeof filters.endDateMs === "number" ? filters.endDateMs : 0;
      const searchQuery = String(filters.searchQuery || "").trim().toLowerCase();

      const matchesFilters = (doc: FirebaseFirestore.QueryDocumentSnapshot): boolean => {
        const d = doc.data();
        const status = normalizeTxnStatus(d.status);
        if (allowedStatuses && !allowedStatuses.has(status)) return false;

        const gw = normalizeTxnGateway(d);
        if (gatewayFilter !== "all" && gw !== gatewayFilter) return false;

        const typ = normalizeTxnType(d);
        if (typeFilter !== "all" && typ !== typeFilter) return false;

        const createdMs = extractCreatedAtMillis(d);
        if (startDateMs > 0 && createdMs > 0 && createdMs < startDateMs) return false;
        if (endDateMs > 0 && createdMs > 0 && createdMs > endDateMs) return false;

        if (searchQuery) {
          const haystack = [
            doc.id,
            d.txId,
            d.userId,
            d.userEmail,
            d.userName,
            d.paymentId,
            d.orderId,
            d.planId,
            d.planName,
            d.promoCode,
          ]
            .filter(Boolean)
            .join(" ")
            .toLowerCase();
          if (!haystack.includes(searchQuery)) return false;
        }
        return true;
      };

      const safeGetDocs = async (label: string, fn: () => Promise<FirebaseFirestore.QuerySnapshot>) => {
        try {
          return (await fn()).docs;
        } catch (err: unknown) {
          warnings.push(`${label}: ${(err as Error)?.message || String(err)}`);
          return [];
        }
      };

      const [payDocs, billingDocs, billingShortDocs, paymentsDocs, txTopDocs, txGroupDocs] = await Promise.all([
        safeGetDocs("payment_records", () => db.collection("payment_records").get()),
        safeGetDocs("billing_transactions", () => db.collection("billing_transactions").get()),
        safeGetDocs("billing_tx", () => db.collection("billing_tx").get()),
        safeGetDocs("payments", () => db.collection("payments").get()),
        safeGetDocs("transactions", () => db.collection("transactions").get()),
        safeGetDocs("collectionGroup:transactions", () => db.collectionGroup("transactions").get()),
      ]);

      const seenPaths = new Set<string>();
      for (const doc of [...payDocs, ...billingDocs, ...billingShortDocs, ...paymentsDocs, ...txTopDocs, ...txGroupDocs]) {
        if (seenPaths.has(doc.ref.path)) continue;
        seenPaths.add(doc.ref.path);
        if (!matchesFilters(doc)) continue;
        if (isDocProtected(doc.data())) {
          skippedActiveCount++;
          continue;
        }
        refsToDelete.push(doc.ref);
      }
    }

    let deletedCount = 0;
    const deletedPaths: string[] = [];
    for (let i = 0; i < refsToDelete.length; i += 200) {
      const chunk = refsToDelete.slice(i, i + 200);
      try {
        const batch = db.batch();
        chunk.forEach((ref) => batch.delete(ref));
        await batch.commit();
        for (const ref of chunk) {
          const colKey = ref.parent.id || "transactions";
          deletedCounts[colKey] = (deletedCounts[colKey] || 0) + 1;
          deletedPaths.push(ref.path);
        }
        deletedCount += chunk.length;
      } catch (batchErr: unknown) {
        warnings.push(`batchCommitFallback: ${(batchErr as Error)?.message || String(batchErr)}`);
        for (const ref of chunk) {
          try {
            await ref.delete();
            const colKey = ref.parent.id || "transactions";
            deletedCounts[colKey] = (deletedCounts[colKey] || 0) + 1;
            deletedPaths.push(ref.path);
            deletedCount += 1;
          } catch (docErr: unknown) {
            warnings.push(`deleteDoc(${ref.path}): ${(docErr as Error)?.message || String(docErr)}`);
          }
        }
      }
    }

    let remainingVerifyCount = 0;
    if (refsToDelete.length > 0) {
      try {
        const verifySnaps = await db.getAll(...refsToDelete.slice(0, 50));
        remainingVerifyCount = verifySnaps.filter((s) => s.exists).length;
      } catch (err: unknown) {
        warnings.push(`verify: ${(err as Error)?.message || String(err)}`);
      }
    }

    await writeAdminAuditLog({
      action: "admin_purge_transactions",
      targetId: selectedDocPaths.length > 0 ? `selected_${selectedDocPaths.length}` : "filtered_purge",
      adminUid: caller.uid,
      adminEmail: caller.email,
      summary: `Purged ${deletedCount} transaction records (skippedActive=${skippedActiveCount}, protectActive=${protectActiveSubscriptions}, warnings=${warnings.length}).`,
    });

    return {
      success: true,
      ok: true,
      deletedCount,
      deletedCounts,
      deletedPaths,
      skippedActiveCount,
      remainingVerifyCount,
      warnings,
    };
  } catch (err: unknown) {
    if (err instanceof HttpsError) throw err;
    const msg = (err as Error)?.message || String(err) || "Unexpected error during transaction purge.";
    console.error("adminPurgeTransactions fatal error:", err);
    throw new HttpsError("failed-precondition", `Purge failed: ${msg}`);
  }
});

// ============================================================================
// 4. LIVE NOTIFICATIONS UPGRADE (Target Audience + FCM Push + In-App Feed)
// ============================================================================
export const adminSendNotification = onCall({ region: REGION, cors: true }, async (request) => {
  const caller = await verifyAdminCaller(request);
  const payload = (request.data || {}) as Record<string, unknown>;

  const title = String(payload.title || "").trim().slice(0, 120);
  const message = String(payload.message || "").trim().slice(0, 1000);
  const rawCategory = String(payload.category || "general").trim().toLowerCase();
  const category = ["general", "subscription", "referral", "withdrawal", "alert"].includes(rawCategory)
    ? rawCategory
    : "general";
  const rawTargetMode = String(payload.targetMode || "all_users").trim().toLowerCase();
  const targetMode = ["all_users", "pro_users", "free_users", "selected_users"].includes(rawTargetMode)
    ? rawTargetMode
    : "all_users";
  const rawDelivery = String(payload.deliveryType || "push_and_inapp").trim().toLowerCase();
  const deliveryType = ["push_and_inapp", "push_only", "inapp_only"].includes(rawDelivery)
    ? rawDelivery
    : "push_and_inapp";
  const isTestToAdmin = payload.isTestToAdmin === true;

  const imageUrl = String(payload.imageUrl || "").trim().slice(0, 600);
  const deepLink = String(payload.deepLink || "").trim().slice(0, 300);

  if (!title || !message) {
    throw new HttpsError("invalid-argument", "Notification title and message are required.");
  }
  if (imageUrl && !imageUrl.startsWith("https://")) {
    throw new HttpsError("invalid-argument", "Optional notification image URL must start with https://");
  }
  if (deepLink && !deepLink.startsWith("https://") && !deepLink.startsWith("skripzo://")) {
    throw new HttpsError("invalid-argument", "Deep link must start with https:// or skripzo://");
  }

  const targetIdentifiers = Array.isArray(payload.targetUsers)
    ? payload.targetUsers.map((v) => String(v || "").trim()).filter(Boolean)
    : [];

  if (!isTestToAdmin && targetMode === "selected_users" && targetIdentifiers.length === 0) {
    throw new HttpsError("invalid-argument", "Select or enter at least one target user UID or email.");
  }

  const usersSnap = await db.collection("users").get();
  const nowMs = Date.now();
  const matchedUsers: Array<{ uid: string; email: string; tokens: string[] }> = [];

  const targetUidOrEmailSet = new Set(targetIdentifiers.map((v) => v.toLowerCase()));

  for (const doc of usersSnap.docs) {
    const u = doc.data();
    const uid = doc.id;
    const email = normalizeEmail(u.email);
    const blocked = u.blocked === true || u.isBlocked === true;
    if (blocked && !isTestToAdmin) continue;

    const expTs = u.planExpiresAt || u.subscriptionExpiresAt;
    const expMs = expTs && typeof expTs.toMillis === "function" ? expTs.toMillis() : 0;
    const planId = String(u.planId || "free").trim();
    const isPro = (planId !== "free" && planId !== "" && expMs > nowMs) || (u.isSubscribed === true && expMs > nowMs);

    const tokenList = new Set<string>();
    if (typeof u.fcmToken === "string" && u.fcmToken.trim()) tokenList.add(u.fcmToken.trim());
    if (Array.isArray(u.fcmTokens)) {
      for (const t of u.fcmTokens) {
        if (typeof t === "string" && t.trim()) tokenList.add(t.trim());
      }
    }

    if (isTestToAdmin) {
      if (uid === caller.uid || (email && email === caller.email)) {
        matchedUsers.push({ uid, email, tokens: Array.from(tokenList) });
      }
      continue;
    }

    let include = false;
    if (targetMode === "all_users") include = true;
    else if (targetMode === "pro_users") include = isPro;
    else if (targetMode === "free_users") include = !isPro;
    else if (targetMode === "selected_users") {
      include = targetUidOrEmailSet.has(uid.toLowerCase()) || (email !== "" && targetUidOrEmailSet.has(email));
    }

    if (include) {
      matchedUsers.push({ uid, email, tokens: Array.from(tokenList) });
    }
  }

  // Ensure test admin still gets in-app preview if admin has a user profile or via caller.uid
  const notifRef = db.collection("notifications_broadcast").doc();
  const notifId = notifRef.id;
  const shouldSendInApp = deliveryType === "push_and_inapp" || deliveryType === "inapp_only";
  const shouldSendPush = deliveryType === "push_and_inapp" || deliveryType === "push_only";

  let inAppWrittenCount = 0;

  if (shouldSendInApp) {
    if (!isTestToAdmin && targetMode === "all_users") {
      await db.collection("broadcast_notifications").doc(notifId).set({
        title,
        message,
        category,
        actionUrl: deepLink,
        imageUrl,
        sentBy: caller.email,
        createdAt: FieldValue.serverTimestamp(),
      });
      inAppWrittenCount = matchedUsers.length || 1;
    } else {
      const targetUids = isTestToAdmin
        ? Array.from(new Set([caller.uid, ...matchedUsers.map((m) => m.uid)]))
        : matchedUsers.map((m) => m.uid);
      for (let i = 0; i < targetUids.length; i += 450) {
        const chunk = targetUids.slice(i, i + 450);
        const batch = db.batch();
        for (const uid of chunk) {
          const userNotifRef = db.collection("users").doc(uid).collection("notifications").doc(notifId);
          batch.set(userNotifRef, {
            title,
            message,
            category,
            actionUrl: deepLink,
            imageUrl,
            read: false,
            sentBy: caller.email,
            createdAt: FieldValue.serverTimestamp(),
          });
          inAppWrittenCount++;
        }
        await batch.commit();
      }
    }
  }

  let pushSuccessCount = 0;
  let pushFailureCount = 0;
  const invalidTokensToPrune: Array<{ uid: string; token: string }> = [];

  if (shouldSendPush) {
    const tokenOwnerMap = new Map<string, string[]>();
    const uniqueTokens: string[] = [];
    for (const user of matchedUsers) {
      for (const tok of user.tokens) {
        if (!tokenOwnerMap.has(tok)) {
          tokenOwnerMap.set(tok, []);
          uniqueTokens.push(tok);
        }
        tokenOwnerMap.get(tok)!.push(user.uid);
      }
    }

    if (uniqueTokens.length > 0) {
      for (let i = 0; i < uniqueTokens.length; i += 500) {
        const chunk = uniqueTokens.slice(i, i + 500);
        const multicast: MulticastMessage = {
          tokens: chunk,
          notification: {
            title,
            body: message,
            ...(imageUrl ? { imageUrl } : {}),
          },
          data: {
            notifId,
            title,
            message,
            category,
            deepLink,
            imageUrl,
          },
          android: {
            priority: "high",
            notification: {
              channelId: "skripzo_general_alerts",
              ...(imageUrl ? { imageUrl } : {}),
            },
          },
        };
        const resp = await messaging.sendEachForMulticast(multicast);
        pushSuccessCount += resp.successCount;
        pushFailureCount += resp.failureCount;
        resp.responses.forEach((r, idx) => {
          if (!r.success && r.error) {
            const errCode = r.error.code || "";
            if (
              errCode === "messaging/registration-token-not-registered" ||
              errCode === "messaging/invalid-registration-token"
            ) {
              const badTok = chunk[idx];
              for (const ownerUid of tokenOwnerMap.get(badTok) || []) {
                invalidTokensToPrune.push({ uid: ownerUid, token: badTok });
              }
            }
          }
        });
      }
    } else if (!isTestToAdmin && (targetMode === "all_users" || targetMode === "pro_users" || targetMode === "free_users")) {
      // Fallback to topic delivery if devices subscribed to audience topic before token backfill
      try {
        await messaging.send({
          topic: targetMode,
          notification: {
            title,
            body: message,
            ...(imageUrl ? { imageUrl } : {}),
          },
          data: {
            notifId,
            title,
            message,
            category,
            deepLink,
            imageUrl,
          },
          android: {
            priority: "high",
            notification: {
              channelId: "skripzo_general_alerts",
              ...(imageUrl ? { imageUrl } : {}),
            },
          },
        });
        pushSuccessCount += 1;
      } catch (topicErr) {
        console.warn("FCM topic fallback warning:", topicErr);
      }
    }

    // Clean stale/unregistered tokens silently
    if (invalidTokensToPrune.length > 0) {
      for (const item of invalidTokensToPrune.slice(0, 200)) {
        await db.collection("users").doc(item.uid).update({
          fcmTokens: FieldValue.arrayRemove(item.token),
        }).catch(() => {});
      }
    }
  }

  // Record unified broadcast/targeted history entry in notifications_broadcast
  await notifRef.set({
    notifId,
    title,
    message,
    category,
    targetMode: isTestToAdmin ? "test_to_admin" : targetMode,
    deliveryType,
    targetCount: isTestToAdmin ? 1 : matchedUsers.length,
    inAppWrittenCount,
    pushSuccessCount,
    pushFailureCount,
    actionUrl: deepLink,
    imageUrl,
    sentBy: caller.email,
    sentByUid: caller.uid,
    isTestToAdmin,
    createdAt: FieldValue.serverTimestamp(),
  });

  await writeAdminAuditLog({
    action: isTestToAdmin ? "admin_test_notification" : "admin_send_notification",
    targetId: notifId,
    adminUid: caller.uid,
    adminEmail: caller.email,
    summary: `Notification "${title}" -> ${isTestToAdmin ? "test_admin" : targetMode} (${deliveryType}), inApp=${inAppWrittenCount}, pushOk=${pushSuccessCount}.`,
  });

  return {
    ok: true,
    notifId,
    recipientCount: isTestToAdmin ? 1 : matchedUsers.length,
    inAppWrittenCount,
    pushSuccessCount,
    pushFailureCount,
  };
});

// ============================================================================
// 5. ONE-TIME CLEAN RESET OF TEST DATA (Protected Admin + Config + Plans)
// ============================================================================
export const adminResetTestData = onCall({ region: REGION, cors: true, timeoutSeconds: 540 }, async (request) => {
  try {
    const caller = await verifyAdminCaller(request);
    const payload = (request.data || {}) as Record<string, unknown>;
    const confirmText = String(payload.confirmText || "").trim();
    const clearTrialAndWebhooks = payload.clearTrialAndWebhooks !== false;

    if (confirmText !== "RESET ALL TEST DATA") {
      throw new HttpsError("failed-precondition", 'Confirmation text must be exactly "RESET ALL TEST DATA".');
    }

    // Gather ALL protected admin UIDs and emails
    const protectedAdminUids = new Set<string>([caller.uid]);
    const protectedAdminEmails = new Set<string>(SUPER_ADMIN_EMAILS);
    const adminsSnap = await db.collection("admins").get();
    for (const doc of adminsSnap.docs) {
      protectedAdminUids.add(doc.id);
      const email = normalizeEmail(doc.get("email"));
      if (email) protectedAdminEmails.add(email);
    }

    let authDeleted = 0;
    let pageToken: string | undefined;
    do {
      const listRes = await auth.listUsers(1000, pageToken);
      for (const userRecord of listRes.users) {
        const email = normalizeEmail(userRecord.email);
        if (protectedAdminUids.has(userRecord.uid) || (email && protectedAdminEmails.has(email))) {
          protectedAdminUids.add(userRecord.uid);
          continue;
        }
        await auth.deleteUser(userRecord.uid).catch((e) => {
          console.warn(`Auth delete skipped for ${userRecord.uid}:`, e);
        });
        authDeleted++;
      }
      pageToken = listRes.pageToken;
    } while (pageToken);

    // Delete all non-admin users/{uid} + nested subcollections
    let usersDeleted = 0;
    const usersSnap = await db.collection("users").get();
    for (const doc of usersSnap.docs) {
      const email = normalizeEmail(doc.get("email"));
      if (protectedAdminUids.has(doc.id) || (email && protectedAdminEmails.has(email))) {
        continue;
      }
      try {
        await db.recursiveDelete(doc.ref);
      } catch {
        await deleteKnownUserSubcollectionsFallback(doc.ref, []);
      }
      usersDeleted++;
    }

    // Delete global transactions, payment records, subscription orders
    let txDeleted = 0;
    txDeleted += await deleteQueryDocs(db.collection("payment_records"));
    txDeleted += await deleteQueryDocs(db.collection("subscription_orders"));
    txDeleted += await deleteQueryDocs(db.collection("transactions"));
    txDeleted += await deleteQueryDocs(db.collection("billing_transactions"));
    txDeleted += await deleteQueryDocs(db.collection("billing_tx"));
    txDeleted += await deleteQueryDocs(db.collection("payments"));

    // Delete referrals, rewards, codes, withdrawals, promo redemptions
    let referralsDeleted = 0;
    referralsDeleted += await deleteQueryDocs(db.collection("referrals"));
    referralsDeleted += await deleteQueryDocs(db.collection("referral_rewards"));
    referralsDeleted += await deleteQueryDocs(db.collection("referral_codes"));
    referralsDeleted += await deleteQueryDocs(db.collection("withdrawal_requests"));
    referralsDeleted += await deleteQueryDocs(db.collection("withdrawals"));
    referralsDeleted += await deleteQueryDocs(db.collection("promo_redemptions"));

    // Clean optional test trial_usage & webhook_events
    let trialDeleted = 0;
    let webhookDeleted = 0;
    if (clearTrialAndWebhooks) {
      trialDeleted = await deleteQueryDocs(db.collection("trial_usage"));
      webhookDeleted = await deleteQueryDocs(db.collection("webhook_events"));
    }

    // Re-read counts from server to confirm 0 test records remain
    const [checkUsers, checkPay, checkRef] = await Promise.all([
      db.collection("users").get(),
      db.collection("payment_records").limit(5).get(),
      db.collection("referrals").limit(5).get(),
    ]);
    const remainingNonAdminUsers = checkUsers.docs.filter((d) => {
      const email = normalizeEmail(d.get("email"));
      return !protectedAdminUids.has(d.id) && !(email && protectedAdminEmails.has(email));
    }).length;

    await writeAdminAuditLog({
      action: "admin_reset_test_data",
      targetId: "global_reset",
      adminUid: caller.uid,
      adminEmail: caller.email,
      summary: `Reset test data: authDeleted=${authDeleted}, usersDeleted=${usersDeleted}, txDeleted=${txDeleted}, referralsDeleted=${referralsDeleted}, trialDeleted=${trialDeleted}, webhookDeleted=${webhookDeleted}.`,
    });

    return {
      success: true,
      ok: true,
      authDeleted,
      usersDeleted,
      txDeleted,
      referralsDeleted,
      trialDeleted,
      webhookDeleted,
      remainingNonAdminUsers,
      remainingTx: checkPay.size,
      remainingReferrals: checkRef.size,
    };
  } catch (err: unknown) {
    if (err instanceof HttpsError) throw err;
    const msg = (err as Error)?.message || String(err) || "Unexpected error during test data reset.";
    console.error("adminResetTestData fatal error:", err);
    throw new HttpsError("failed-precondition", `Reset failed: ${msg}`);
  }
});

export {
  checkTrialEligibility,
  verifyPlaySubscription,
  playRtdnWebhook,
  adminResetTrialEligibility,
  adminGiftSubscription,
  adminRevokeGiftSubscription,
} from "./billing";

export {
  generateAiContent,
  fetchTranscript,
} from "./aiProxy";

