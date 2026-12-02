const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "super_admin_001";
const ADMIN_EMAIL = "muhammadhuasin9011@gmail.com";
const REMOTE_ADMIN_UID = "remote_admin_789";
const REMOTE_ADMIN_EMAIL = "partner@kasirin.id";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write any store collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/products/prod_1`).set({
      categoryId: "cat_1",
      categoryName: "Minuman",
      sku: "SKU-001",
      barcode: "8990001",
      name: "Es Teh",
      unit: "gelas",
      costPrice: 2000,
      sellPrice: 5000,
      stock: 50,
      minStock: 5,
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: uninvited Bob cannot read or mutate Alice's store data", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@kasirin.id",
      storeName: "Warung Alice",
      role: "admin",
      active: true,
      adminEmails: ["alice@kasirin.id"],
      memberEmails: ["alice@kasirin.id"],
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().doc(`users/${ALICE_UID}/products/prod_1`).set({
      categoryId: "cat_1",
      categoryName: "Makanan",
      sku: "SKU-002",
      barcode: "",
      name: "Nasi Goreng",
      unit: "porsi",
      costPrice: 10000,
      sellPrice: 18000,
      stock: 20,
      minStock: 5,
      active: true,
      memberEmails: ["alice@kasirin.id"],
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@evil.com",
    email_verified: true,
  }).firestore();
  await assertFails(bobDb.doc(`users/${ALICE_UID}/products/prod_1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/products/prod_1`).update({
      stock: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Bootstrapped Admin accesses remote store only with verified email", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@kasirin.id",
      storeName: "Warung Alice",
      role: "admin",
      active: true,
      adminEmails: ["alice@kasirin.id"],
      memberEmails: ["alice@kasirin.id"],
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().doc(`users/${ALICE_UID}/products/prod_1`).set({
      categoryId: "cat_1",
      categoryName: "Minuman",
      sku: "SKU-101",
      barcode: "89912345",
      name: "Kopi Susu",
      unit: "cup",
      costPrice: 6000,
      sellPrice: 15000,
      stock: 30,
      minStock: 5,
      active: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Email spoofing test: unverified email MUST be rejected
  const spoofedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedAdminDb.collection(`users/${ALICE_UID}/products`).get());

  // Verified bootstrapped admin can remotely list and edit store
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(verifiedAdminDb.collection("users").get());
  await assertSucceeds(verifiedAdminDb.collection(`users/${ALICE_UID}/products`).get());
  await assertSucceeds(
    verifiedAdminDb.doc(`users/${ALICE_UID}/products/prod_1`).update({
      stock: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Invited remote admin can list with memberEmails filter and manage store", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@kasirin.id",
      storeName: "Warung Alice",
      role: "admin",
      active: true,
      adminEmails: ["alice@kasirin.id", REMOTE_ADMIN_EMAIL],
      memberEmails: ["alice@kasirin.id", REMOTE_ADMIN_EMAIL],
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().doc(`users/${ALICE_UID}/products/prod_1`).set({
      categoryId: "cat_1",
      categoryName: "Minuman",
      sku: "SKU-101",
      barcode: "",
      name: "Es Jeruk",
      unit: "cup",
      costPrice: 4000,
      sellPrice: 10000,
      stock: 20,
      minStock: 5,
      active: true,
      memberEmails: ["alice@kasirin.id", REMOTE_ADMIN_EMAIL],
      createdAt: now,
      updatedAt: now,
    });
  });

  const remoteDb = testEnv.authenticatedContext(REMOTE_ADMIN_UID, {
    email: REMOTE_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Filtered query matches rule
  await assertSucceeds(
    remoteDb.collection("users").where("memberEmails", "array-contains", REMOTE_ADMIN_EMAIL).get()
  );
  await assertSucceeds(
    remoteDb.collection(`users/${ALICE_UID}/products`).where("memberEmails", "array-contains", REMOTE_ADMIN_EMAIL).get()
  );
  // Unfiltered query on remote store rejected for non-bootstrapped remote user
  await assertFails(remoteDb.collection(`users/${ALICE_UID}/products`).get());
});
