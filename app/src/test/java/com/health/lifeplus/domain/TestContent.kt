package com.health.lifeplus.domain

import java.io.File
import java.sql.DriverManager

/** The real bundled text database, so tests also prove every key the code uses resolves. */
object TestContent {
    val dbFile: File by lazy {
        listOf("src/main/assets/database/lifeplus_text.db", "app/src/main/assets/database/lifeplus_text.db")
            .map { File(it) }
            .first { it.exists() }
    }

    fun rows(lang: String): Map<String, String> =
        DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}").use { db ->
            db.prepareStatement("SELECT key, value FROM app_text WHERE lang = ?").use { st ->
                st.setString(1, lang)
                st.executeQuery().use { rs ->
                    buildMap { while (rs.next()) put(rs.getString(1), rs.getString(2)) }
                }
            }
        }

    /** English rows (flat keys). */
    val raw: Map<String, String> by lazy { rows("en") }

    /** Chinese rows laid over English, as the app does. */
    val chinese: Map<String, String> by lazy { raw + rows("zh") }

    val bundled: HealthContent by lazy { HealthContent.fromFlat(raw) }
}
