package com.sensorpark.data.firebase

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.sensorpark.domain.model.DataErrorReason
import com.sensorpark.domain.model.SensorEventOutcome
import com.sensorpark.domain.model.SensorEventRejection
import com.sensorpark.domain.model.SpotStatus
import com.sensorpark.domain.repository.SensorRepository
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/** Los eventos de sensor a mano van por la function `reportSensorEvent` (functions/sensorEvents.js). */
class SensorRepositoryFirebase @Inject constructor(
    private val functions: FirebaseFunctions,
) : SensorRepository {

    override suspend fun reportEvent(
        parkingLotId: String,
        spotId: String,
        carDetected: Boolean,
    ): SensorEventOutcome = try {
        val data = mapOf("parkingLotId" to parkingLotId, "spotId" to spotId, "carDetected" to carDetected)
        val result = withTimeout(TIMEOUT_MS) {
            functions.getHttpsCallable(REPORT_SENSOR_EVENT).call(data).await()
        }.getData() as? Map<*, *>
        outcomeOf(result)
    } catch (e: FirebaseFunctionsException) {
        val reason = SensorEventRejection.from((e.details as? Map<*, *>)?.get("reason"))
        if (reason != null) SensorEventOutcome.Rejected(reason) else SensorEventOutcome.Failed(e.toReason())
    } catch (e: TimeoutCancellationException) {
        SensorEventOutcome.Failed(DataErrorReason.NO_CONNECTION)
    } catch (e: FirebaseNetworkException) {
        SensorEventOutcome.Failed(DataErrorReason.NO_CONNECTION)
    }

    private companion object {
        const val REPORT_SENSOR_EVENT = "reportSensorEvent"
        const val TIMEOUT_MS = 20_000L
    }
}

/** La respuesta de `reportSensorEvent`: `{ status, changed }`. Algo distinto es un error. */
internal fun outcomeOf(result: Map<*, *>?): SensorEventOutcome {
    val status = SpotStatus.from(result?.get("status")) ?: return SensorEventOutcome.Failed(DataErrorReason.UNKNOWN)
    return SensorEventOutcome.Applied(status, result?.get("changed") == true)
}
