package com.health.lifeplus.domain

private val taggedLine = Regex("^@(\\S+)\\s+(.*)$")

fun decodeHabitNotes(text: String?): Map<String, String> {
    if (text.isNullOrBlank()) return emptyMap()
    val lines = text.lines()
    if (lines.none { it.trimStart().startsWith("@") }) {
        return linkedMapOf("_" to text.trim())
    }
    val map = linkedMapOf<String, String>()
    for (raw in lines) {
        val match = taggedLine.matchEntire(raw.trim()) ?: continue
        val value = match.groupValues[2].trim()
        if (value.isNotEmpty()) map[match.groupValues[1]] = value
    }
    return map
}

fun encodeHabitNotes(notes: Map<String, String>): String =
    notes.entries
        .asSequence()
        .map { it.key.trim() to it.value.trim() }
        .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
        .joinToString("\n") { (key, value) -> "@$key $value" }
