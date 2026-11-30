const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: "thozstorez1@gmail.com",
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_999", {
    email: "thozstorez1@gmail.com",
    email_verified: false,
  });
}

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("products").where("active", "==", true).get());
  await assertFails(unauth.collection("app_settings").doc("public_config").get());
  await assertFails(unauth.collection("admin_secrets").doc("integrations").get());
  await assertFails(unauth.collection("purchases").where("userId", "==", ALICE_UID).get());
});

test("User profile: owner creates with zero balance, updates displayName/spend, cannot inflate balance", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Valid create
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Store",
      email: "alice@example.com",
      balance: 0,
      totalSpent: 0,
      totalEarned: 0,
      telegramUsername: "@alice_bot",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject creating profile with preloaded balance
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      balance: 500000,
      totalSpent: 0,
      totalEarned: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject cross-user profile read (PII protection)
  await assertFails(bob.collection("users").doc(ALICE_UID).get());

  // Reject user inflating own balance
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      balance: 999999,
      updatedAt: pastDate(1000),
    })
  );

  // Admin credits Alice's balance
  const admin = adminContext().firestore();
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).update({
      balance: 50000,
      updatedAt: pastDate(1000),
    })
  );

  // Alice spends 10000
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      balance: 40000,
      totalSpent: 10000,
      updatedAt: pastDate(500),
    })
  );

  // Reject shadow field injection
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Pro",
      isVerified: true,
      updatedAt: pastDate(200),
    })
  );
});

test("Email spoofing test: unverified admin email is rejected from admin settings and secrets", async () => {
  const spoof = spoofedAdminContext().firestore();
  const admin = adminContext().firestore();
  const ts = pastDate(3000);

  const publicSettingsPayload = {
    storeName: "PanelKu Hub",
    panelDomain: "https://panel.example.com",
    adminTelegramUsername: "@thozadmin",
    minWithdraw: 10000,
    price1gb: 2000,
    price2gb: 4000,
    price3gb: 6000,
    price4gb: 8000,
    price5gb: 10000,
    price6gb: 12000,
    price7gb: 14000,
    price8gb: 16000,
    price9gb: 18000,
    price10gb: 20000,
    priceUnli: 25000,
    priceAdp: 35000,
    updatedAt: ts,
  };

  const adminSecretsPayload = {
    panelDomain: "https://panel.example.com",
    pltaKey: "ptla_secret",
    pltcKey: "ptlc_secret",
    nestId: 1,
    eggId: 15,
    locationId: 1,
    telegramBotToken: "123456:ABC",
    telegramAdminChatId: "99887766",
    autoReportTelegram: true,
    kipayBaseUrl: "https://api.kipay.id",
    kipayMerchantCode: "M001",
    kipayApiKey: "kp_live_123",
    githubToken: "ghp_secret",
    githubOwner: "thoz",
    githubRepo: "panelku-web",
    githubBranch: "main",
    githubFilePath: "index.html",
    updatedAt: ts,
  };

  await assertFails(spoof.collection("app_settings").doc("public_config").set(publicSettingsPayload));
  await assertFails(spoof.collection("admin_secrets").doc("integrations").set(adminSecretsPayload));

  await assertSucceeds(admin.collection("app_settings").doc("public_config").set(publicSettingsPayload));
  await assertSucceeds(admin.collection("admin_secrets").doc("integrations").set(adminSecretsPayload));

  // Regular user can read public_config, NEVER admin_secrets
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection("app_settings").doc("public_config").get());
  await assertFails(alice.collection("admin_secrets").doc("integrations").get());
});

test("Marketplace products & user submissions approval workflow", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = adminContext().firestore();
  const ts = pastDate(5000);

  // Alice submits a Bot WA ZIP for admin approval
  await assertSucceeds(
    alice.collection("submissions").doc("sub_1").set({
      userId: ALICE_UID,
      sellerName: "Alice Store",
      title: "Bot WA Multi Device v5",
      category: "BOT_WA",
      description: "Script bot WhatsApp full fitur store + auto QRIS",
      price: 25000,
      fileName: "bot_wa_v5.zip",
      fileSizeBytes: 245000,
      downloadUrl: "https://github.com/example/bot.zip",
      telegramSent: true,
      status: "PENDING",
      adminNote: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice cannot self-approve submission
  await assertFails(
    alice.collection("submissions").doc("sub_1").update({
      status: "APPROVED",
      adminNote: "Self approved",
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read Alice's submission
  await assertFails(bob.collection("submissions").doc("sub_1").get());
  await assertFails(bob.collection("submissions").get());

  // Alice's scoped query works
  await assertSucceeds(alice.collection("submissions").where("userId", "==", ALICE_UID).get());

  // Admin approves submission & creates product in marketplace
  await assertSucceeds(
    admin.collection("submissions").doc("sub_1").update({
      status: "APPROVED",
      adminNote: "Lolos cek script aman",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    admin.collection("products").doc("prod_1").set({
      sellerId: ALICE_UID,
      sellerName: "Alice Store",
      title: "Bot WA Multi Device v5",
      category: "BOT_WA",
      description: "Script bot WhatsApp full fitur store + auto QRIS",
      price: 25000,
      fileName: "bot_wa_v5.zip",
      downloadUrl: "https://github.com/example/bot.zip",
      active: true,
      soldCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query active products, unfiltered query fails for Bob
  await assertSucceeds(bob.collection("products").where("active", "==", true).get());
  await assertFails(bob.collection("products").get());

  // Bob buys product: creates purchase + increments soldCount by 1
  await assertSucceeds(
    bob.collection("purchases").doc("pur_1").set({
      userId: BOB_UID,
      itemType: "PRODUCT",
      itemName: "Bot WA Multi Device v5",
      tierOrCategory: "BOT_WA",
      amount: 25000,
      status: "PAID",
      downloadUrl: "https://github.com/example/bot.zip",
      telegramReported: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bob.collection("products").doc("prod_1").update({
      soldCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot list Alice's purchases
  await assertFails(bob.collection("purchases").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(bob.collection("purchases").where("userId", "==", BOB_UID).get());
});

test("Transactions (Kipay top-up & withdraw) enforce ownership and admin approval", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = adminContext().firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    alice.collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      txType: "TOPUP_KIPAY",
      amount: 50000,
      method: "QRIS_KIPAY",
      accountTarget: "KIPAY-QRIS",
      accountName: "Alice",
      paymentUrl: "https://kipay.example.com/pay/123",
      referenceId: "KP-12345",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice cannot mark her own top-up as PAID
  await assertFails(
    alice.collection("transactions").doc("tx_1").update({
      status: "PAID",
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot query Alice's transactions
  await assertFails(bob.collection("transactions").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(alice.collection("transactions").where("userId", "==", ALICE_UID).get());

  // Admin confirms PAID
  await assertSucceeds(
    admin.collection("transactions").doc("tx_1").update({
      status: "PAID",
      updatedAt: pastDate(500),
    })
  );
});
