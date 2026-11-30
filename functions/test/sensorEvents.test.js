// Tests de los eventos de sensor (CU-13). Las reglas puras no necesitan nada; la function invocable
// y el aviso corren contra los emuladores (desde la raíz del repo):
//   firebase emulators:exec --only auth,firestore,functions --project demo-sensorpark "npm --prefix functions test"
// FCM no tiene emulador: el aviso se prueba con un `messaging` falso que anota lo que se mandó.
const { after, before, describe, test } = require("node:test");
const assert = require("node:assert/strict");
const { initializeApp, deleteApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, GeoPoint, Timestamp } = require("firebase-admin/firestore");
const {
  arrivingReservation, statusAfterSensorEvent, isUnconfirmedArrival, notifySensorDetectionAt,
} = require("../sensorEvents");
const { processReservationsAt } = require("../reservations");

const MINUTE = 60 * 1000;
const NOW = new Date("2026-11-30T15:00:00Z");
const at = (minutes) => new Date(NOW.getTime() + minutes * MINUTE);

// Una reserva como la leen las functions, con la llegada a `minutes` minutos de NOW.
const reservation = (minutes, extra = {}) => ({
  id: `r${minutes}`, status: "CONFIRMED", arrivesAt: at(minutes), toleranceUntil: at(minutes + 15), endsAt: at(minutes + 60),
  ...extra,
});

describe("qué reserva espera su auto", () => {
  test("una confirmada en su ventana de llegada", () =>
    assert.equal(arrivingReservation([reservation(10)], NOW).id, "r10"));

  test("una que llega dentro de más de 15 minutos todavía no", () =>
    assert.equal(arrivingReservation([reservation(20)], NOW), null));

  test("una vencida, una con check-in o una cancelada tampoco", () => {
    assert.equal(arrivingReservation([reservation(-20)], NOW), null);
    assert.equal(arrivingReservation([reservation(0, { status: "IN_USE" })], NOW), null);
    assert.equal(arrivingReservation([reservation(0, { status: "CANCELLED" })], NOW), null);
  });

  test("si hay dos, la que llega primero", () =>
    assert.equal(arrivingReservation([reservation(10), reservation(-5)], NOW).id, "r-5"));
});

describe("estado que deja un evento de sensor", () => {
  test("un auto en un lugar libre o reservado lo ocupa", () => {
    assert.deepEqual(statusAfterSensorEvent({ status: "FREE" }, true, [], NOW), { status: "OCCUPIED" });
    assert.deepEqual(statusAfterSensorEvent({ status: "RESERVED" }, true, [reservation(5)], NOW), { status: "OCCUPIED" });
  });

  test("un auto en un lugar ya ocupado no cambia nada", () =>
    assert.deepEqual(statusAfterSensorEvent({ status: "OCCUPIED" }, true, [], NOW), { status: "OCCUPIED" }));

  test("cuando el auto se va, el lugar queda libre", () =>
    assert.deepEqual(statusAfterSensorEvent({ status: "OCCUPIED" }, false, [], NOW), { status: "FREE" }));

  test("cuando el auto se va y otra reserva está por llegar, queda reservado", () =>
    assert.deepEqual(statusAfterSensorEvent({ status: "OCCUPIED" }, false, [reservation(5)], NOW), { status: "RESERVED" }));

  test("sin auto en un lugar libre o reservado no cambia nada", () => {
    assert.deepEqual(statusAfterSensorEvent({ status: "FREE" }, false, [], NOW), { status: "FREE" });
    assert.deepEqual(statusAfterSensorEvent({ status: "RESERVED" }, false, [reservation(5)], NOW), { status: "RESERVED" });
  });

  test("el auto de una reserva con check-in se va con el check-out", () =>
    assert.deepEqual(statusAfterSensorEvent({ status: "OCCUPIED", inUseBy: "r1" }, false, [], NOW), { problem: "IN_USE" }));

  test("un lugar fuera de servicio no informa", () => {
    assert.deepEqual(statusAfterSensorEvent({ status: "OUT_OF_SERVICE" }, true, [], NOW), { problem: "OUT_OF_SERVICE" });
    assert.deepEqual(statusAfterSensorEvent({ status: "OUT_OF_SERVICE" }, false, [], NOW), { problem: "OUT_OF_SERVICE" });
  });
});

describe("cuándo se le avisa al conductor", () => {
  test("cuando un lugar pasa a ocupado sin check-in", () => {
    assert.equal(isUnconfirmedArrival({ status: "RESERVED" }, { status: "OCCUPIED" }), true);
    assert.equal(isUnconfirmedArrival({ status: "FREE" }, { status: "OCCUPIED" }), true);
  });

  test("no cuando lo ocupa el check-in, ni cuando ya estaba ocupado o se libera", () => {
    assert.equal(isUnconfirmedArrival({ status: "RESERVED" }, { status: "OCCUPIED", inUseBy: "r1" }), false);
    assert.equal(isUnconfirmedArrival({ status: "OCCUPIED" }, { status: "OCCUPIED" }), false);
    assert.equal(isUnconfirmedArrival({ status: "OCCUPIED" }, { status: "FREE" }), false);
  });
});

// FCM falso: anota cada envío y responde OK.
function fakeMessaging() {
  const sent = [];
  return {
    sent,
    async sendEachForMulticast(message) {
      sent.push(message);
      return { responses: message.tokens.map(() => ({ success: true })), successCount: message.tokens.length };
    },
  };
}

describe("contra los emuladores", () => {
  const PROJECT = process.env.GCLOUD_PROJECT || "demo-sensorpark";
  const AUTH_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST || "127.0.0.1:9099";
  const FUNCTIONS_URL = `http://127.0.0.1:5001/${PROJECT}/southamerica-east1`;
  const UTN = { latitude: -34.5984, longitude: -58.4200 };
  let app;
  let auth;
  let db;
  let counter = 0;
  const unique = (prefix) => `${prefix}-${Date.now()}-${counter++}`;

  before(() => {
    app = initializeApp({ projectId: PROJECT }, "sensorEvents");
    auth = getAuth(app);
    db = getFirestore(app);
  });

  after(() => deleteApp(app));

  async function user(role = "DRIVER", tokens = []) {
    const email = `${unique("sensor")}@sensorpark.test`;
    const { uid } = await auth.createUser({ email, password: "sensorpark" });
    await auth.setCustomUserClaims(uid, { role });
    await db.doc(`users/${uid}`).set({ name: "Prueba", email, role, category: "STANDARD" });
    for (const token of tokens) await db.doc(`users/${uid}/devices/${token}`).set({ token });
    const response = await fetch(
      `http://${AUTH_HOST}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=demo`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email, password: "sensorpark", returnSecureToken: true }),
      });
    return { uid, token: (await response.json()).idToken };
  }

  async function parkingLot(status = "FREE") {
    const id = unique("lot-sensor");
    const ref = db.doc(`parkingLots/${id}`);
    await ref.set({
      name: "Playa de prueba", address: "Calle 123", location: new GeoPoint(UTN.latitude, UTN.longitude),
      toleranceMinutes: 15, geofenceRadiusMeters: 300, hourlyRate: 2500, adminUids: [],
    });
    await ref.collection("spots").doc("01").set({ code: "01", type: "STANDARD", status });
    return id;
  }

  async function call(name, data, who) {
    const response = await fetch(`${FUNCTIONS_URL}/${name}`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${who.token}` },
      body: JSON.stringify({ data }),
    });
    return response.json();
  }

  function inMinutes(minutes) {
    const date = new Date(Date.now() + minutes * MINUTE);
    date.setSeconds(0, 0);
    return date.toISOString();
  }

  const reserve = (who, lotId, minutes) => call("createReservation", {
    parkingLotId: lotId, arrivesAt: inMinutes(minutes), durationMinutes: 60, spotType: "STANDARD",
  }, who);

  const sense = (who, lotId, carDetected) => call("reportSensorEvent", { parkingLotId: lotId, spotId: "01", carDetected }, who);
  const spotStatus = async (lotId) => (await db.doc(`parkingLots/${lotId}/spots/01`).get()).get("status");

  async function eventually(read, timeoutMs = 10_000) {
    const until = Date.now() + timeoutMs;
    for (;;) {
      const value = await read();
      if (value || Date.now() > until) return value;
      await new Promise((resolve) => setTimeout(resolve, 250));
    }
  }

  test("sólo un ADMIN sensa un lugar", async () => {
    const response = await sense(await user("PARKING_ADMIN"), await parkingLot(), true);
    assert.equal(response.error.status, "PERMISSION_DENIED");
  });

  test("un auto ocupa el lugar libre y al irse lo deja libre", async () => {
    const admin = await user("ADMIN");
    const lotId = await parkingLot();
    assert.deepEqual((await sense(admin, lotId, true)).result, { status: "OCCUPIED", changed: true });
    assert.equal(await spotStatus(lotId), "OCCUPIED");
    assert.deepEqual((await sense(admin, lotId, true)).result, { status: "OCCUPIED", changed: false });
    assert.deepEqual((await sense(admin, lotId, false)).result, { status: "FREE", changed: true });
    assert.equal(await spotStatus(lotId), "FREE");
  });

  test("un auto en un lugar reservado lo ocupa y le marca el aviso a la reserva", async () => {
    const admin = await user("ADMIN");
    const driver = await user();
    const lotId = await parkingLot();
    const { result } = await reserve(driver, lotId, 5);
    assert.equal(await spotStatus(lotId), "RESERVED");

    assert.deepEqual((await sense(admin, lotId, true)).result, { status: "OCCUPIED", changed: true });
    // El trigger notifySensorDetection reacciona al cambio del lugar.
    const marked = await eventually(async () =>
      (await db.doc(`reservations/${result.reservationId}`).get()).get("notices.sensorDetected"));
    assert.ok(marked, "La reserva tendría que tener notices.sensorDetected");
    // La reserva sigue esperando el check-in: el conductor decide si es su auto.
    assert.equal((await db.doc(`reservations/${result.reservationId}`).get()).get("status"), "CONFIRMED");
  });

  test("con check-in hecho, el auto no se va por el sensor: IN_USE", async () => {
    const admin = await user("ADMIN");
    const driver = await user();
    const lotId = await parkingLot();
    const { result } = await reserve(driver, lotId, 5);
    await call("checkIn", { reservationId: result.reservationId, ...UTN }, driver);
    const response = await sense(admin, lotId, false);
    assert.equal(response.error.status, "FAILED_PRECONDITION");
    assert.equal(response.error.details.reason, "IN_USE");
    assert.equal(await spotStatus(lotId), "OCCUPIED");
  });

  test("un lugar fuera de servicio no informa: OUT_OF_SERVICE", async () => {
    const response = await sense(await user("ADMIN"), await parkingLot("OUT_OF_SERVICE"), true);
    assert.equal(response.error.details.reason, "OUT_OF_SERVICE");
  });

  // El aviso se prueba sin tocar el lugar, así el trigger del emulador no lo manda antes por el FCM real.
  async function reservationArriving(uid, minutes) {
    const lotId = unique("lot-aviso-sensor");
    await db.doc(`parkingLots/${lotId}`).set({ name: "Playa", toleranceMinutes: 15 });
    const arrivesAt = new Date(Date.now() + minutes * MINUTE);
    const ref = db.collection("reservations").doc();
    // Sin `userId` al crearla, para que notifyReservationCreated no intente mandar nada.
    await ref.set({
      parkingLotId: lotId, spotId: "07", spotCode: "07", spotType: "STANDARD",
      arrivesAt: Timestamp.fromDate(arrivesAt), durationMinutes: 60,
      endsAt: Timestamp.fromDate(new Date(arrivesAt.getTime() + 60 * MINUTE)),
      toleranceUntil: Timestamp.fromDate(new Date(arrivesAt.getTime() + 15 * MINUTE)),
      status: "CONFIRMED",
    });
    await ref.update({ userId: uid });
    return { ref, lotId };
  }

  test("le avisa al conductor una sola vez, como aviso de llegada", async () => {
    const { uid } = await user("DRIVER", ["tel-sensor"]);
    const { ref, lotId } = await reservationArriving(uid, 5);
    const messaging = fakeMessaging();

    assert.equal(await notifySensorDetectionAt(db, lotId, "07", new Date(), { messaging }), ref.id);
    assert.equal(messaging.sent.length, 1);
    assert.deepEqual(messaging.sent[0].tokens, ["tel-sensor"]);
    assert.equal(messaging.sent[0].data.type, "arrival_sensor_detected");
    assert.equal(messaging.sent[0].data.id, ref.id);
    assert.match(messaging.sent[0].data.body, /lugar 07/);

    assert.equal(await notifySensorDetectionAt(db, lotId, "07", new Date(), { messaging }), null);
    assert.equal(messaging.sent.length, 1);
  });

  test("no avisa a una reserva que todavía no está por llegar", async () => {
    const { uid } = await user("DRIVER", ["tel-sensor-2"]);
    const { lotId } = await reservationArriving(uid, 120);
    const messaging = fakeMessaging();
    assert.equal(await notifySensorDetectionAt(db, lotId, "07", new Date(), { messaging }), null);
    assert.equal(messaging.sent.length, 0);
  });

  test("si el lugar ya estaba ocupado al entrar la reserva en su ventana, avisa una vez", async () => {
    const { uid } = await user("DRIVER", ["tel-sensor-antes"]);
    // Lejos en el tiempo, para no cruzarse con las reservas de otros tests al correr el proceso.
    const arrivesAt = new Date(Date.now() + 4 * 24 * 60 * MINUTE + counter * 7 * MINUTE);
    arrivesAt.setSeconds(0, 0);
    const lotId = unique("lot-ocupado-antes");
    await db.doc(`parkingLots/${lotId}`).set({ name: "Playa", toleranceMinutes: 15 });
    // El auto llegó antes de la ventana: el lugar ya figura ocupado, sin check-in.
    await db.doc(`parkingLots/${lotId}/spots/07`).set({ code: "07", type: "STANDARD", status: "OCCUPIED" });
    const ref = db.collection("reservations").doc();
    await ref.set({
      parkingLotId: lotId, spotId: "07", spotCode: "07", spotType: "STANDARD",
      arrivesAt: Timestamp.fromDate(arrivesAt), durationMinutes: 60,
      endsAt: Timestamp.fromDate(new Date(arrivesAt.getTime() + 60 * MINUTE)),
      toleranceUntil: Timestamp.fromDate(new Date(arrivesAt.getTime() + 15 * MINUTE)),
      status: "CONFIRMED",
    });
    await ref.update({ userId: uid });
    const messaging = fakeMessaging();
    const sentToMe = () => messaging.sent.filter((m) => m.tokens.includes("tel-sensor-antes")).map((m) => m.data.type);

    // Antes de la ventana no pasa nada.
    await processReservationsAt(db, new Date(arrivesAt.getTime() - 30 * MINUTE), { messaging });
    assert.deepEqual(sentToMe(), []);

    const now = new Date(arrivesAt.getTime() - 10 * MINUTE);
    await processReservationsAt(db, now, { messaging });
    assert.deepEqual(sentToMe(), ["arrival_sensor_detected"]);
    // El lugar sigue ocupado por ese auto, y el conductor decide en el check-in.
    assert.equal((await db.doc(`parkingLots/${lotId}/spots/07`).get()).get("status"), "OCCUPIED");

    await processReservationsAt(db, new Date(now.getTime() + MINUTE), { messaging });
    assert.deepEqual(sentToMe(), ["arrival_sensor_detected"]);
  });

  test("con los avisos de llegada apagados, marca la reserva pero no manda nada", async () => {
    const { uid } = await user("DRIVER", ["tel-sensor-3"]);
    await db.doc(`users/${uid}`).update({ notificationsDisabled: ["ARRIVAL"] });
    const { ref, lotId } = await reservationArriving(uid, 5);
    const messaging = fakeMessaging();
    assert.equal(await notifySensorDetectionAt(db, lotId, "07", new Date(), { messaging }), ref.id);
    assert.equal(messaging.sent.length, 0);
  });
});
