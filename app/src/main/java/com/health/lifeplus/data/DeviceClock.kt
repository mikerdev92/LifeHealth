package com.health.lifeplus.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

class DeviceClock @Inject constructor() {
    fun today(): LocalDate = LocalDate.now()
    fun time(): LocalTime = LocalTime.now().withSecond(0).withNano(0)
    fun zone(): ZoneId = ZoneId.systemDefault()
    fun instant(): Instant = Instant.now()
}
