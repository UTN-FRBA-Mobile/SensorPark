const { setGlobalOptions } = require("firebase-functions/v2");
const { onDocumentCreated, onDocumentWritten } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineString } = require("firebase-functions/params");
const logger = require("firebase-functions/logger");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { seed } = require("./seed");
const { affectsCounters, recountParkingLot } = require("./counters");
const simulator = require("./simulator");

// Tiene que ser la misma región que se eligió al crear la base de Firestore.
setGlobalOptions({ region: "southamerica-east1", maxInstances: 5 });

initializeApp();
const db = getFirestore();
// Después de setGlobalOptions: si se carga antes, sus functions quedan en la región por defecto.
const reservations = require("./reservations");
const { sendPush, sendNotice } = require("./notifications");

// DRIVER: conductor, el usuario final. PARKING_ADMIN: crea y administra estacionamientos (los que
// lo tienen en `adminUids`). ADMIN: superusuario del sistema, sólo para desarrollo y pruebas.
const ROLES = ["DRIVER", "PARKING_ADMIN", "ADMIN"];
const INITIAL_CATEGORY = "STANDARD";
const ADMIN_EMAILS = defineString("ADMIN_EMAILS", { default: "" });

function requireAdmin(request) {
  if (!request.auth || request.auth.token.role !== "ADMIN") {
    throw new HttpsError("permission-denied", "Sólo un administrador puede hacer esto.");
  }
}

// El claim es la fuente de verdad (lo leen las reglas). `users/{uid}.role` es el aviso
// para que la app refresque el token; el dueño no puede escribir ese campo.
async function setRole(uid, role) {
  await getAuth().setCustomUserClaims(uid, { role });
  await db.doc(`users/${uid}`).set({ role }, { merge: true });
}

// Roles que un usuario puede elegir al registrarse. ADMIN no: sale sólo de ADMIN_EMAILS.
const SELF_SERVICE_ROLES = ["DRIVER", "PARKING_ADMIN"];

// Asigna el rol de una cuenta nueva: el que pidió al registrarse (`requestedRole`), DRIVER si no
// pidió ninguno, o ADMIN si su email está en ADMIN_EMAILS. Completa los datos del perfil que falten.
exports.assignInitialRole = onDocumentCreated("users/{uid}", async (event) => {
  const uid = event.params.uid;
  const profile = event.data.data();
  const user = await getAuth().getUser(uid);
  const currentRole = user.customClaims && user.customClaims.role;

  const missing = { requestedRole: FieldValue.delete() };
  if (!profile.email && user.email) missing.email = user.email;
  if (!profile.category) missing.category = INITIAL_CATEGORY;

  if (currentRole) {
    // La cuenta ya tenía rol y su documento se volvió a crear: sólo se repone el aviso.
    await event.data.ref.set({ ...missing, role: currentRole }, { merge: true });
    return;
  }

  const admins = ADMIN_EMAILS.value().split(",").map((e) => e.trim().toLowerCase()).filter(Boolean);
  const role = admins.includes((user.email || "").toLowerCase())
    ? "ADMIN"
    : SELF_SERVICE_ROLES.includes(profile.requestedRole) ? profile.requestedRole : "DRIVER";
  await event.data.ref.set(missing, { merge: true });
  await setRole(uid, role);
  logger.info("Rol inicial asignado", { uid, role });
});

// Un ADMIN cambia el rol de otro usuario. Datos: { uid, role }.
exports.assignRole = onCall(async (request) => {
  requireAdmin(request);
  const { uid, role } = request.data || {};
  if (typeof uid !== "string" || !ROLES.includes(role)) {
    throw new HttpsError("invalid-argument", "Se espera { uid, role } con un rol válido.");
  }
  await setRole(uid, role);
  return { uid, role };
});

// Un administrador carga (o restablece) los datos semilla en la base. Ver seed.js.
exports.loadSeed = onCall(async (request) => {
  if (!request.auth || !["ADMIN", "PARKING_ADMIN"].includes(request.auth.token.role)) {
    throw new HttpsError("permission-denied", "Sólo un administrador puede hacer esto.");
  }
  const result = await seed(db);
  logger.info("Semilla cargada", result);
  return result;
});

// Mantiene los contadores de lugares del estacionamiento (ver counters.js) cada vez que se crea,
// borra o cambia uno de sus lugares: lo dispara el simulador, la consola o su administrador.
exports.updateFreeSpotCounters = onDocumentWritten("parkingLots/{lotId}/spots/{spotId}", async (event) => {
  if (!affectsCounters(event.data.before.data(), event.data.after.data())) return;
  await recountParkingLot(db, event.params.lotId);
});

// Reservas y lista de espera (ver reservations.js y docs/reservation-rules.md).
exports.createReservation = reservations.createReservation;
exports.cancelReservation = reservations.cancelReservation;
exports.reassignSpot = reservations.reassignSpot;
exports.checkIn = reservations.checkIn;
exports.checkOut = reservations.checkOut;
exports.joinWaitlist = reservations.joinWaitlist;
exports.leaveWaitlist = reservations.leaveWaitlist;
exports.acceptWaitlistOffer = reservations.acceptWaitlistOffer;
exports.declineWaitlistOffer = reservations.declineWaitlistOffer;
exports.offerReleasedSpots = reservations.offerReleasedSpots;
exports.processReservations = reservations.processReservations;

// Panel del administrador de estacionamiento (T22): lo que las reglas solas no pueden validar.
const admin = require("./admin");
exports.setSpotService = admin.setSpotService;
exports.deleteSpot = admin.deleteSpot;

// Eventos de sensor (CU-13, ver sensorEvents.js): la herramienta del ADMIN para sensar un lugar y el
// aviso al conductor cuando detectan un auto en su lugar reservado, venga del simulador o de esa
// herramienta.
const sensorEvents = require("./sensorEvents");
exports.reportSensorEvent = sensorEvents.reportSensorEvent;
exports.notifySensorDetection = sensorEvents.notifySensorDetection;

// Confirma al conductor que su reserva quedó registrada. Le llega también a sus otros dispositivos.
exports.notifyReservationCreated = onDocumentCreated("reservations/{reservationId}", async (event) => {
  const reservation = event.data.data();
  if (!reservation.userId) return;
  await sendNotice(db, reservation.userId, "reservationConfirmed", event.params.reservationId, {
    spotCode: reservation.spotCode,
    arrivesAt: reservation.arrivesAt.toDate(),
  });
});

// Un teléfono es de quien tiene la sesión abierta. Si su token se registra en otra cuenta (otra
// persona inició sesión en el mismo teléfono sin que la anterior cerrara bien la suya), se le saca a
// la cuenta anterior, así sus avisos no le llegan al que tiene el teléfono ahora.
exports.claimDevice = onDocumentWritten("users/{uid}/devices/{deviceId}", async (event) => {
  const device = event.data.after.data();
  if (!device || !device.token) return;
  const sameToken = await db.collectionGroup("devices").where("token", "==", device.token).get();
  // Gana el registro más nuevo: si los dos triggers corren casi juntos, no se borran entre sí.
  const mine = event.data.after.updateTime;
  const others = sameToken.docs.filter((d) =>
    d.ref.path !== event.data.after.ref.path && d.updateTime.toMillis() < mine.toMillis());
  await Promise.all(others.map((d) => d.ref.delete()));
  const legacy = await db.collection("users").where("fcmToken", "==", device.token).get();
  await Promise.all(legacy.docs.filter((d) => d.id !== event.params.uid)
    .map((d) => d.ref.update({ fcmToken: FieldValue.delete() })));
  if (others.length > 0) logger.info("Dispositivo pasado a otra cuenta", { uid: event.params.uid, removed: others.length });
});

// La usa la pantalla de diagnóstico de la app: manda una push al propio usuario para
// verificar de punta a punta Functions + FCM.
exports.sendTestPush = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Hay que iniciar sesión.");
  // Sin preferencias: el usuario la pide a propósito.
  const sent = await sendPush(db, [request.auth.uid], {
    type: "test",
    id: String(Date.now()),
    title: "Push de prueba",
    body: "Functions y FCM están funcionando.",
  });
  if (sent === 0) {
    throw new HttpsError("failed-precondition", "No hay un token FCM válido registrado para este usuario.");
  }
  return { sent };
});

// Simulador de sensores (ver simulator.js). Corre cada minuto y reparte los cambios a lo largo de
// ese minuto, según el escenario, el intervalo y la pausa de `config/simulator`. Sin ese documento
// queda en pausa. Los contadores los actualiza updateFreeSpotCounters.
exports.simulateSensors = onSchedule(
  { schedule: "every 1 minutes", timeoutSeconds: 90 },
  () => simulator.runSimulation(db),
);
