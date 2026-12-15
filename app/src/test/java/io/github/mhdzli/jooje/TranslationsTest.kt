package io.github.mhdzli.jooje

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Checks every res/values-xx/strings.xml against the English one. Missing texts are
 * fine (Android shows the English text), but a wrong placeholder would crash the app.
 */
class TranslationsTest {
    private val res = File("src/main/res")

    /** Text name (with the quantity, for plurals) to text. */
    private fun texts(folder: File): Map<String, String> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(folder, "strings.xml")).documentElement
        val result = mutableMapOf<String, String>()
        val children = root.childNodes
        for (i in 0 until children.length) {
            val e = children.item(i) as? Element ?: continue
            val name = e.getAttribute("name")
            if (e.tagName == "plurals") {
                val items = e.getElementsByTagName("item")
                for (j in 0 until items.length) {
                    val item = items.item(j) as Element
                    result["$name/${item.getAttribute("quantity")}"] = item.textContent
                }
            } else {
                result[name] = e.textContent
            }
        }
        return result
    }

    private fun placeholders(text: String) =
        Regex("""%(\d+\$)?[a-zA-Z]""").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun placeholdersMatchEnglish() {
        val english = texts(File(res, "values"))
        val translations = res.listFiles { f -> f.name.startsWith("values-") && File(f, "strings.xml").isFile }!!
        assertTrue("No translations found in ${res.absolutePath}", translations.isNotEmpty())
        for (folder in translations) {
            for ((name, text) in texts(folder)) {
                // Languages may have more plural forms than English; compare those with "other".
                val original = english[name] ?: english[name.substringBefore('/') + "/other"]
                assertTrue("${folder.name}: '$name' does not exist in values/strings.xml", original != null)
                assertEquals("${folder.name}: placeholders of '$name'", placeholders(original!!), placeholders(text))
            }
        }
    }
}
