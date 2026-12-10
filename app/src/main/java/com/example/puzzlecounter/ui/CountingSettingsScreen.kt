package com.example.puzzlecounter.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.puzzlecounter.R
import com.example.puzzlecounter.analyzer.CountingParameters
import kotlin.math.roundToInt

/**
 * Settings for testing: the four thresholds that decide most about the count, each with a slider and a sentence that
 * says what it changes, and a button back to the recommended values. A change is kept at once and used from the next
 * photo on (see [CountingParameters]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountingSettingsScreen(
    uiState: PuzzleUiState,
    onChange: (CountingParameters) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val parameters = uiState.countingParameters
    AppBackground(uiState = uiState) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.counting_title), fontWeight = FontWeight.Bold) },
                    navigationIcon = { BackIcon(onBack) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = Color.Transparent
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.counting_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(16.dp))

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        ParameterSlider(
                            title = R.string.counting_confidence_title,
                            explanation = R.string.counting_confidence_text,
                            value = parameters.confidenceThreshold,
                            range = CountingParameters.CONFIDENCE_RANGE,
                            step = 0.05f,
                            shownAs = R.string.counting_value_plain,
                            onChange = { onChange(parameters.copy(confidenceThreshold = it)) }
                        )
                        ParameterDivider()
                        ParameterSlider(
                            title = R.string.counting_nms_title,
                            explanation = R.string.counting_nms_text,
                            value = parameters.nmsIouThreshold,
                            range = CountingParameters.NMS_IOU_RANGE,
                            step = 0.05f,
                            shownAs = R.string.counting_value_plain,
                            onChange = { onChange(parameters.copy(nmsIouThreshold = it)) }
                        )
                        ParameterDivider()
                        ParameterSlider(
                            title = R.string.counting_duplicate_title,
                            explanation = R.string.counting_duplicate_text,
                            value = parameters.duplicateShare,
                            range = CountingParameters.DUPLICATE_SHARE_RANGE,
                            step = 0.05f,
                            shownAs = R.string.counting_value_plain,
                            onChange = { onChange(parameters.copy(duplicateShare = it)) }
                        )
                        ParameterDivider()
                        ParameterSlider(
                            title = R.string.counting_oversized_title,
                            explanation = R.string.counting_oversized_text,
                            value = parameters.oversizedRatio,
                            range = CountingParameters.OVERSIZED_RATIO_RANGE,
                            step = 0.1f,
                            shownAs = R.string.counting_value_factor,
                            onChange = { onChange(parameters.copy(oversizedRatio = it)) }
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                OutlinedButton(
                    onClick = onReset,
                    enabled = parameters != CountingParameters.DEFAULT,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.counting_reset))
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun ParameterDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/**
 * One threshold: its name and value, the slider over [range] in steps of [step], and what it changes. [shownAs] is the
 * text the value is shown with (a number or a factor).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParameterSlider(
    @StringRes title: Int,
    @StringRes explanation: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    @StringRes shownAs: Int,
    onChange: (Float) -> Unit,
) {
    val name = stringResource(title)
    val shown = stringResource(shownAs, value)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(shown, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
    // Controlled slider (as the brightness slider): its state follows the value of the app, the drag is passed on.
    val steps = ((range.endInclusive - range.start) / step).roundToInt() - 1
    val sliderState = rememberSliderState(value = value, steps = steps, trackRange = range)
    sliderState.value = value
    Slider(
        state = sliderState,
        // to two decimals, so that a value set by hand equals the recommended one exactly (0.45f, not 0.45000002f)
        onValueChange = { onChange((it * 100).roundToInt() / 100f) },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = name },
        colors = appSliderColors()
    )
    Text(
        text = stringResource(explanation),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
