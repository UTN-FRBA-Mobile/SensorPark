package com.sensorpark.domain.repository

import com.sensorpark.domain.model.SensorEventOutcome

/**
 * Eventos de sensor informados a mano por un ADMIN, para probar la reacción del sistema sobre un
 * lugar puntual (CU-13). El backend los trata igual que a los del simulador: si el lugar tenía una
 * reserva por llegar, le avisa al conductor.
 */
interface SensorRepository {
    /** El sensor del lugar [spotId] detectó un auto ([carDetected]) o que el auto se fue. */
    suspend fun reportEvent(parkingLotId: String, spotId: String, carDetected: Boolean): SensorEventOutcome
}
