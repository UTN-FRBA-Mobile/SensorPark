// Eventos de sensor y su efecto en las reservas (CU-13).
//
// Un sensor informa una sola cosa por lugar: si hay un auto o no. Llega por dos caminos que escriben
// lo mismo en el documento del lugar (`status` y `updatedAt`): el simulador (simulator.js) y la
// herramienta del ADMIN en la app, que llama a `reportSensorEvent` para "sensar" un lugar puntual.
//
// La reacción del sistema no depende de quién escribió: la dispara `notifySensorDetection` cuando un
// lugar pasa a OCCUPIED sin check-in. Si ese lugar tiene una reserva en su ventana de llegada, el
// sensor no sabe si el auto es del conductor o de otro, así que se le pregunta con un push: el toque
// abre el check-in, donde confirma que llegó o pide otro lugar.
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const logger = require("firebase-functions/logger");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const rules = require("./reservationRules");
const notifications = require("./notifications");

const MESSAGES = {
  OUT_OF_SERVICE: "El lugar está fuera de servicio: su sensor no informa.",
  IN_USE: "El lugar está en uso por una reserva con check-in: se libera con el check-out.",
};

const toDate = (value) => (value && typeof value.toDate === "function" ? value.toDate() : value);

function reservationOf(doc) {
  const data = doc.data();
  return {
    ...data,
    id: doc.id,
    arrivesAt: toDate(data.arrivesAt),
    endsAt: toDate(data.endsAt),
    toleranceUntil: toDate(data.toleranceUntil),
  };
}

// La reserva que está esperando su auto en ese lugar: confirmada, sin check-in, en su ventana de
// llegada y sin vencer. Si hubiera más de una, la que llega primero.
function arrivingReservation(reservations, now) {
  return reservations
    .filter((r) => r.status === "CONFIRMED" && rules.isInNowWindow(r.arrivesAt, now) && !rules.isExpired(r, now))
    .sort((a, b) => a.arrivesAt - b.arrivesAt)[0] || null;
}

// El estado que deja un evento de sensor. `spot` es { status, inUseBy }; `carDetected` dice si el
// sensor ve un auto; `reservations` son las reservas activas de ese lugar.
// Devuelve { status } con el estado nuevo (igual al actual si no cambia nada) o { problem } si el
// evento no se puede aplicar.
function statusAfterSensorEvent(spot, carDetected, reservations, now) {
  if (spot.status === "OUT_OF_SERVICE") return { problem: "OUT_OF_SERVICE" };
  if (carDetected) return { status: "OCCUPIED" };
  // El auto de una reserva con check-in se va con el check-out, que cierra la estadía.
  if (spot.inUseBy) return { problem: "IN_USE" };
  if (spot.status !== "OCCUPIED") return { status: spot.status };
  return { status: rules.spotStatusAfterRelease(reservations, now) };
}

// ¿Este cambio del lugar es un auto que llegó sin check-in? Es lo que dispara el aviso al conductor.
function isUnconfirmedArrival(before, after) {
  return Boolean(before && after) && before.status !== "OCCUPIED" && after.status === "OCCUPIED" && !after.inUseBy;
}

// Un evento de sensor sobre un lugar puntual, a pedido de un ADMIN. Datos:
// { parkingLotId, spotId, carDetected }. Devuelve { status, changed }.
exports.reportSensorEvent = onCall(async (request) => {
  if (!request.auth || request.auth.token.role !== "ADMIN") {
    throw new HttpsError("permission-denied", "Sólo un administrador puede simular un sensor.");
  }
  const data = request.data || {};
  if (typeof data.parkingLotId !== "string" || !data.parkingLotId) throw new HttpsError("invalid-argument", "Falta parkingLotId.");
  if (typeof data.spotId !== "string" || !data.spotId) throw new HttpsError("invalid-argument", "Falta spotId.");
  if (typeof data.carDetected !== "boolean") throw new HttpsError("invalid-argument", "Falta carDetected.");

  const db = getFirestore();
  const now = new Date();
  const spotRef = db.doc(`parkingLots/${data.parkingLotId}/spots/${data.spotId}`);
  const result = await db.runTransaction(async (tx) => {
    const spot = await tx.get(spotRef);
    if (!spot.exists) throw new HttpsError("not-found", "No existe ese lugar.");
    const reservations = (await tx.get(db.collection("reservations")
      .where("parkingLotId", "==", data.parkingLotId)
      .where("spotId", "==", data.spotId)
      .where("status", "in", rules.ACTIVE_STATUSES))).docs.map(reservationOf);

    const current = spot.get("status");
    const outcome = statusAfterSensorEvent(
      { status: current, inUseBy: spot.get("inUseBy") }, data.carDetected, reservations, now);
    if (outcome.problem) {
      throw new HttpsError("failed-precondition", MESSAGES[outcome.problem], { reason: outcome.problem });
    }
    const changed = outcome.status !== current;
    if (changed) tx.update(spotRef, { status: outcome.status, updatedAt: FieldValue.serverTimestamp() });
    return { status: outcome.status, changed };
  });

  logger.info("Evento de sensor", {
    lotId: data.parkingLotId,
    spotId: data.spotId,
    carDetected: data.carDetected,
    status: result.status,
    changed: result.changed,
    timestamp: now.toISOString(),
    source: "manual",
    uid: request.auth.uid,
  });
  return result;
});

// Lo que hace el trigger, con la hora como parámetro para poder probarlo. Marca el aviso en la
// reserva (`notices.sensorDetected`) dentro de una transacción, así sale una sola vez aunque el
// evento llegue repetido. Devuelve el id de la reserva avisada, o null.
async function notifySensorDetectionAt(db, lotId, spotId, now, { messaging } = {}) {
  const candidates = (await db.collection("reservations")
    .where("parkingLotId", "==", lotId)
    .where("spotId", "==", spotId)
    .where("status", "==", "CONFIRMED").get()).docs;
  const target = arrivingReservation(candidates.map(reservationOf), now);
  if (!target) return null;

  const ref = db.doc(`reservations/${target.id}`);
  const claimed = await db.runTransaction(async (tx) => {
    const current = reservationOf(await tx.get(ref));
    if (!arrivingReservation([current], now)) return null;
    if (current.notices && current.notices.sensorDetected) return null;
    tx.update(ref, { "notices.sensorDetected": Timestamp.fromDate(now) });
    return current;
  });
  if (!claimed) return null;

  logger.info("Auto detectado en un lugar reservado", { reservationId: claimed.id, uid: claimed.userId, lotId, spotId });
  try {
    await notifications.sendNotice(db, claimed.userId, "arrival_sensor_detected", claimed.id, claimed, { messaging });
  } catch (error) {
    logger.error("No se pudo mandar el aviso", { type: "arrival_sensor_detected", reservationId: claimed.id, error: error.message });
  }
  return claimed.id;
}

exports.notifySensorDetection = onDocumentUpdated("parkingLots/{lotId}/spots/{spotId}", async (event) => {
  if (!isUnconfirmedArrival(event.data.before.data(), event.data.after.data())) return;
  await notifySensorDetectionAt(getFirestore(), event.params.lotId, event.params.spotId, new Date());
});

exports.arrivingReservation = arrivingReservation;
exports.statusAfterSensorEvent = statusAfterSensorEvent;
exports.isUnconfirmedArrival = isUnconfirmedArrival;
exports.notifySensorDetectionAt = notifySensorDetectionAt;
