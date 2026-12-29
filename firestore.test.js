const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_01";
const BOB_UID = "bob_creator_02";
const OWNER_UID = "owner_multimax_01";
const ADMIN_UID = "admin_user_01";
const ADMIN_EMAIL = "sakibreza9873@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sha256(str) {
  return crypto.createHash("sha256").update(str).digest("hex");
}

function validUserPayload(uid, email, deviceId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    firstName: "Aarav",
    lastName: "Sharma",
    age: 22,
    uniqueUserId: "@aaravcreates",
    youtubeHandle: "@aaravcreates",
    email,
    planId: "free",
    planName: "Free + Ads",
    dailyPlanQuota: 3,
    dailyFreeCredits: 3,
    paidCredits: 0,
    lastResetDate: "2026-11-19",
    activeDeviceId: deviceId,
    boundDeviceName: "Google Pixel 9",
    blocked: false,
    syncEnabled: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("device_bindings").doc("dev_123").get());
  await assertFails(unauth.collection("app_config").doc("models").get());
  await assertFails(unauth.collection("unbind_requests").get());
  await assertFails(unauth.collection("team_memberships").doc("inv_1").get());
});

test("Creator can register free account, edit profile, deduct credits, and is blocked from unverified plan escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();

  const payload = validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_01");
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(payload));

  // Profile Edit Action
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      firstName: "Aarav",
      lastName: "Verma",
      age: 23,
      uniqueUserId: "@aarav_pro",
      youtubeHandle: "@aarav_pro",
      syncEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Credit Deduction Action (3 -> 2)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyFreeCredits: 2,
      paidCredits: 0,
      lastResetDate: "2026-11-19",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject stacking free credits above 3
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyFreeCredits: 4,
      paidCredits: 0,
      lastResetDate: "2026-11-20",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation & shadow ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject unverified client-side paid plan or paidCredits escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planId: "creator_monthly",
      planName: "Creator Plan",
      dailyFreeCredits: 20,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyFreeCredits: 2,
      paidCredits: 200,
      lastResetDate: "2026-11-19",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Paid creator daily reset caps cleanly per plan and allows expiry downgrade to free", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_01", {
        planId: "creator_monthly",
        planName: "Creator Plan",
        dailyPlanQuota: 20,
        dailyFreeCredits: 4,
        paidCredits: 10,
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();

  // Midnight reset up to Creator quota (20) — NOT 23
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyFreeCredits: 20,
      paidCredits: 10,
      lastResetDate: "2026-11-20",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject stacking +3 free credits onto Creator Plan (23 > 20)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyFreeCredits: 23,
      paidCredits: 10,
      lastResetDate: "2026-11-20",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Expired plan downgrade back to free succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planId: "free",
      planName: "Free + Ads",
      dailyPlanQuota: 3,
      dailyFreeCredits: 3,
      paidCredits: 0,
      lastResetDate: "2026-12-30",
      planExpiresAt: null,
      paidCreditsExpiresAt: null,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Multi-Max Team: owner invites up to limit, member activates, logs usage within cap, owner toggles/limits, member detaches", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(OWNER_UID).set(
      validUserPayload(OWNER_UID, "owner@studio.in", "dev_owner_01", {
        firstName: "Rohan",
        lastName: "Verma",
        planId: "multi_max",
        planName: "Multi-Max Team",
        dailyPlanQuota: 1200,
        dailyFreeCredits: 1200,
      })
    );
    await db.collection("users").doc(BOB_UID).set(
      validUserPayload(BOB_UID, "bob@gmail.com", "dev_bob_01", {
        firstName: "Bob",
      })
    );
  });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "owner@studio.in",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  const passcodeHash = sha256("teamPass#99");
  const membershipId = "inv_" + sha256("bob@gmail.com:" + passcodeHash).slice(0, 28);
  const now = new Date(Date.now() - 2000);

  // Non-Multi-Max user (Bob) CANNOT create a team invite
  await assertFails(
    bobDb.collection("team_memberships").doc("inv_fake").set({
      ownerUid: BOB_UID,
      ownerName: "Bob",
      ownerEmail: "bob@gmail.com",
      ownerInitials: "BO",
      memberEmail: "alice@gmail.com",
      memberUid: "",
      memberName: "Alice",
      passcodeHash,
      creditLimit: 50,
      creditsUsed: 0,
      active: true,
      status: "invited",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Multi-Max owner creates invite cleanly
  await assertSucceeds(
    ownerDb.collection("team_memberships").doc(membershipId).set({
      ownerUid: OWNER_UID,
      ownerName: "Rohan Verma",
      ownerEmail: "owner@studio.in",
      ownerInitials: "RV",
      memberEmail: "bob@gmail.com",
      memberUid: "",
      memberName: "Bob",
      passcodeHash,
      creditLimit: 25,
      creditsUsed: 0,
      active: true,
      status: "invited",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member (Bob) activates invite and links his profile
  await assertSucceeds(
    bobDb.collection("team_memberships").doc(membershipId).update({
      memberUid: BOB_UID,
      memberName: "Bob Creator",
      status: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      teamOwnerUid: OWNER_UID,
      teamOwnerInitials: "RV",
      teamOwnerName: "Rohan Verma",
      teamOwnerEmail: "owner@studio.in",
      teamMembershipId: membershipId,
      teamCreditLimit: 25,
      teamCreditsUsed: 0,
      teamAccessActive: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Active member uses 10 credits within 25 cap
  await assertSucceeds(
    bobDb.collection("team_memberships").doc(membershipId).update({
      creditsUsed: 10,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("credit_logs").doc("tlog_1").set({
      userId: BOB_UID,
      type: "team_usage",
      delta: -10,
      title: "Team Studio Generation (RV)",
      modelUsed: "MSR Pro",
      amountInr: 0,
      paymentId: "",
      expiresAtMillis: Date.now() + 30 * 86400000,
      createdAt: new Date(Date.now() - 750),
    })
  );

  // Member CANNOT exceed creditLimit or tamper creditLimit
  await assertFails(
    bobDb.collection("team_memberships").doc(membershipId).update({
      creditsUsed: 26,
      updatedAt: new Date(Date.now() - 700),
    })
  );
  await assertFails(
    bobDb.collection("team_memberships").doc(membershipId).update({
      creditLimit: 500,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Owner updates custom credit limit and pauses/reactivates member
  await assertSucceeds(
    ownerDb.collection("team_memberships").doc(membershipId).update({
      creditLimit: 40,
      active: false,
      status: "deactivated",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // While deactivated, member CANNOT spend credits
  await assertFails(
    bobDb.collection("team_memberships").doc(membershipId).update({
      creditsUsed: 12,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member self-detaches cleanly to buy own plan
  await assertSucceeds(
    bobDb.collection("team_memberships").doc(membershipId).update({
      active: false,
      status: "detached",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      teamOwnerUid: "",
      teamOwnerInitials: "",
      teamOwnerName: "",
      teamOwnerEmail: "",
      teamMembershipId: "",
      teamCreditLimit: 0,
      teamCreditsUsed: 0,
      teamAccessActive: false,
      updatedAt: new Date(Date.now() - 350),
    })
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's profile or subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_01"));
    await db.collection("users").doc(ALICE_UID).collection("credit_logs").doc("log_1").set({
      userId: ALICE_UID,
      type: "usage",
      delta: -1,
      title: "Studio Generation",
      modelUsed: "MSR Flash",
      amountInr: 0,
      paymentId: "",
      expiresAtMillis: Date.now() + 30 * 86400000,
      createdAt: new Date(Date.now() - 2000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({
    firstName: "Hacked",
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("credit_logs").get());
});

test("Owner can write/list/delete 30-day credit_logs and project_backups subcollections, but cannot forge topup logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("credit_logs").doc("log_a").set({
      userId: ALICE_UID,
      type: "usage",
      delta: -1,
      title: "Generated SEO Pack",
      modelUsed: "MSR Flash",
      amountInr: 0,
      paymentId: "",
      expiresAtMillis: Date.now() + 30 * 86400000,
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("credit_logs").doc("log_forged").set({
      userId: ALICE_UID,
      type: "topup",
      delta: 500,
      title: "Fake Topup",
      modelUsed: "Razorpay",
      amountInr: 0,
      paymentId: "pay_fake",
      expiresAtMillis: Date.now() + 30 * 86400000,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("credit_logs").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("project_backups").doc("proj_1").set({
      userId: ALICE_UID,
      title: "How to Edit Reels Fast",
      platform: "Instagram Reels",
      inputLanguage: "Auto-Detect",
      outputLanguage: "English",
      aiEngine: "MSR Flash",
      scriptText: "Quick 3-step Reels editing tutorial...",
      titles: ["Edit Reels 2x Faster"],
      description: "Clean workflow for mobile creators.",
      hashtags: ["#reels", "#videoediting"],
      keywords: ["reels editing", "mobile video"],
      qualityNote: "High script alignment.",
      aspectRatio: "9:16",
      favorite: true,
      versionNumber: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("project_backups").get()
  );
});

test("Device bindings & unbind requests enforce 1-device ownership and admin resolution", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("device_bindings").doc("dev_shared_phone").set({
      boundUid: ALICE_UID,
      maskedEmail: "al***@gmail.com",
      deviceName: "Samsung Galaxy S25",
      boundAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("device_bindings").doc("dev_shared_phone").get());
  await assertFails(
    bobDb.collection("device_bindings").doc("dev_shared_phone").update({
      boundUid: BOB_UID,
      maskedEmail: "bo***@gmail.com",
      deviceName: "Samsung Galaxy S25",
    })
  );
  await assertFails(bobDb.collection("device_bindings").doc("dev_shared_phone").delete());

  await assertSucceeds(
    bobDb.collection("unbind_requests").doc("req_01").set({
      userId: BOB_UID,
      deviceId: "dev_shared_phone",
      deviceName: "Samsung Galaxy S25",
      attemptedEmail: "bob@gmail.com",
      problemDescription: "Bought this used phone, please unbind.",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("unbind_requests").where("userId", "==", BOB_UID).get()
  );
  await assertFails(bobDb.collection("unbind_requests").get());

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedAdminDb.collection("users").get());
  await assertFails(spoofedAdminDb.collection("device_bindings").doc("dev_shared_phone").delete());

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("unbind_requests").get());
  await assertSucceeds(
    adminDb.collection("unbind_requests").doc("req_01").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("device_bindings").doc("dev_shared_phone").delete());
  await assertSucceeds(
    adminDb.collection("app_config").doc("support").set({
      configType: "support",
      payload: { supportUrl: "https://minesaf.in/support", supportEmail: "support@minesaf.in" },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(aliceDb.collection("app_config").doc("support").get());
  await assertFails(
    aliceDb.collection("app_config").doc("support").update({
      payload: { supportUrl: "https://evil.example" },
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Razorpay secrets are admin-only, audit logs are immutable, and payment_records block client forgery", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("admin_secrets").doc("razorpay").set({
      secretType: "razorpay",
      mode: "test",
      keyId: "rzp_test_1234567890",
      keySecret: "super_secret_razorpay_key",
      webhookSecret: "whsec_minesaf_verify_01",
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );

  await assertFails(aliceDb.collection("admin_secrets").doc("razorpay").get());
  await assertFails(aliceDb.collection("admin_secrets").get());
  await assertFails(
    aliceDb.collection("admin_secrets").doc("razorpay").update({
      keySecret: "stolen",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    adminDb.collection("admin_audit_logs").doc("audit_01").set({
      action: "update_razorpay_settings",
      adminUid: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      mode: "test",
      keyIdMasked: "rzp_test_***7890",
      hasKeySecret: true,
      hasWebhookSecret: true,
      summary: "Updated Razorpay Test Mode settings and plans",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("admin_audit_logs").get());
  await assertFails(
    adminDb.collection("admin_audit_logs").doc("audit_01").update({
      summary: "tampered",
    })
  );
  await assertFails(adminDb.collection("admin_audit_logs").doc("audit_01").delete());

  // Regular client CANNOT forge verified payment_records
  await assertFails(
    aliceDb.collection("payment_records").doc("pay_rzp_forged").set({
      paymentId: "pay_rzp_forged",
      orderId: "order_rzp_forged",
      userId: ALICE_UID,
      planId: "creator_monthly",
      planName: "Creator Plan",
      amountInr: 199,
      creditsGranted: 20,
      mode: "test",
      verificationMethod: "server_hmac",
      createdAt: now,
    })
  );

  // Admin/Server creates verified payment_record once; update/delete denied (idempotent)
  await assertSucceeds(
    adminDb.collection("payment_records").doc("pay_rzp_001").set({
      paymentId: "pay_rzp_001",
      orderId: "order_rzp_001",
      userId: ALICE_UID,
      planId: "creator_monthly",
      planName: "Creator Plan",
      amountInr: 199,
      creditsGranted: 20,
      mode: "test",
      verificationMethod: "server_hmac",
      createdAt: now,
    })
  );
  await assertFails(
    adminDb.collection("payment_records").doc("pay_rzp_001").update({
      creditsGranted: 9999,
    })
  );
  await assertFails(adminDb.collection("payment_records").doc("pay_rzp_001").delete());
});

test("AI provider API key vault is admin-only, app_config/api_providers is readable by signed-in users, and project_backups accepts lightweight Drive refs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Admin stores Text/SEO, Thumbnail, and Extraction API keys in admin-only vault
  await assertSucceeds(
    adminDb.collection("admin_secrets").doc("ai_providers").set({
      secretType: "ai_providers",
      textProvider: "gemini",
      textApiKey: "AIzaSyExampleServerTextKey",
      thumbnailProvider: "gemini",
      thumbnailApiKey: "AIzaSyExampleServerThumbKey",
      extractionProvider: "gemini",
      extractionEndpoint: "https://extract.minesaf.in/v1/transcribe",
      extractionApiKey: "extract_secret_token_01",
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );

  // Regular creators NEVER read or mutate admin_secrets/ai_providers
  await assertFails(aliceDb.collection("admin_secrets").doc("ai_providers").get());
  await assertFails(
    aliceDb.collection("admin_secrets").doc("ai_providers").update({
      textApiKey: "stolen",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin publishes public non-secret routing config to app_config/api_providers
  await assertSucceeds(
    adminDb.collection("app_config").doc("api_providers").set({
      configType: "api_providers",
      payload: {
        backendBaseUrl: "https://api.minesaf.in",
        useServerTextApi: true,
        useServerThumbnailApi: true,
        useServerExtractionApi: true,
        googleDriveSyncEnabled: true,
      },
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("app_config").doc("api_providers").get());
  await assertFails(
    aliceDb.collection("app_config").doc("api_providers").update({
      payload: { backendBaseUrl: "https://evil.example" },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Creator stores lightweight Google Drive file reference in project_backups (no binary media)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("project_backups").doc("proj_drive_1").set({
      userId: ALICE_UID,
      title: "YouTube SEO Checklist",
      platform: "YouTube Long",
      inputLanguage: "Auto-Detect",
      outputLanguage: "English",
      aiEngine: "MSR Pro",
      scriptText: "How to optimize titles and thumbnails cleanly...",
      titles: ["YouTube SEO Checklist 2026"],
      description: "Clean workflow.",
      hashtags: ["#youtube"],
      keywords: ["youtube seo"],
      qualityNote: "Strong alignment",
      aspectRatio: "16:9",
      driveFileId: "1A2B3C4D5E6F_drive_file_id",
      driveWebViewLink: "https://drive.google.com/file/d/1A2B3C4D5E6F_drive_file_id/view",
      favorite: false,
      versionNumber: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Multi-Max Access ID & Secret Code: locked to Multi-Max owners, verifies hash on join, blocks deactivated self-reactivation", async () => {
  const now = new Date(Date.now() - 2000);
  const accessId = "MM-STUDIO1";
  const secretCodeHash = "b".repeat(64);
  const wrongHash = "c".repeat(64);
  const membershipId = `tm_${ALICE_UID}_${BOB_UID}`;

  // Seed Alice (Multi-Max owner), Bob (Free user)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_mm"),
      planId: "multi_max",
      planName: "Multi-Max Team",
      dailyPlanQuota: 1200,
      dailyFreeCredits: 1200,
    });
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "bob@gmail.com", "dev_bob_mm"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();

  // Free user Bob CANNOT create a team_access_codes entry or set teamAccessId on his profile
  await assertFails(
    bobDb.collection("team_access_codes").doc("MM-FAKE01").set({
      accessId: "MM-FAKE01",
      ownerUid: BOB_UID,
      ownerName: "Bob",
      ownerEmail: "bob@gmail.com",
      ownerInitials: "BO",
      secretCodeHash,
      defaultMemberLimit: 100,
      maxMembers: 20,
      memberCount: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      teamAccessId: "MM-FAKE01",
      teamSecretCode: "secret123",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Multi-Max owner Alice creates team_access_codes doc and saves her own private teamAccessId/teamSecretCode
  await assertSucceeds(
    aliceDb.collection("team_access_codes").doc(accessId).set({
      accessId,
      ownerUid: ALICE_UID,
      ownerName: "Alice Creator",
      ownerEmail: "alice@gmail.com",
      ownerInitials: "AC",
      secretCodeHash,
      defaultMemberLimit: 100,
      maxMembers: 20,
      memberCount: 0,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      teamAccessId: accessId,
      teamSecretCode: "MySecret99",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Bob CANNOT join with wrong secretCodeHash or forged creditLimit
  await assertFails(
    bobDb.collection("team_memberships").doc(membershipId).set({
      ownerUid: ALICE_UID,
      ownerName: "Alice Creator",
      ownerEmail: "alice@gmail.com",
      ownerInitials: "AC",
      accessId,
      memberEmail: "bob@gmail.com",
      memberUid: BOB_UID,
      memberName: "Bob",
      passcodeHash: wrongHash,
      creditLimit: 100,
      creditsUsed: 0,
      active: true,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("team_memberships").doc(membershipId).set({
      ownerUid: ALICE_UID,
      ownerName: "Alice Creator",
      ownerEmail: "alice@gmail.com",
      ownerInitials: "AC",
      accessId,
      memberEmail: "bob@gmail.com",
      memberUid: BOB_UID,
      memberName: "Bob",
      passcodeHash: secretCodeHash,
      creditLimit: 9999,
      creditsUsed: 0,
      active: true,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob joins with matching Access ID + Secret Code hash and default limit (100)
  await assertSucceeds(
    bobDb.collection("team_memberships").doc(membershipId).set({
      ownerUid: ALICE_UID,
      ownerName: "Alice Creator",
      ownerEmail: "alice@gmail.com",
      ownerInitials: "AC",
      accessId,
      memberEmail: "bob@gmail.com",
      memberUid: BOB_UID,
      memberName: "Bob",
      passcodeHash: secretCodeHash,
      creditLimit: 100,
      creditsUsed: 0,
      active: true,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("team_access_codes").doc(accessId).update({
      memberCount: 1,
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Bob detaches / leaves team cleanly and decrements memberCount
  await assertSucceeds(
    bobDb.collection("team_memberships").doc(membershipId).update({
      active: false,
      status: "detached",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("team_access_codes").doc(accessId).update({
      memberCount: 0,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Detached Bob CAN re-join with valid Access ID + matching hash
  await assertSucceeds(
    bobDb.collection("team_memberships").doc(membershipId).update({
      accessId,
      passcodeHash: secretCodeHash,
      memberName: "Bob",
      active: true,
      status: "active",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Owner Alice deactivates Bob
  await assertSucceeds(
    aliceDb.collection("team_memberships").doc(membershipId).update({
      active: false,
      status: "deactivated",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Owner-deactivated Bob CANNOT self-reactivate even with valid code hash
  await assertFails(
    bobDb.collection("team_memberships").doc(membershipId).update({
      accessId,
      passcodeHash: secretCodeHash,
      memberName: "Bob",
      active: true,
      status: "active",
      updatedAt: new Date(Date.now() - 600),
    })
  );
});

test("v2.1.0 Subscriptions, Plan Queueing, Referral Codes, 30-day Rewards, Withdrawals, Pending Reports & Notifications", async () => {
  const now = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Alice and Bob create accounts with auto-generated msrXXXX referral codes
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_ref", {
        referralCode: "msr9826",
        referredByCode: "",
        referredByUid: "",
        referralBlocked: false,
        queuedPlans: [],
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("msr9826").set({
      code: "msr9826",
      ownerUid: ALICE_UID,
      ownerDisplayName: "Aarav Sharma",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(
      validUserPayload(BOB_UID, "bob@gmail.com", "dev_bob_ref", {
        referralCode: "msr4102",
        referredByCode: "",
        referredByUid: "",
        referralBlocked: false,
        queuedPlans: [],
      })
    )
  );

  // Bob claims Alice's referral code manually once
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      referredByCode: "msr9826",
      referredByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Bob cannot self-refer or overwrite claimed referral code
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      referredByCode: "msr4102",
      referredByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1400),
    })
  );

  // Zero-trust: Bob CANNOT self-activate plan_15d or paid quota from client; Admin/server CAN activate
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      planId: "plan_15d",
      planName: "15-Day Starter",
      dailyPlanQuota: 20,
      dailyFreeCredits: 20,
      planExpiresAt: new Date(Date.now() + 15 * 86400000),
      lastPaymentId: "pay_RzpStarter001",
      lastResetDate: "2026-11-28",
      updatedAt: new Date(Date.now() - 1300),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).update({
      planId: "plan_15d",
      planName: "15-Day Starter",
      dailyPlanQuota: 20,
      dailyFreeCredits: 20,
      isSubscribed: true,
      subscriptionStatus: "active",
      planExpiresAt: new Date(Date.now() + 15 * 86400000),
      lastPaymentId: "pay_RzpStarter001",
      lastResetDate: "2026-11-28",
      updatedAt: new Date(Date.now() - 1300),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).update({
      planId: "plan_15d",
      planName: "15-Day Starter",
      dailyPlanQuota: 20,
      dailyFreeCredits: 20,
      planExpiresAt: new Date(Date.now() + 15 * 86400000),
      queuedPlans: [
        {
          planId: "plan_1m",
          planName: "1-Month Creator",
          durationDays: 30,
          dailyCredits: 40,
          paymentId: "pay_RzpMonthly002",
          amountInr: 176,
          queuedAtMillis: Date.now() - 1250,
        },
      ],
      lastPaymentId: "pay_RzpMonthly002",
      lastResetDate: "2026-11-28",
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Referral reward created in 30-day hold status for Alice when Bob's 1-month plan is server-verified
  await assertSucceeds(
    adminDb.collection("referral_rewards").doc("rew_001").set({
      referrerUid: ALICE_UID,
      referrerCode: "msr9826",
      refereeUid: BOB_UID,
      refereeName: "Bob Creator",
      planId: "plan_1m",
      planName: "1-Month Creator",
      paymentId: "pay_RzpMonthly002",
      bonusInr: 29,
      status: "pending_hold",
      unlocksAtMillis: Date.now() + 30 * 86400000,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("referral_rewards").where("referrerUid", "==", ALICE_UID).get());

  // Withdrawal validation: voucher below ₹200 fails, ₹250 Flipkart succeeds; UPI below ₹1000 fails, ₹1500 succeeds
  await assertFails(
    aliceDb.collection("withdrawal_requests").doc("wd_low_voucher").set({
      userId: ALICE_UID,
      userEmail: "alice@gmail.com",
      userName: "Aarav Sharma",
      referralCode: "msr9826",
      type: "voucher",
      amountInr: 49,
      voucherBrand: "Flipkart",
      upiId: "",
      bankAccountNumber: "",
      ifscCode: "",
      accountHolderName: "",
      status: "pending",
      voucherCode: "",
      utrNumber: "",
      adminNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("withdrawal_requests").doc("wd_voucher_ok").set({
      userId: ALICE_UID,
      userEmail: "alice@gmail.com",
      userName: "Aarav Sharma",
      referralCode: "msr9826",
      type: "voucher",
      amountInr: 250,
      voucherBrand: "Amazon",
      upiId: "",
      bankAccountNumber: "",
      ifscCode: "",
      accountHolderName: "",
      status: "pending",
      voucherCode: "",
      utrNumber: "",
      adminNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("withdrawal_requests").doc("wd_low_upi").set({
      userId: ALICE_UID,
      userEmail: "alice@gmail.com",
      userName: "Aarav Sharma",
      referralCode: "msr9826",
      type: "upi",
      amountInr: 99,
      voucherBrand: "",
      upiId: "alice@okaxis",
      bankAccountNumber: "",
      ifscCode: "",
      accountHolderName: "",
      status: "pending",
      voucherCode: "",
      utrNumber: "",
      adminNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("withdrawal_requests").doc("wd_upi_ok").set({
      userId: ALICE_UID,
      userEmail: "alice@gmail.com",
      userName: "Aarav Sharma",
      referralCode: "msr9826",
      type: "upi",
      amountInr: 1500,
      voucherBrand: "",
      upiId: "alice@okaxis",
      bankAccountNumber: "",
      ifscCode: "",
      accountHolderName: "",
      status: "pending",
      voucherCode: "",
      utrNumber: "",
      adminNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice CANNOT self-approve her withdrawal; Admin CAN mark successful with Voucher Code / UTR
  await assertFails(
    aliceDb.collection("withdrawal_requests").doc("wd_voucher_ok").update({
      status: "successful",
      voucherCode: "FAKE-CODE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("withdrawal_requests").doc("wd_voucher_ok").update({
      status: "successful",
      voucherCode: "AMZN-9921-ABCD",
      adminNote: "Voucher issued",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    adminDb.collection("withdrawal_requests").doc("wd_upi_ok").update({
      status: "successful",
      utrNumber: "UTR419283746501",
      adminNote: "Paid via UPI",
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Legacy pending_subscription_reports inbox was removed; reads/writes remain permanently denied
  await assertFails(
    bobDb.collection("pending_subscription_reports").doc("rep_001").set({
      userId: BOB_UID,
      userEmail: "bob@gmail.com",
      planId: "plan_3m",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(adminDb.collection("pending_subscription_reports").get());

  // Notifications: Admin sends targeted + broadcast; Alice reads & marks read; Alice cannot send broadcast
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      title: "Withdrawal Completed",
      message: "Your Amazon voucher code is ready.",
      category: "withdrawal",
      actionUrl: "",
      read: false,
      sentBy: ADMIN_EMAIL,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      read: true,
    })
  );
  await assertSucceeds(
    adminDb.collection("broadcast_notifications").doc("bcast_1").set({
      title: "Minesaf AI v2.1 Live",
      message: "Plan queueing and Referral rewards are now active!",
      category: "general",
      actionUrl: "https://minesaf.in/help",
      sentBy: ADMIN_EMAIL,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("broadcast_notifications").get());
  await assertFails(
    aliceDb.collection("broadcast_notifications").doc("bcast_fake").set({
      title: "Fake",
      message: "Spoof",
      category: "alert",
      sentBy: "alice@gmail.com",
      createdAt: now,
    })
  );

  // Referral config readable by users, writable only by Admin
  await assertSucceeds(
    adminDb.collection("app_config").doc("referral").set({
      configType: "referral",
      payload: {
        globalEnabled: true,
        downloadPageUrl: "https://minesaf.in/download",
        bonus1MonthInr: 29,
        bonus3MonthInr: 99,
        bonus1YearInr: 189,
      },
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("app_config").doc("referral").get());
  await assertFails(
    aliceDb.collection("app_config").doc("referral").update({
      payload: { globalEnabled: false },
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Ads config (AdMob unit IDs, toggles & intervals): Admin writes, signed-in reads, user writes blocked
  await assertSucceeds(
    adminDb.collection("app_config").doc("ads").set({
      configType: "ads",
      payload: {
        adsEnabled: true,
        appOpenEnabled: true,
        rewardedEnabled: true,
        bannerEnabled: true,
        nativeEnabled: true,
        interstitialEnabled: true,
        nativeInterval: 4,
        interstitialCooldownSec: 90,
        appOpenCooldownSec: 120,
      },
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("app_config").doc("ads").get());
  await assertFails(
    aliceDb.collection("app_config").doc("ads").update({
      payload: { adsEnabled: false },
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("v3.0 Studio controls, fsqnovXXXX referrals, Razorpay payment lifecycle, unique Subscription IDs & Admin Success/Fail overrides", async () => {
  const now = new Date(Date.now() - 3000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // 1. Studio controls config: Admin writes, signed-in reads, regular user writes blocked
  await assertSucceeds(
    adminDb.collection("app_config").doc("studio_controls").set({
      configType: "studio_controls",
      payload: {
        dailyFreeLimit: 3,
        midnightResetEnabled: true,
        minHashtags: 1,
        maxHashtags: 50,
        defaultHashtags: 15,
        allowTitleOutput: true,
        allowDescriptionOutput: true,
        allowKeywordsOutput: true,
        allowHashtagsOutput: true,
        pasteLinkEnabled: true,
        uploadVideoEnabled: true,
        maintenanceMode: false,
        announcementBanner: "Welcome to Minesaf AI!",
      },
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("app_config").doc("studio_controls").get());
  await assertFails(
    aliceDb.collection("app_config").doc("studio_controls").update({
      payload: { maintenanceMode: true },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2. fsqnovXXXX referral code creation and profile initialization with activeSubscriptionId & totalPaidInr
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_v3", {
        referralCode: "fsqnov4821",
        activeSubscriptionId: "",
        totalPaidInr: 0,
        successfulPaymentsCount: 0,
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("fsqnov4821").set({
      code: "fsqnov4821",
      ownerUid: ALICE_UID,
      ownerDisplayName: "Aarav Sharma",
      createdAt: now,
    })
  );

  // 3. Client initiates Razorpay payment record with unique Subscription ID
  const subId = "MSUB-20261129-A7F9C2";
  const recId = "payrec_msub_20261129_a7f9c2";
  await assertSucceeds(
    aliceDb.collection("payment_records").doc(recId).set({
      subscriptionId: subId,
      paymentId: "",
      orderId: "",
      userId: ALICE_UID,
      userName: "Aarav Sharma",
      userEmail: "alice@gmail.com",
      planId: "plan_1m",
      planName: "1-Month Creator",
      durationDays: 30,
      baseAmountInr: 149,
      gstAmountInr: 27,
      amountInr: 176,
      creditsGranted: 100,
      mode: "test",
      status: "initiated",
      queued: false,
      signature: "",
      verificationMethod: "razorpay_sdk",
      adminNote: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation: Bob CANNOT read or mutate Alice's payment record
  await assertFails(bobDb.collection("payment_records").doc(recId).get());
  await assertFails(
    bobDb.collection("payment_records").doc(recId).update({
      status: "failed",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Client CANNOT mark successful or tamper with amountInr directly
  await assertFails(
    aliceDb.collection("payment_records").doc(recId).update({
      status: "successful",
      paymentId: "pay_RzpFake987654",
      updatedAt: new Date(Date.now() - 1400),
    })
  );
  await assertFails(
    aliceDb.collection("payment_records").doc(recId).update({
      status: "failed",
      amountInr: 1,
      updatedAt: new Date(Date.now() - 1400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planId: "plan_1m",
      planName: "1-Month Creator",
      dailyPlanQuota: 100,
      dailyFreeCredits: 100,
      isSubscribed: true,
      lastPaymentId: "pay_RzpFake987654",
      updatedAt: new Date(Date.now() - 1350),
    })
  );

  // Server/Admin finalizes payment as successful and grants subscription on user profile
  await assertSucceeds(
    adminDb.collection("payment_records").doc(recId).update({
      paymentId: "pay_RzpLive987654",
      status: "successful",
      queued: false,
      verificationMethod: "admin_override",
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      planId: "plan_1m",
      planName: "1-Month Creator",
      dailyPlanQuota: 100,
      dailyFreeCredits: 100,
      isSubscribed: true,
      subscriptionStatus: "active",
      planExpiresAt: new Date(Date.now() + 30 * 86400000),
      queuedPlans: [],
      lastPaymentId: "pay_RzpLive987654",
      activeSubscriptionId: subId,
      totalPaidInr: 176,
      successfulPaymentsCount: 1,
      lastResetDate: "2026-11-29",
      updatedAt: new Date(Date.now() - 1100),
    })
  );

  // Once finalized as successful, client CANNOT mutate the payment record
  await assertFails(
    aliceDb.collection("payment_records").doc(recId).update({
      status: "failed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Admin CAN manually override payment status to Failed or back to Successful with adminNote
  await assertSucceeds(
    adminDb.collection("payment_records").doc(recId).update({
      status: "failed",
      verificationMethod: "admin_override",
      adminNote: "Chargeback/refund processed by admin.",
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      planId: "free",
      planName: "Free + Ads",
      dailyPlanQuota: 3,
      dailyFreeCredits: 3,
      planExpiresAt: null,
      activeSubscriptionId: "",
      totalPaidInr: 0,
      successfulPaymentsCount: 0,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    adminDb.collection("payment_records").doc(recId).update({
      status: "successful",
      verificationMethod: "admin_override",
      adminNote: "Verified settlement in Razorpay dashboard.",
      updatedAt: new Date(Date.now() - 700),
    })
  );
});

test("Pre-login Help & Support tickets allow validated Open creates only; reads and status updates are Admin-only", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 2000);
  const ticketId = "ticket_login_001";
  const validTicket = {
    email: "creator@example.com",
    mobileNumber: "9876543210",
    problem: "Google Sign-In keeps dismissing on my phone.",
    status: "Open",
    userId: "",
    deviceId: "dev_abc123",
    deviceName: "Pixel 9",
    source: "login_screen",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    unauthDb.collection("help_support_tickets").doc(ticketId).set(validTicket)
  );
  await assertFails(
    unauthDb.collection("help_support_tickets").doc("ticket_bad_mobile").set({
      ...validTicket,
      mobileNumber: "12345",
    })
  );
  await assertFails(
    unauthDb.collection("help_support_tickets").doc("ticket_bad_status").set({
      ...validTicket,
      status: "Resolved",
    })
  );
  await assertFails(
    unauthDb.collection("help_support_tickets").doc("ticket_extra").set({
      ...validTicket,
      isAdmin: true,
    })
  );
  await assertFails(unauthDb.collection("help_support_tickets").doc(ticketId).get());
  await assertFails(unauthDb.collection("help_support_tickets").get());
  await assertFails(aliceDb.collection("help_support_tickets").doc(ticketId).get());
  await assertFails(aliceDb.collection("help_support_tickets").get());
  await assertFails(
    aliceDb.collection("help_support_tickets").doc(ticketId).update({
      status: "Resolved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("help_support_tickets").doc(ticketId).delete());

  await assertSucceeds(adminDb.collection("help_support_tickets").doc(ticketId).get());
  await assertSucceeds(adminDb.collection("help_support_tickets").get());
  await assertSucceeds(
    adminDb.collection("help_support_tickets").doc(ticketId).update({
      status: "Resolved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("help_support_tickets").doc(ticketId).update({
      status: "Open",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("help_support_tickets").doc(ticketId).delete());
});

test("Remote Festival Theme Engine (app_theme/live): signed-in get only, admin-only writes, strict field validation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  const now = new Date(Date.now() - 2000);
  const validTheme = {
    is_active: true, theme_version: 1, festival_id: "diwali_2026",
    canvas_bg_url: "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0736506839.firebasestorage.app/o/app_theme%2Fdiwali_v1.webp?alt=media",
    canvas_bg_opacity: 0.45, audience_mode: "selected_users", target_user_ids: [ALICE_UID],
    start_date: "2026-10-25", end_date: "2026-11-10", popup_enabled: true,
    popup_title: "Happy Diwali from SKRIPZO", popup_message: "Light up your scripts and SEO packs this season!",
    updatedAt: now,
  };

  await assertSucceeds(adminDb.collection("app_theme").doc("live").set(validTheme));
  await assertFails(unauthDb.collection("app_theme").doc("live").get());
  await assertFails(unauthDb.collection("app_theme").doc("live").set(validTheme));
  await assertSucceeds(aliceDb.collection("app_theme").doc("live").get());
  await assertFails(aliceDb.collection("app_theme").get());
  await assertFails(aliceDb.collection("app_theme").doc("live").update({ is_active: false, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(adminDb.collection("app_theme").doc("staging").set(validTheme));
  await assertFails(adminDb.collection("app_theme").doc("live").set({ ...validTheme, canvas_bg_opacity: 0.05 }));
  await assertFails(adminDb.collection("app_theme").doc("live").set({ ...validTheme, canvas_bg_url: "http://example.com/theme.webp" }));
  await assertFails(adminDb.collection("app_theme").doc("live").set({ ...validTheme, end_date: "10-11-2026" }));
  await assertFails(adminDb.collection("app_theme").doc("live").set({ ...validTheme, audience_mode: "beta_only" }));
  await assertFails(adminDb.collection("app_theme").doc("live").set({ ...validTheme, extra_field: "blocked" }));
  await assertSucceeds(adminDb.collection("app_theme").doc("live").set({ ...validTheme, theme_version: 2, canvas_bg_url: "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=", audience_mode: "all_users", target_user_ids: [], updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(adminDb.collection("app_theme").doc("live").set({ ...validTheme, canvas_bg_url: "data:text/html;base64,PHNjcmlwdD4=" }));
  await assertSucceeds(adminDb.collection("app_theme").doc("live").set({
    is_active: false, theme_version: 3, festival_id: "", canvas_bg_url: "", canvas_bg_opacity: 0.4,
    audience_mode: "off", target_user_ids: [], start_date: "", end_date: "", popup_enabled: false,
    popup_title: "", popup_message: "", updatedAt: new Date(Date.now() - 500),
  }));
});

test("Stories Manager & Privacy Rules (app_stories, likes, comments, app_stories_config)", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1500);

  // Cloudinary config is strictly admin-only
  await assertSucceeds(adminDb.collection("app_stories_config").doc("cloudinary").set({
    cloudinary_cloud_name: "demo_cloud",
    cloudinary_unsigned_preset: "skripzo_unsigned",
    updatedAt: now,
  }));
  await assertFails(aliceDb.collection("app_stories_config").doc("cloudinary").get());
  await assertFails(aliceDb.collection("app_stories_config").doc("cloudinary").set({
    cloudinary_cloud_name: "evil",
    cloudinary_unsigned_preset: "evil",
    updatedAt: now,
  }));

  // Admin publishes a story; signed-in users can read, cannot create/delete
  const storyData = {
    title: "New AI Update",
    caption: "Try the latest SEO tools",
    type: "image",
    media_url: "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=",
    fit_mode: "fit",
    cta_title: "Open",
    cta_url: "https://minesaf.in",
    share_url: "https://minesaf.in",
    is_active: true,
    likes_count: 0,
    comments_count: 0,
    created_by: ADMIN_EMAIL,
    created_at: now,
  };
  await assertSucceeds(adminDb.collection("app_stories").doc("story_1").set(storyData));
  await assertFails(unauthDb.collection("app_stories").doc("story_1").get());
  await assertSucceeds(aliceDb.collection("app_stories").doc("story_1").get());
  await assertFails(aliceDb.collection("app_stories").doc("story_evil").set(storyData));
  await assertFails(aliceDb.collection("app_stories").doc("story_1").delete());

  // Likes: owner creates/gets/deletes own like; list is ADMIN-ONLY to protect emails
  const aliceLike = {
    uid: ALICE_UID,
    user_name: "Alice Creator",
    user_email: "alice@gmail.com",
    active_plan: "Pro",
    created_at: now,
  };
  await assertSucceeds(aliceDb.collection("app_stories").doc("story_1").collection("likes").doc(ALICE_UID).set(aliceLike));
  await assertSucceeds(aliceDb.collection("app_stories").doc("story_1").update({ likes_count: 1 }));
  await assertFails(aliceDb.collection("app_stories").doc("story_1").update({ likes_count: 999 }));
  await assertSucceeds(aliceDb.collection("app_stories").doc("story_1").collection("likes").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("app_stories").doc("story_1").collection("likes").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("app_stories").doc("story_1").collection("likes").get());
  await assertSucceeds(adminDb.collection("app_stories").doc("story_1").collection("likes").get());

  // Comments: signed-in create/read; owner or admin can delete
  await assertSucceeds(aliceDb.collection("app_stories").doc("story_1").collection("comments").doc("c_1").set({
    uid: ALICE_UID,
    user_name: "Alice Creator",
    user_email: "alice@gmail.com",
    active_plan: "Pro",
    text: "Love this new update!",
    created_at: now,
  }));
  await assertFails(bobDb.collection("app_stories").doc("story_1").collection("comments").doc("c_1").delete());
  await assertSucceeds(adminDb.collection("app_stories").doc("story_1").collection("comments").doc("c_1").delete());
});

test("Referral Reward Payouts (admin-only private leaderboard records)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const payout = {
    referrer_uid: ALICE_UID,
    referrer_name: "Alice",
    period_key: "month",
    amount_inr: 500,
    note: "#1 monthly winner",
    paid_by: ADMIN_EMAIL,
    paid_at: new Date(Date.now() - 1000),
  };
  await assertFails(aliceDb.collection("referral_reward_payouts").doc("p_1").set(payout));
  await assertSucceeds(adminDb.collection("referral_reward_payouts").doc("p_1").set(payout));
  await assertFails(aliceDb.collection("referral_reward_payouts").get());
  await assertSucceeds(adminDb.collection("referral_reward_payouts").get());
});

test("Model Manager: secrets & logic are strictly admin-only, public metadata rejects prompts/keys", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  // 1. ai_admin_secrets/config — strictly Admin read/write, HTTPS proxy validation
  const secretsDoc = {
    primary_api_key: "AIzaSyTestPrimaryKey123",
    backup_api_key: "AIzaSyTestBackupKey456",
    proxy_endpoint_url: "https://api.minesaf.in/api/ai/generate",
    updated_by: ADMIN_EMAIL,
    updated_at: now,
  };
  await assertFails(aliceDb.collection("ai_admin_secrets").doc("config").set(secretsDoc));
  await assertFails(unauthDb.collection("ai_admin_secrets").doc("config").get());
  await assertFails(
    adminDb.collection("ai_admin_secrets").doc("config").set({
      ...secretsDoc,
      proxy_endpoint_url: "http://insecure.example/proxy",
    })
  );
  await assertSucceeds(adminDb.collection("ai_admin_secrets").doc("config").set(secretsDoc));
  await assertFails(aliceDb.collection("ai_admin_secrets").doc("config").get());
  await assertSucceeds(adminDb.collection("ai_admin_secrets").doc("config").get());

  // 2. ai_models_logic/{moduleId} — strictly Admin read/write
  const logicDoc = {
    module_id: "rankiq",
    display_name: "RankIQ + Poll",
    subtitle: "SEO titles, tags & community polls",
    is_hidden: false,
    is_visible: true,
    is_enabled: true,
    rollout_mode: "all_users",
    target_test_uids: [],
    temperature: 0.7,
    max_tokens: 4096,
    free_daily_limit: 10,
    paid_daily_limit: 100,
    use_google_search: false,
    system_prompt: "INTERNAL_PROTECTED_PROMPT_V1",
    badge: "SEO",
    provider_name: "OpenAI",
    api_base_url: "https://api.openai.com/v1/chat/completions",
    model_name: "gpt-4o-mini",
    api_key: "sk-test-per-model-key-1234",
    disabled_reason: "",
    logic_version: 1,
    testing_version: 0,
    history: [],
    updated_at: now,
  };
  await assertFails(aliceDb.collection("ai_models_logic").doc("rankiq").set(logicDoc));
  await assertFails(
    adminDb.collection("ai_models_logic").doc("rankiq").set({
      ...logicDoc,
      api_base_url: "http://insecure.example/v1/chat/completions",
    })
  );
  await assertSucceeds(adminDb.collection("ai_models_logic").doc("rankiq").set(logicDoc));
  await assertSucceeds(
    adminDb.collection("ai_models_logic").doc("rankiq").set({
      ...logicDoc,
      api_base_url: "",
      api_key: "",
    })
  );
  await assertFails(aliceDb.collection("ai_models_logic").doc("rankiq").get());
  await assertFails(unauthDb.collection("ai_models_logic").doc("rankiq").get());
  await assertSucceeds(adminDb.collection("ai_models_logic").doc("rankiq").get());

  // 3. ai_models_public/{moduleId} — signed-in read, admin write, strict no-prompt/no-key whitelist
  const publicDoc = {
    module_id: "rankiq",
    display_name: "RankIQ + Poll",
    subtitle: "SEO titles, tags & community polls",
    badge: "SEO",
    is_enabled: true,
    is_visible: true,
    is_hidden: false,
    rollout_mode: "all_users",
    target_test_uids: [],
    requires_subscription: true,
    credit_cost: 1,
    free_daily_limit: 10,
    paid_daily_limit: 100,
    sort_order: 10,
    disabled_reason: "",
    updated_at: now,
  };
  for (const forbiddenField of [
    ["system_prompt", "SHOULD_BE_REJECTED"],
    ["primary_api_key", "SHOULD_BE_REJECTED"],
    ["api_key", "SHOULD_BE_REJECTED"],
    ["provider_name", "OpenAI"],
    ["api_base_url", "https://api.openai.com/v1/chat/completions"],
    ["model_name", "gpt-4o-mini"],
  ]) {
    await assertFails(
      adminDb.collection("ai_models_public").doc("rankiq").set({
        ...publicDoc,
        [forbiddenField[0]]: forbiddenField[1],
      })
    );
  }
  await assertSucceeds(adminDb.collection("ai_models_public").doc("rankiq").set(publicDoc));
  await assertFails(unauthDb.collection("ai_models_public").doc("rankiq").get());
  await assertSucceeds(aliceDb.collection("ai_models_public").doc("rankiq").get());
  await assertFails(
    aliceDb.collection("ai_models_public").doc("rankiq").update({
      display_name: "Hacked",
    })
  );
  await assertSucceeds(adminDb.collection("ai_models_public").doc("rankiq").delete());
  await assertSucceeds(adminDb.collection("ai_models_logic").doc("rankiq").delete());
  await assertSucceeds(adminDb.collection("ai_admin_secrets").doc("config").delete());
});

test("Blocked users registry and notifications_broadcast enforce zero-trust access while allowing user fcmToken sync", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const emailHash = sha256("alice@gmail.com");

  await assertSucceeds(
    adminDb.collection("blocked_users").doc(emailHash).set({
      uid: ALICE_UID,
      email: "alice@gmail.com",
      blocked: true,
      reason: "Policy violation",
      createdAt: now,
    })
  );

  // Regular user can lookup own email hash or UID doc, cannot list collection or modify
  await assertSucceeds(aliceDb.collection("blocked_users").doc(emailHash).get());
  await assertSucceeds(aliceDb.collection("blocked_users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("blocked_users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("blocked_users").get());
  await assertFails(aliceDb.collection("blocked_users").doc(ALICE_UID).delete());

  // notifications_broadcast is strictly admin-only
  await assertSucceeds(
    adminDb.collection("notifications_broadcast").doc("n_001").set({
      title: "Live Launch",
      message: "Welcome creators",
      targetMode: "all_users",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("notifications_broadcast").get());
  await assertFails(aliceDb.collection("notifications_broadcast").doc("n_001").get());
  await assertSucceeds(adminDb.collection("notifications_broadcast").get());

  // Unblocked user can register their fcmToken
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "bob@gmail.com", "dev_bob_01"))
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      fcmToken: "fcm_sample_token_12345",
      fcmTokens: ["fcm_sample_token_12345"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Zero-trust billing: trial_usage & webhook_events server-only, no client entitlement/transaction/order forgery", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const emailHash = sha256("alice@gmail.com");

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("trial_usage").doc(emailHash).set({
      emailHash,
      email: "alice@gmail.com",
      usedTrialPlanId: "plan_pro",
      firstTrialUsedAtMillis: Date.now(),
    });
    await db.collection("webhook_events").doc("evt_test_001").set({
      provider: "razorpay",
      receivedAtMillis: Date.now(),
    });
    await db.collection("users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_zt", {
        hasUsedTrial: true,
        isTrialActive: false,
        isSubscribed: false,
      })
    );
    await db.collection("channel_review_orders").doc("ord_zt_001").set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      primaryPhone: "+919876543210",
      planId: "cr_quick",
      planTitle: "Quick Audit",
      basePrice: 499,
      gstEnabled: false,
      gstPercent: 0,
      gstAmount: 0,
      finalPayableAmount: 499,
      paymentVerified: false,
      status: "PENDING",
      caseStudyAllowed: false,
      termsAccepted: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  // 1. trial_usage & webhook_events completely unreadable & unwritable by any client
  await assertFails(unauthDb.collection("trial_usage").doc(emailHash).get());
  await assertFails(aliceDb.collection("trial_usage").doc(emailHash).get());
  await assertFails(adminDb.collection("trial_usage").doc(emailHash).get());
  await assertFails(aliceDb.collection("trial_usage").doc(emailHash).delete());
  await assertFails(aliceDb.collection("trial_usage").doc("fakehash").set({ fake: true }));
  await assertFails(aliceDb.collection("webhook_events").doc("evt_test_001").get());
  await assertFails(aliceDb.collection("webhook_events").doc("evt_fake").set({ fake: true }));

  // 2. Client cannot escalate subscription/trial flags
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ isSubscribed: true, updatedAt: now }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ isTrialActive: true, updatedAt: now }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ hasUsedTrial: false, updatedAt: now }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ expiresAtMillis: Date.now() + 9999999, updatedAt: now }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ razorpaySubscriptionId: "sub_fake123", updatedAt: now }));

  // 3. Transactions subcollection: PENDING create ok, direct SUCCESS blocked, PENDING->CANCELLED ok, amountInr tamper blocked
  const txRef = aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_zt_001");
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_forged").set({
      txId: "tx_forged",
      type: "subscription",
      gateway: "razorpay",
      planId: "plan_pro",
      planName: "Pro",
      billingType: "autopay",
      amountInr: 199,
      status: "SUCCESS",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    txRef.set({
      txId: "tx_zt_001",
      type: "subscription",
      gateway: "razorpay",
      planId: "plan_pro",
      planName: "Pro",
      billingType: "autopay",
      amountInr: 199,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(txRef.update({ status: "SUCCESS", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(txRef.update({ status: "CANCELLED", amountInr: 1, updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(txRef.update({ status: "CANCELLED", failureReason: "User cancelled", updatedAt: new Date(Date.now() - 400) }));

  // 4. Channel review order: client CANNOT forge paymentVerified=true or status=PAID_IN_REVIEW
  await assertFails(
    aliceDb.collection("channel_review_orders").doc("ord_zt_001").update({
      status: "PAID_IN_REVIEW",
      paymentStatus: "verified",
      paymentVerified: true,
      billingGateway: "google_play",
      purchaseToken: "tok_forged_1234567890",
      billingTxId: "tx_forged",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("SKRXXXXXX referral codes, onboarding/guide persistence booleans, and admin_secrets/transcript_api isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, "alice@gmail.com", "dev_alice_skr", {
        hasCompletedOnboarding: true,
        hasSeenAppGuide: false,
        hasDismissedReferralPrompt: false,
      })
    )
  );

  // User can persist popup completion flags
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hasSeenAppGuide: true,
      hasDismissedReferralPrompt: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unique SKRXXXXXX referral code claim succeeds; malformed codes fail
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("SKR9K4M2P").set({
      code: "SKR9K4M2P",
      ownerUid: ALICE_UID,
      ownerDisplayName: "Aarav",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referralCode: "SKR9K4M2P",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    aliceDb.collection("referral_codes").doc("INVALID1").set({
      code: "INVALID1",
      ownerUid: ALICE_UID,
      ownerDisplayName: "Aarav",
      createdAt: now,
    })
  );

  // Transcript API keys stay locked in admin_secrets/transcript_api and app_config/transcript_api is admin-only
  await assertSucceeds(
    adminDb.collection("admin_secrets").doc("transcript_api").set({
      secretType: "transcript_api",
      primary: { endpointUrl: "https://api.supadata.ai/v1/youtube/transcript", apiKey: "sd_secret_1", enabled: true },
      backup: { endpointUrl: "", apiKey: "", enabled: false },
      updatedBy: ADMIN_EMAIL,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("admin_secrets").doc("transcript_api").get());
  await assertFails(aliceDb.collection("app_config").doc("transcript_api").get());
  await assertSucceeds(adminDb.collection("admin_secrets").doc("transcript_api").get());
});



