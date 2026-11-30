package com.sensorpark.domain.model

/** Por qué el backend no aplicó un evento de sensor. */
enum class SensorEventRejection {
    /** El lugar está fuera de servicio: su sensor no informa. */
    OUT_OF_SERVICE,

    /** El auto de una reserva con check-in se va con el check-out, no por el sensor. */
    IN_USE;

    companion object {
        fun from(value: Any?): SensorEventRejection? = entries.firstOrNull { it.name == value }
    }
}

/** Lo que pasó con un evento de sensor informado a mano (CU-13). */
sealed interface SensorEventOutcome {
    /** Se aplicó: [status] es el estado en que quedó el lugar y [changed] si cambió. */
    data class Applied(val status: SpotStatus, val changed: Boolean) : SensorEventOutcome

    data class Rejected(val reason: SensorEventRejection) : SensorEventOutcome

    data class Failed(val reason: DataErrorReason) : SensorEventOutcome
}
