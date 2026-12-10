package com.example.puzzlecounter.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Android's backup takes the history of the checks and the settings along to a new phone, and nothing else: no photo
 * preview (temporary) and not the GPU state, which belongs to the phone it was found on.
 */
class BackupRulesTest {

    private val res = File("src/main/res/xml")
    private val wanted = setOf("sharedpref:puzzle_history.xml", "sharedpref:puzzle_settings.xml")

    private fun includes(parent: Element) = parent.getElementsByTagName("include").let { nodes ->
        (0 until nodes.length).map { nodes.item(it) as Element }.map { "${it.getAttribute("domain")}:${it.getAttribute("path")}" }.toSet()
    }

    private fun parse(name: String) = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, name)).documentElement

    @Test
    fun android12AndNewer_backUpAndTransferOnlyTheHistoryAndTheSettings() {
        val rules = parse("data_extraction_rules.xml")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val element = rules.getElementsByTagName(section).item(0) as Element
            assertEquals(section, wanted, includes(element))
        }
    }

    @Test
    fun olderAndroidVersions_backUpTheSame() {
        assertEquals(wanted, includes(parse("backup_rules.xml")))
    }

    @Test
    fun theManifest_usesTheRules() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue("android:allowBackup=\"true\"" in manifest)
        assertTrue("android:dataExtractionRules=\"@xml/data_extraction_rules\"" in manifest)
        assertTrue("android:fullBackupContent=\"@xml/backup_rules\"" in manifest)
    }

    @Test
    fun theRules_nameThePreferenceFilesTheAppReallyUses() {
        val code = File("src/main/java/com/example/puzzlecounter/ui").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertTrue("getSharedPreferences(\"puzzle_history\"" in code)
        assertTrue("prefsName: String = \"puzzle_settings\"" in code)
    }
}
