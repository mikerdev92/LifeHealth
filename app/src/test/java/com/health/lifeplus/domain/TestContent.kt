package com.health.lifeplus.domain

import com.health.lifeplus.R
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** The real strings.xml files, so tests also prove every key the code uses resolves. */
object TestContent {
    /** The `<string>` and `<plurals>` elements of `res/<folder>/strings.xml`, by name. */
    fun strings(folder: String): Map<String, Element> {
        val path = "src/main/res/$folder/strings.xml"
        val file = listOf(path, "app/$path").map { File(it) }.first { it.exists() }
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        return (0 until root.childNodes.length).map { root.childNodes.item(it) }
            .filterIsInstance<Element>()
            .associateBy { it.getAttribute("name") }
    }

    val resourceNames: Map<Int, String> by lazy {
        R.string::class.java.fields.associate { it.getInt(null) to it.name }
    }

    private val escape = Regex("""\\(.)""")

    /** Content strings (flat keys) written in one language's own file. */
    fun rows(lang: String): Map<String, String> {
        val strings = strings(if (lang == "en") "values" else "values-$lang")
        return healthContentStrings.mapNotNull { (path, id) ->
            strings[resourceNames.getValue(id)]?.let { element ->
                path to escape.replace(element.textContent.removeSurrounding("\"")) { if (it.groupValues[1] == "n") "\n" else it.groupValues[1] }
            }
        }.toMap()
    }

    /** English content (flat keys). */
    val raw: Map<String, String> by lazy { rows("en") }

    /** Chinese laid over English, as Android does. */
    val chinese: Map<String, String> by lazy { raw + rows("zh") }

    val bundled: HealthContent by lazy { HealthContent.fromFlat(raw) }
}
