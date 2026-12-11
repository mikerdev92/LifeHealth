package com.health.lifeplus.data

import org.json.JSONArray
import org.json.JSONObject

/** Turns health_content.json into plain maps and lists for [com.health.lifeplus.domain.HealthContent]. */
object HealthContentJson {
    fun parse(text: String): Map<String, Any?> = toMap(JSONObject(text))

    private fun toMap(obj: JSONObject): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        obj.keys().forEach { key -> out[key] = convert(obj.opt(key)) }
        return out
    }

    private fun toList(arr: JSONArray): List<Any?> = List(arr.length()) { convert(arr.opt(it)) }

    private fun convert(value: Any?): Any? = when (value) {
        is JSONObject -> toMap(value)
        is JSONArray -> toList(value)
        JSONObject.NULL -> null
        else -> value
    }
}
