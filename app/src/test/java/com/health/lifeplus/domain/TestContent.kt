package com.health.lifeplus.domain

import com.health.lifeplus.data.HealthContentJson
import java.io.File

/** The real bundled health_content.json, so tests also prove the file parses and keys resolve. */
object TestContent {
    val raw: Map<String, Any?> by lazy {
        val file = listOf("src/main/assets/health_content.json", "app/src/main/assets/health_content.json")
            .map { File(it) }
            .first { it.exists() }
        HealthContentJson.parse(file.readText())
    }

    val bundled: HealthContent by lazy { HealthContent(raw) }
}
