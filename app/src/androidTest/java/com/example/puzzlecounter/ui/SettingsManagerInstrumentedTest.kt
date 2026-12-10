package com.example.puzzlecounter.ui

import android.annotation.SuppressLint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.puzzlecounter.analyzer.CountingParameters
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The background setting must survive an app update. Resource numbers (`R.drawable.x`) change whenever the app or one
 * of its libraries gains or loses a resource, so a saved number may name another resource or none after an update -
 * which crashed the first screen. The setting is saved under the name of the background instead.
 *
 * Works on a settings file of its own, so the settings of the person using the phone are not touched.
 */
@RunWith(AndroidJUnit4::class)
class SettingsManagerInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefsName = "settings_manager_test"
    private fun manager() = SettingsManager(context, prefsName)
    private val default = availableBackgrounds.first().drawableRes

    // commit(): the file is empty before the first test starts, no earlier write may still be on its way
    @SuppressLint("ApplySharedPref")
    @Before
    fun clean() {
        context.getSharedPreferences(prefsName, 0).edit().clear().commit()
    }

    /**
     * Nothing of the test stays on the phone, not even an empty file. The settings are written in the background
     * (apply): commit() waits until every write of the test is done, which would otherwise recreate the deleted file.
     */
    @SuppressLint("ApplySharedPref")
    @After
    fun removeTheFile() {
        context.getSharedPreferences(prefsName, 0).edit().commit()
        context.deleteSharedPreferences(prefsName)
    }

    @Test
    fun withoutASavedChoice_theDefaultBackgroundIsUsed() {
        assertEquals(default, manager().getBackgroundId())
    }

    @Test
    fun everyBackground_isRememberedByItsName() {
        for (item in availableBackgrounds) {
            manager().setBackgroundId(item.drawableRes)
            assertEquals(item.drawableRes, manager().getBackgroundId())
            assertEquals(item.id, context.getSharedPreferences(prefsName, 0).getString("bg_name", null))
        }
    }

    @Test
    fun anUnknownDrawable_isNotSaved() {
        manager().setBackgroundId(availableBackgrounds[1].drawableRes)
        manager().setBackgroundId(-1)
        assertEquals(availableBackgrounds[1].drawableRes, manager().getBackgroundId())
    }

    // commit(): the name is in the file when the manager reads it in the next line
    @SuppressLint("ApplySharedPref")
    @Test
    fun aSavedNameThatNoBackgroundHasAnyMore_fallsBackToTheDefault() {
        context.getSharedPreferences(prefsName, 0).edit().putString("bg_name", "bg_removed_in_a_later_version").commit()
        assertEquals(default, manager().getBackgroundId())
    }

    @Test
    fun brightness_isRemembered() {
        assertEquals(0.65f, manager().getBackgroundBrightness(), 0f)
        manager().setBackgroundBrightness(0.3f)
        assertEquals(0.3f, manager().getBackgroundBrightness(), 0f)
    }

    /** The thresholds of the counting screen: the recommended ones at first, kept when set, back to them on reset. */
    @Test
    fun countingParameters_areRemembered_limited_andReset() {
        assertEquals(CountingParameters.DEFAULT, manager().getCountingParameters())

        val set = CountingParameters(confidenceThreshold = 0.55f, nmsIouThreshold = 0.6f, duplicateShare = 0.7f, oversizedRatio = 2.0f)
        manager().setCountingParameters(set)
        assertEquals(set, manager().getCountingParameters())

        // a stored value outside the range of its slider is read back at the end of the range
        manager().setCountingParameters(CountingParameters(confidenceThreshold = 5f, nmsIouThreshold = 0f, duplicateShare = 1f, oversizedRatio = 0f))
        assertEquals(
            CountingParameters(
                confidenceThreshold = CountingParameters.CONFIDENCE_RANGE.endInclusive,
                nmsIouThreshold = CountingParameters.NMS_IOU_RANGE.start,
                duplicateShare = CountingParameters.DUPLICATE_SHARE_RANGE.endInclusive,
                oversizedRatio = CountingParameters.OVERSIZED_RATIO_RANGE.start,
            ),
            manager().getCountingParameters(),
        )

        manager().resetCountingParameters()
        assertEquals(CountingParameters.DEFAULT, manager().getCountingParameters())
    }
}
