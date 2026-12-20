package com.health.lifeplus.domain

/**
 * Advice text and health-reference values, built from the `insights_*`, `habit_page_*` and
 * `health_reference_*` strings in strings.xml (see [healthContentStrings], [fromFlat]).
 *
 * Code decides *when* a message applies; the words and numbers all come from here.
 * Paths are dot-separated, e.g. `insights.habits.coffee.overGoal.title`.
 * Placeholders like `{title}` are filled from the vars passed in.
 */
class HealthContent(private val root: Map<String, Any?>) {

    fun node(path: String): Any? {
        var current: Any? = root
        for (part in path.split('.')) {
            current = (current as? Map<*, *>)?.get(part) ?: return null
        }
        return current
    }

    fun has(path: String): Boolean = node(path) != null

    /** Text at [path] with `{name}` placeholders filled; "" when the key is missing. */
    fun text(path: String, vars: Map<String, Any?> = emptyMap()): String =
        fill(node(path) as? String ?: "", vars)

    fun texts(path: String): List<String> =
        (node(path) as? List<*>)?.mapNotNull { it as? String }.orEmpty()

    fun number(path: String, fallback: Double): Double = when (val v = node(path)) {
        is Number -> v.toDouble()
        is String -> v.toDoubleOrNull() ?: fallback
        else -> fallback
    }

    fun int(path: String, fallback: Int): Int = number(path, fallback.toDouble()).toInt()

    @Suppress("UNCHECKED_CAST")
    fun objects(path: String): List<Map<String, Any?>> =
        (node(path) as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    fun rows(path: String): List<List<String>> =
        (node(path) as? List<*>)?.mapNotNull { row -> (row as? List<*>)?.map { it?.toString().orEmpty() } }.orEmpty()

    /**
     * Section for one habit under `habitPage.habits`: its own entry (following `sameAs`),
     * else the generic `_minimum` / `_maximum` entry for its goal type.
     */
    fun habitSection(builtInKey: String?, limitGoal: Boolean): String {
        val base = "habitPage.habits"
        var key = builtInKey
        repeat(3) {
            val alias = key?.let { node("$base.$it.sameAs") as? String } ?: return@repeat
            key = alias
        }
        return if (key != null && has("$base.$key.timing")) "$base.$key" else "$base.${if (limitGoal) "_maximum" else "_minimum"}"
    }

    companion object {
        val Empty = HealthContent(emptyMap())

        private val sections = listOf("insights.", "habitPage.", "healthReference.")

        /**
         * Builds the tree from flat keys: `a.b.c` → nested maps, and numeric
         * segments become list positions (`good.0`, `good.1` → a list).
         */
        fun fromFlat(values: Map<String, String>): HealthContent {
            val root = LinkedHashMap<String, Any?>()
            values.keys.filter { k -> sections.any { k.startsWith(it) } }.sorted().forEach { key ->
                var node: MutableMap<String, Any?> = root
                val parts = key.split('.')
                parts.dropLast(1).forEach { part ->
                    @Suppress("UNCHECKED_CAST")
                    node = node.getOrPut(part) { LinkedHashMap<String, Any?>() } as? MutableMap<String, Any?> ?: return@forEach
                }
                node[parts.last()] = values[key]
            }
            @Suppress("UNCHECKED_CAST")
            return HealthContent(listify(root) as Map<String, Any?>)
        }

        /** Maps whose keys are all 0..n-1 become lists, in index order. */
        private fun listify(node: Any?): Any? {
            if (node !is Map<*, *>) return node
            val converted = node.mapValues { listify(it.value) }
            val indices = converted.keys.map { (it as? String)?.toIntOrNull() }
            return if (converted.isNotEmpty() && indices.all { it != null } && indices.toSet() == (0 until converted.size).toSet()) {
                converted.entries.sortedBy { (it.key as String).toInt() }.map { it.value }
            } else {
                converted
            }
        }

        private val placeholder = Regex("\\{([A-Za-z0-9_]+)\\}")

        fun fill(template: String, vars: Map<String, Any?>): String =
            if (vars.isEmpty()) template else placeholder.replace(template) { m ->
                vars[m.groupValues[1]]?.toString() ?: m.value
            }

        /** Deep merge: values in [override] win; maps merge key by key; lists are replaced. */
        fun merge(base: Map<String, Any?>, override: Map<String, Any?>): Map<String, Any?> {
            val out = LinkedHashMap(base)
            override.forEach { (k, v) ->
                val b = out[k]
                @Suppress("UNCHECKED_CAST")
                out[k] = if (b is Map<*, *> && v is Map<*, *>) {
                    merge(b as Map<String, Any?>, v as Map<String, Any?>)
                } else {
                    v
                }
            }
            return out
        }
    }
}

/** The reference-document section shown on a habit's page (from `healthReference`). */
data class HabitReference(
    val title: String,
    val intro: String,
    val summary: List<String>,
    val tableTitle: String,
    val columns: List<String>,
    val rows: List<List<String>>,
    /** e.g. "Recommended for you: 9 cups", from the user's profile and these values. */
    val recommended: String?,
    val disclaimer: String,
)

fun HealthContent.referenceFor(builtInKey: String?, recommendedTarget: String?): HabitReference? {
    val key = builtInKey ?: return null
    val base = "healthReference.$key"
    if (!has(base)) return null
    return HabitReference(
        title = text("healthReference.title"),
        intro = text("healthReference.intro"),
        summary = texts("$base.summary"),
        tableTitle = text("$base.table.title"),
        columns = texts("$base.table.columns"),
        rows = rows("$base.table.rows"),
        recommended = recommendedTarget?.let { text("healthReference.recommendedLabel", mapOf("target" to it)) },
        disclaimer = text("healthReference.disclaimer"),
    )
}
