package com.example.puzzlecounter.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The app needs the camera and nothing else. The TensorFlow Lite GPU library has no `<uses-sdk>` in its manifest, which
 * makes the manifest merger add `READ_PHONE_STATE` and the two storage permissions (as for an app from before Android
 * 1.6); the manifest of the app takes them out again. The merged manifest itself is checked on the device
 * (`AppConfigTest`), this guards the lines that do it.
 */
class ManifestPermissionsTest {

    private val manifest = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        .newDocumentBuilder().parse(File("src/main/AndroidManifest.xml")).documentElement

    private val android = "http://schemas.android.com/apk/res/android"
    private val tools = "http://schemas.android.com/tools"

    private val permissions = manifest.getElementsByTagName("uses-permission").let { nodes ->
        (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun Element.permission() = getAttributeNS(android, "name")

    @Test
    fun theAppRequestsTheCamera_andNothingElse() {
        val requested = permissions.filter { it.getAttributeNS(tools, "node") != "remove" }.map { it.permission() }
        assertEquals(listOf("android.permission.CAMERA"), requested)
    }

    @Test
    fun thePermissionsOfTheOldLibrary_areRemoved() {
        val removed = permissions.filter { it.getAttributeNS(tools, "node") == "remove" }.map { it.permission() }.toSet()
        assertEquals(
            setOf(
                "android.permission.READ_PHONE_STATE",
                "android.permission.READ_EXTERNAL_STORAGE",
                "android.permission.WRITE_EXTERNAL_STORAGE",
            ),
            removed,
        )
        assertTrue("xmlns:tools" in File("src/main/AndroidManifest.xml").readText())
    }
}
