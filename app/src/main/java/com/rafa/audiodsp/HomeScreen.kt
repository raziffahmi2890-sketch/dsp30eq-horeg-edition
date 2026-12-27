package com.rafa.audiodsp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

import androidx.compose.ui.platform.LocalContext
import android.widget.Toast

@Composable
fun DspHomeScreen(engine: DspAudioEngine) {
    val context = LocalContext.current
    val repository = remember { PresetRepository(context) }
    var presets by remember { mutableStateOf(EqPresets.builtIn + repository.loadUserPresets()) }
    var selectedPresetId by remember { mutableStateOf(repository.lastSelectedPresetId ?: EqPresets.FLAT_ID) }
    
    val engineState by engine.state.collectAsState()
    var masterOn by rememberSaveable { mutableStateOf(engineState.isEnabled) }
    var selectedTool by rememberSaveable { mutableStateOf(ToolId.EQ_60) }
    var bandCount by rememberSaveable { mutableStateOf(60) }
    var fineTune by rememberSaveable { mutableStateOf(false) }
    var sweep by rememberSaveable { mutableStateOf(false) }
    var linkLR by rememberSaveable { mutableStateOf(true) }
    
    var leftGains by rememberSaveable(stateSaver = GainListSaver) {
        mutableStateOf(initialCurve(EqChannel.LEFT))
    }
    var rightGains by rememberSaveable(stateSaver = GainListSaver) {
        mutableStateOf(initialCurve(EqChannel.RIGHT))
    }
    var leftVolume by rememberSaveable { mutableStateOf(-9f) }
    var rightVolume by rememberSaveable { mutableStateOf(-9f) }
    var presetName by remember { mutableStateOf("") }

    LaunchedEffect(masterOn) {
        engine.setEnabled(masterOn)
    }
    LaunchedEffect(leftGains, rightGains, leftVolume, rightVolume) {
        engine.applyStereoPreset(
            leftGains.toEngineBands(),
            rightGains.toEngineBands(),
            leftVolume,
            rightVolume
        )
    }

    val onGainRangeChange: (EqChannel, Int, Int, Float) -> Unit = { channel, start, end, gain ->
        if (channel == EqChannel.LEFT || linkLR) {
            leftGains = leftGains.withRange(start, end, gain)
        }
        if (channel == EqChannel.RIGHT || linkLR) {
            rightGains = rightGains.withRange(start, end, gain)
        }
    }

    Scaffold(containerColor = ConsolePalette.Background) { insets ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .background(ConsolePalette.Background)
        ) {
            val compact = maxWidth < 600.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ConsoleHeader(
                    masterOn = masterOn,
                    onMasterToggle = { masterOn = !masterOn },
                    compact = compact
                )
                ToolTabBar(
                    selected = selectedTool,
                    onSelect = { selectedTool = it }
                )
                FilterTabBar(
                    bandCount = bandCount,
                    fineTune = fineTune,
                    sweep = sweep,
                    linkLR = linkLR,
                    onBandCountChange = { bandCount = it },
                    onFineTuneToggle = { fineTune = !fineTune },
                    onSweepToggle = { sweep = !sweep },
                    onLinkToggle = { linkLR = !linkLR }
                )
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MasterVolumeStrip(
                        channel = EqChannel.LEFT,
                        volumeDb = leftVolume,
                        onVolumeChange = { value ->
                            leftVolume = value
                            if (linkLR) rightVolume = value
                        },
                        modifier = Modifier.width(if (compact) 50.dp else 58.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EqChannelPanel(
                            channel = EqChannel.LEFT,
                            gains = leftGains,
                            bandCount = bandCount,
                            fineTune = fineTune,
                            sweep = sweep,
                            onGainRangeChange = onGainRangeChange,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                        EqChannelPanel(
                            channel = EqChannel.RIGHT,
                            gains = rightGains,
                            bandCount = bandCount,
                            fineTune = fineTune,
                            sweep = sweep,
                            onGainRangeChange = onGainRangeChange,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                    MasterVolumeStrip(
                        channel = EqChannel.RIGHT,
                        volumeDb = rightVolume,
                        onVolumeChange = { value ->
                            rightVolume = value
                            if (linkLR) leftVolume = value
                        },
                        modifier = Modifier.width(if (compact) 50.dp else 58.dp)
                    )
                }
            }
        }
    }
}

private val GainListSaver = listSaver<List<Float>, Float>(
    save = { it },
    restore = { it }
)

private fun List<Float>.withRange(start: Int, end: Int, value: Float): List<Float> {
    val from = start.coerceIn(0, size)
    val to = end.coerceIn(from, size)
    if (from == to) return this
    return toMutableList().also { list ->
        for (index in from until to) list[index] = value
    }
}

private fun List<Float>.toEngineBands(engineBands: Int = 10): List<Float> {
    if (isEmpty()) return List(engineBands) { 0f }
    return List(engineBands) { band ->
        val start = band * size / engineBands
        val end = (((band + 1) * size) / engineBands)
            .coerceAtLeast(start + 1)
            .coerceAtMost(size)
        val slice = subList(start, end)
        if (slice.isEmpty()) 0f else slice.average().toFloat()
    }
}

private fun initialCurve(channel: EqChannel): List<Float> {
    val leftAnchors = listOf(
        0f to 1.0f, 0.06f to 4.2f, 0.14f to 5.4f, 0.22f to 3.8f, 0.32f to 1.2f,
        0.42f to 0.4f, 0.52f to 1.8f, 0.64f to 3.8f, 0.76f to 4.8f, 0.88f to 4.4f,
        1f to 2.8f
    )
    val rightAnchors = listOf(
        0f to 0.8f, 0.06f to 3.6f, 0.14f to 4.8f, 0.22f to 3.2f, 0.32f to 0.6f,
        0.42f to -0.2f, 0.52f to 1.2f, 0.64f to 3.2f, 0.76f to 4.2f, 0.88f to 3.8f,
        1f to 2.4f
    )
    val anchors = if (channel == EqChannel.LEFT) leftAnchors else rightAnchors
    return List(60) { index ->
        val x = index / 59f
        var from = anchors.first()
        var to = anchors.last()
        for (i in 0 until anchors.size - 1) {
            if (x >= anchors[i].first && x <= anchors[i + 1].first) {
                from = anchors[i]
                to = anchors[i + 1]
                break
            }
        }
        val span = (to.first - from.first).takeIf { it > 0f } ?: 1f
        val t = ((x - from.first) / span).coerceIn(0f, 1f)
        val value = from.second + (to.second - from.second) * t
        (value * 10f).roundToInt() / 10f
    }
}
