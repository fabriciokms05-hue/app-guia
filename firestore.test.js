const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_fabricio";
const ADMIN_EMAIL = "fabriciokms05@gmail.com";
const CUSTOMER_A_UID = "customer_alice";
const CUSTOMER_B_UID = "customer_bob";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedUnverifiedAdminContext() {
  return testEnv.authenticatedContext("attacker_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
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
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("vehicles").get());
  await assertFails(unauthDb.collection("service_orders").get());
  await assertFails(unauthDb.collection("appointments").get());
  await assertFails(
    unauthDb.collection("users").doc(CUSTOMER_A_UID).set({
      userId: CUSTOMER_A_UID,
      displayName: "Anon",
      email: "anon@test.com",
      role: "customer",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Email spoofing test: unverified admin email is rejected from admin actions", async () => {
  const spoofDb = spoofedUnverifiedAdminContext().firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("service_orders").get());
  await assertFails(
    spoofDb.collection("admins").doc("attacker_uid").set({
      userId: "attacker_uid",
      email: ADMIN_EMAIL,
      displayName: "Spoof",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile: customer can create/update own customer profile without role escalation or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Escalation to admin on create must fail
  await assertFails(
    aliceDb.collection("users").doc(CUSTOMER_A_UID).set({
      userId: CUSTOMER_A_UID,
      displayName: "Alice",
      email: "alice@test.com",
      role: "admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid customer profile create succeeds (no `id` field!)
  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_A_UID).set({
      userId: CUSTOMER_A_UID,
      displayName: "Alice Silva",
      email: "alice@test.com",
      phone: "11999998888",
      role: "customer",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update of phone succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_A_UID).update({
      phone: "11988887777",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Role escalation on update must fail
  await assertFails(
    aliceDb.collection("users").doc(CUSTOMER_A_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field update must fail
  await assertFails(
    aliceDb.collection("users").doc(CUSTOMER_A_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer cannot list all users (PII isolation)
  await assertFails(aliceDb.collection("users").get());
});

test("Vehicles: owner CRUD and filtered query succeed; cross-user and unfiltered queries fail", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A_UID).firestore();
  const bobDb = testEnv.authenticatedContext(CUSTOMER_B_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("vehicles").doc("veh_1").set({
      ownerUid: CUSTOMER_A_UID,
      ownerName: "Alice Silva",
      plate: "ABC1D23",
      brand: "Volkswagen",
      model: "Golf TSI",
      year: 2020,
      fuelType: "Gasolina",
      engine: "1.4 TSI",
      mileageKm: 54000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    aliceDb.collection("vehicles").where("ownerUid", "==", CUSTOMER_A_UID).get()
  );

  // Unfiltered list query by customer fails
  await assertFails(aliceDb.collection("vehicles").get());

  // Bob cannot read or update Alice's vehicle
  await assertFails(bobDb.collection("vehicles").doc("veh_1").get());
  await assertFails(
    bobDb.collection("vehicles").doc("veh_1").update({
      mileageKm: 1000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice cannot inject @DocumentId `id` field
  await assertFails(
    aliceDb.collection("vehicles").doc("veh_2").set({
      id: "veh_2",
      ownerUid: CUSTOMER_A_UID,
      ownerName: "Alice Silva",
      plate: "XYZ9K88",
      brand: "Honda",
      model: "Civic",
      year: 2022,
      fuelType: "Flex",
      mileageKm: 20000,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Service Orders: admin creates/updates; customer reads own and approves quote only when ORCAMENTO", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A_UID).firestore();
  const bobDb = testEnv.authenticatedContext(CUSTOMER_B_UID).firestore();
  const workshopDb = adminContext().firestore();
  const now = new Date(Date.now() - 5000);

  // Seed vehicle first (required by exists() invariant on service_orders)
  await assertSucceeds(
    aliceDb.collection("vehicles").doc("veh_1").set({
      ownerUid: CUSTOMER_A_UID,
      ownerName: "Alice Silva",
      plate: "ABC1D23",
      brand: "Volkswagen",
      model: "Golf TSI",
      year: 2020,
      fuelType: "Gasolina",
      mileageKm: 54000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot create service order directly
  await assertFails(
    aliceDb.collection("service_orders").doc("os_1").set({
      orderNumber: "OS-2026-001",
      customerUid: CUSTOMER_A_UID,
      customerName: "Alice Silva",
      vehicleId: "veh_1",
      vehicleLabel: "ABC1D23 • VW Golf TSI",
      mileageKm: 54000,
      status: "AGUARDANDO",
      complaint: "Falha em baixa rotação",
      dtcCodes: ["P0300"],
      estimatedTotalCents: 0,
      customerApproval: "PENDENTE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates service order for existing vehicle
  await assertSucceeds(
    workshopDb.collection("service_orders").doc("os_1").set({
      orderNumber: "OS-2026-001",
      customerUid: CUSTOMER_A_UID,
      customerName: "Alice Silva",
      vehicleId: "veh_1",
      vehicleLabel: "ABC1D23 • VW Golf TSI",
      mileageKm: 54000,
      status: "DIAGNOSTICO",
      complaint: "Falha em baixa rotação",
      dtcCodes: ["P0300", "P0302"],
      batteryVoltage: "12.5 V",
      fuelPressure: "3.9 bar",
      technicalFindings: "Bobina do cilindro 2 com fuga de centelha.",
      recommendedServices: "Troca da bobina 2 e jogo de velas.",
      estimatedTotalCents: 89000,
      customerApproval: "PENDENTE",
      technicianName: "Fabrício",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot approve before status is ORCAMENTO
  await assertFails(
    aliceDb.collection("service_orders").doc("os_1").update({
      customerApproval: "APROVADO",
      status: "APROVADO",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Admin moves status to ORCAMENTO
  await assertSucceeds(
    workshopDb.collection("service_orders").doc("os_1").update({
      status: "ORCAMENTO",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Alice approves ORCAMENTO -> transitions cleanly to APROVADO
  await assertSucceeds(
    aliceDb.collection("service_orders").doc("os_1").update({
      customerApproval: "APROVADO",
      status: "APROVADO",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot edit price or technical findings
  await assertFails(
    aliceDb.collection("service_orders").doc("os_1").update({
      estimatedTotalCents: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can query her own service orders; Bob cannot
  await assertSucceeds(
    aliceDb.collection("service_orders").where("customerUid", "==", CUSTOMER_A_UID).get()
  );
  await assertFails(bobDb.collection("service_orders").doc("os_1").get());
  await assertFails(bobDb.collection("service_orders").get());
});

test("Appointments: customer creates SOLICITADO and can cancel; admin confirms", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_A_UID).firestore();
  const workshopDb = adminContext().firestore();
  const now = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("vehicles").doc("veh_1").set({
      ownerUid: CUSTOMER_A_UID,
      ownerName: "Alice Silva",
      plate: "ABC1D23",
      brand: "Volkswagen",
      model: "Golf TSI",
      year: 2020,
      fuelType: "Gasolina",
      mileageKm: 54000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot create already CONFIRMADO
  await assertFails(
    aliceDb.collection("appointments").doc("apt_1").set({
      customerUid: CUSTOMER_A_UID,
      customerName: "Alice Silva",
      vehicleId: "veh_1",
      vehicleLabel: "ABC1D23 • VW Golf TSI",
      preferredDate: "20/12/2026",
      preferredTime: "09:30",
      serviceType: "Diagnóstico Eletrônico",
      status: "CONFIRMADO",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid appointment create
  await assertSucceeds(
    aliceDb.collection("appointments").doc("apt_1").set({
      customerUid: CUSTOMER_A_UID,
      customerName: "Alice Silva",
      vehicleId: "veh_1",
      vehicleLabel: "ABC1D23 • VW Golf TSI",
      preferredDate: "20/12/2026",
      preferredTime: "09:30",
      serviceType: "Diagnóstico Eletrônico",
      notes: "Luz da injeção acesa",
      status: "SOLICITADO",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin confirms
  await assertSucceeds(
    workshopDb.collection("appointments").doc("apt_1").update({
      status: "CONFIRMADO",
      workshopNotes: "Box 2 reservado",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Customer cancels
  await assertSucceeds(
    aliceDb.collection("appointments").doc("apt_1").update({
      status: "CANCELADO",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
