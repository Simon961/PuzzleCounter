package com.example.puzzlecounter.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URI

/**
 * The app and the detection model are under the AGPL-3.0, which wants the source code to be available to whoever gets
 * the app: the Info screen names the license of the app and links to its repository.
 */
class SourceCodeLinkTest {

    private val infoScreen = File("src/main/java/com/example/puzzlecounter/ui/InfoScreen.kt").readText()
    private val licensesSection = File("src/main/java/com/example/puzzlecounter/ui/LicensesSection.kt").readText()
    private val strings = File("src/main/res/values/strings.xml").readText()

    @Test
    fun theSourceCode_isAnHttpsAddressOnGitHub() {
        val uri = URI(SOURCE_CODE_URL)
        assertEquals("https", uri.scheme)
        assertEquals("github.com", uri.host)
        assertEquals("/Simon961/PuzzleCounter", uri.path)
    }

    @Test
    fun theInfoScreen_showsItWithItsSentence() {
        assertTrue("LinkRow(SOURCE_CODE_URL)" in infoScreen)
        assertTrue("R.string.info_source_text" in infoScreen)
    }

    @Test
    fun theAgplRow_namesTheAppAsWellAsTheModel() {
        assertTrue("R.string.info_license_agpl_subtitle" in licensesSection)
        val subtitle = Regex("""name="info_license_agpl_subtitle"[^>]*>([^<]*)<""").find(strings)!!.groupValues[1]
        assertTrue(subtitle, "Piece Counter" in subtitle && "Ultralytics" in subtitle)
    }
}
