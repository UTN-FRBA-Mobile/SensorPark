package com.sensorpark.data.firebase

import com.sensorpark.domain.model.DataErrorReason
import com.sensorpark.domain.model.SensorEventOutcome
import com.sensorpark.domain.model.SpotStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class SensorEventOutcomeTest {
    @Test
    fun `la respuesta de la function trae el estado en que quedó el lugar`() {
        assertEquals(
            SensorEventOutcome.Applied(SpotStatus.OCCUPIED, changed = true),
            outcomeOf(mapOf("status" to "OCCUPIED", "changed" to true)),
        )
        assertEquals(
            SensorEventOutcome.Applied(SpotStatus.FREE, changed = false),
            outcomeOf(mapOf("status" to "FREE", "changed" to false)),
        )
    }

    @Test
    fun `una respuesta sin estado conocido es un error`() {
        assertEquals(SensorEventOutcome.Failed(DataErrorReason.UNKNOWN), outcomeOf(null))
        assertEquals(SensorEventOutcome.Failed(DataErrorReason.UNKNOWN), outcomeOf(mapOf("status" to "ROTO")))
    }
}
