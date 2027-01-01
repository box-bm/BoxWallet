package com.boxdev.boxwallet.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The rules in `DESIGN.md`'s Review Checklist that the source itself can prove. */
class DesignRulesTest {

    private val sources = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList()

    private fun offenders(pattern: Regex, except: Set<String> = emptySet()): List<String> =
        sources.filter { it.name !in except }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line ->
                if (pattern.containsMatchIn(line)) "${file.name}:${i + 1} ${line.trim()}" else null
            }
        }

    @Test
    fun `the sources are found`() = assertTrue(sources.size > 50)

    @Test
    fun `screens take their dates from DateFormats`() {
        val pattern = Regex("""ofPattern\(|ofLocalizedDate|ofLocalizedTime|SimpleDateFormat\(|DateUtils\.format""")
        // The report's cells and the time stamps in file names aren't on a screen.
        val found = offenders(pattern, except = setOf("DateFormats.kt", "ExcelReportGenerator.kt")).filter { "yyyyMMdd_HHmmss" !in it }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun `pages take their large title bar from PageTopBar`() {
        assertEquals(emptyList<String>(), offenders(Regex("""LargeFlexibleTopAppBar\("""), except = setOf("PageTopBar.kt")))
    }

    @Test
    fun `extended floating buttons have one size and a name for screen readers`() {
        assertEquals(emptyList<String>(), offenders(Regex("""ExtendedFloatingActionButton\("""), except = setOf("LabelledFab.kt")))
    }

    @Test
    fun `no action hides behind an overflow menu`() {
        assertEquals(emptyList<String>(), offenders(Regex("""\bMoreVert\b""")))
    }

    @Test
    fun `floating menus share their names, icons and order`() {
        val pattern = Regex("""\b(FloatingActionButtonMenu|FloatingActionButtonMenuItem|FabAction)\(""")
        assertEquals(emptyList<String>(), offenders(pattern, except = setOf("ActionFabMenu.kt")))
    }

    @Test
    fun `deleting has one name in Spanish`() {
        assertEquals(emptyList<String>(), strings("values-es").filter { (_, text) -> Regex("(?i)\\belimin").containsMatchIn(text) }.map { it.second })
    }

    @Test
    fun `text is in sentence case`() {
        val wrong = listOf("values", "values-es").flatMap { folder ->
            strings(folder).filter { (name, text) -> name !in NAMES_A_PLACE && titleCased(text) }.map { (name, text) -> "$folder/$name: $text" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `the sentence case check knows a title from a sentence`() {
        assertTrue(titleCased("Editar Préstamo"))
        assertTrue(titleCased("Seleccionar Año"))
        assertTrue(titleCased("Descripción (Opcional)"))
        assertEquals(false, titleCased("Respaldar en Google Drive"))
        assertEquals(false, titleCased("Listo. Ya puedes seguir"))
    }

    /** A capital that starts neither the text nor a sentence, outside a proper name. */
    private fun titleCased(text: String): Boolean =
        Regex("""(?<![.!?:¡¿…·"“\n]) [¿¡(]?(\p{Lu}\p{Ll}+)""").findAll(text.replace("\\n", "\n")).any { it.groupValues[1] !in PROPER_NAMES }

    private fun strings(folder: String): List<Pair<String, String>> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/strings.xml")).documentElement.childNodes
        fun elements(list: org.w3c.dom.NodeList) = (0 until list.length).map(list::item).filterIsInstance<org.w3c.dom.Element>()
        return elements(nodes).filter { it.getAttribute("translatable") != "false" }
            // Each form of a plural is its own text.
            .flatMap { entry -> elements(entry.childNodes).filter { it.tagName == "item" }.ifEmpty { listOf(entry) }.map { entry.getAttribute("name") to it.textContent } }
            .map { (name, text) -> name to text.trim().replace(Regex("""\\u([0-9a-fA-F]{4})""")) { m -> m.groupValues[1].toInt(16).toChar().toString() } }
    }

    private companion object {
        val PROPER_NAMES = setOf("BoxWallet", "Box", "Google", "Drive", "Git", "GitHub", "Excel", "Android")

        /** Texts that name another screen or list example names. */
        val NAMES_A_PLACE = setOf(
            "loan_name_placeholder", "account_name_placeholder", "account_include_in_total_help",
            "account_see_in_movements", "budget_no_categories",
        )
    }
}
