package com.example.puzzlecounter

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppConfigTest {

    /** Android's backup is on, so that the history and the settings move to a new phone (what it keeps: res/xml). */
    @Test
    fun backupIsOn_forTheHistoryAndTheSettings() {
        val flags = InstrumentationRegistry.getInstrumentation().targetContext.applicationInfo.flags
        assertTrue("allowBackup muss an sein: Verlauf und Einstellungen sollen auf ein neues Handy mitkommen", flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }

    /**
     * The TensorFlow Lite GPU library makes the manifest merger add READ_PHONE_STATE and the storage permissions (see
     * the manifest of the app): the installed app must ask for the camera and for none of them.
     */
    @Test
    fun theAppAsksForTheCamera_butForNoPhoneOrStoragePermission() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val requested = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toSet()
        assertTrue("CAMERA", "android.permission.CAMERA" in requested)
        for (legacy in listOf("READ_PHONE_STATE", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE")) {
            assertFalse("$legacy darf nicht angefragt werden: $requested", "android.permission.$legacy" in requested)
        }
    }
}
