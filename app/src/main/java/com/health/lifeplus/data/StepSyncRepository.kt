package com.health.lifeplus.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.health.lifeplus.data.local.LifePlusDatabase
import com.health.lifeplus.data.local.RecordEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

@Singleton
class StepSyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: LifePlusDatabase,
    private val profilesRepository: ProfilesRepository,
    private val clock: DeviceClock,
) {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    suspend fun syncTodayIfPossible(): Boolean {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return false
        val steps = readStepCounter(sensorManager, sensor) ?: return false
        if (steps <= 0f) return false
        val profileId = profilesRepository.ensureActiveProfile()
        val item = database.items().byBuiltInKey(profileId, "steps") ?: return false
        val day = clock.today().toString()
        val existing = database.records().forItemDay(profileId, day, item.id)
            .filter { it.source == SOURCE_SENSOR }
        existing.forEach { database.records().delete(it.id) }
        database.records().insert(
            RecordEntity(
                profileId = profileId,
                itemId = item.id,
                localDate = day,
                localTime = clock.time().format(timeFormat),
                timeZone = clock.zone().id,
                value = steps.toDouble(),
                secondValue = null,
                unitSnapshot = item.unitLabel,
                source = SOURCE_SENSOR,
                estimated = false,
                note = null,
                sessionId = null,
            ),
        )
        return true
    }

    fun isAvailable(): Boolean {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        return sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    private suspend fun readStepCounter(manager: SensorManager, sensor: Sensor): Float? =
        suspendCancellableCoroutine { cont ->
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    manager.unregisterListener(this)
                    if (cont.isActive) cont.resume(event.values.firstOrNull())
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            cont.invokeOnCancellation { manager.unregisterListener(listener) }
        }

    private companion object {
        const val SOURCE_SENSOR = "sensor"
    }
}