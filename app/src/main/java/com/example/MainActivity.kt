package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.DubbingRecord
import com.example.ui.DubbingViewModel
import com.example.ui.ExportAudioBottomSheet
import com.example.ui.LibraryAndFontsScreen
import com.example.ui.StudioScreen
import com.example.ui.VoiceLibraryScreen
import com.example.ui.theme.SadaStudioTheme

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    STUDIO("studio", "配音台", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    VOICES("voices", "开源音色", Icons.Filled.RecordVoiceOver, Icons.Outlined.RecordVoiceOver),
    LIBRARY("library", "作品与字库", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            SadaStudioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SadaDubbingApp()
                }
            }
        }
    }
}

@Composable
fun SadaDubbingApp(
    viewModel: DubbingViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.STUDIO) }
    var pendingExportRecord by remember { mutableStateOf<DubbingRecord?>(null) }
    var exportSheetRecord by remember { mutableStateOf<DubbingRecord?>(null) }

    // Zero-permission SAF document picker for .txt / .srt / .vtt / .ass files
    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFileFromUri(uri)
        }
    }

    // Zero-permission SAF WAV export picker
    val exportWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { destUri ->
        val record = pendingExportRecord
        pendingExportRecord = null
        if (destUri != null && record != null) {
            viewModel.exportWavToUri(record.filePath, destUri)
        }
    }

    // Zero-permission SAF SRT subtitle export picker
    val exportSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { destUri ->
        if (destUri != null) {
            viewModel.exportSrtToUri(destUri)
        }
    }

    val openExportSheet: (DubbingRecord) -> Unit = { record ->
        exportSheetRecord = record
    }

    val startSafWavExport: (DubbingRecord) -> Unit = { record ->
        pendingExportRecord = record
        val safeTitle = record.title
            .replace(Regex("""[^\w\u4e00-\u9fa5\u0600-\u06FF_-]"""), "_")
            .ifBlank { "sada_dub" }
        exportWavLauncher.launch("$safeTitle.wav")
    }

    val shareRecord: (DubbingRecord) -> Unit = { record ->
        viewModel.createShareIntent(context, record)?.let { shareIntent ->
            context.startActivity(Intent.createChooser(shareIntent, "分享配音 WAV 音频"))
        }
    }

    BackHandler(enabled = exportSheetRecord != null || currentTab != AppTab.STUDIO) {
        if (exportSheetRecord != null) {
            exportSheetRecord = null
        } else {
            currentTab = AppTab.STUDIO
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                when (currentTab) {
                    AppTab.STUDIO -> StudioScreen(
                        uiState = uiState,
                        playbackState = playbackState,
                        onScriptChange = viewModel::updateScriptText,
                        onImportFileClick = {
                            importFileLauncher.launch(
                                arrayOf(
                                    "text/plain",
                                    "application/x-subrip",
                                    "text/vtt",
                                    "text/*",
                                    "application/octet-stream",
                                )
                            )
                        },
                        onClearSubtitles = viewModel::clearImportedSubtitles,
                        onToggleTimestampAlign = viewModel::setAlignToSubtitleTimestamps,
                        onLoadSample = viewModel::loadSampleScript,
                        onSelectLanguage = viewModel::selectLanguage,
                        onTransformScript = viewModel::transformScriptWithAi,
                        onSelectPreset = viewModel::selectPreset,
                        onAuditionPreset = viewModel::auditionStudioPreset,
                        onSelectWeight = viewModel::selectVocalWeight,
                        onSpeedChange = viewModel::updateSpeechSpeed,
                        onPitchChange = viewModel::updatePitchFactor,
                        onSelectEngine = viewModel::selectEngine,
                        onSaveEndpointConfig = viewModel::saveCustomEndpoint,
                        onOpenVoiceLibrary = { currentTab = AppTab.VOICES },
                        onOpenFontSettings = { currentTab = AppTab.LIBRARY },
                        onGenerateDubbing = viewModel::generateDubbingAudio,
                        onTogglePlay = viewModel::togglePlay,
                        onSeekPlayback = viewModel::seekPlayback,
                        onExportWav = openExportSheet,
                        onShareWav = shareRecord,
                        onDismissBanner = viewModel::dismissBanner,
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.VOICES -> VoiceLibraryScreen(
                        selectedFont = uiState.selectedFont,
                        selectedEngine = uiState.selectedEngine,
                        activeOpenSourceModelId = uiState.activeOpenSourceModelId,
                        auditioningKey = uiState.auditioningKey,
                        playbackState = playbackState,
                        statusMessage = uiState.statusMessage,
                        errorMessage = uiState.errorMessage,
                        customEndpointUrl = uiState.customEndpointUrl,
                        customEndpointToken = uiState.customEndpointToken,
                        onAuditionModel = viewModel::auditionOpenSourceModel,
                        onApplyModelToStudio = { model, useEndpoint ->
                            viewModel.applyOpenSourceModel(model, useEndpoint)
                            currentTab = AppTab.STUDIO
                        },
                        onSaveEndpointConfig = viewModel::saveCustomEndpoint,
                        onDismissBanner = viewModel::dismissBanner,
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.LIBRARY -> LibraryAndFontsScreen(
                        selectedFont = uiState.selectedFont,
                        savedRecords = uiState.savedRecords,
                        playbackState = playbackState,
                        onSelectFont = viewModel::selectFont,
                        onTogglePlay = viewModel::togglePlay,
                        onLoadIntoStudio = { record ->
                            viewModel.loadRecordIntoStudio(record)
                            currentTab = AppTab.STUDIO
                        },
                        onExportWav = openExportSheet,
                        onShareWav = shareRecord,
                        onDeleteRecord = viewModel::deleteRecord,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        exportSheetRecord?.let { record ->
            ExportAudioBottomSheet(
                record = record,
                onDismiss = { exportSheetRecord = null },
                onExportToPhoneMusic = { viewModel.exportWavToDeviceMusic(record) },
                onExportSaveAsSaf = { startSafWavExport(record) },
                onExportSrt = {
                    val safeTitle = record.title
                        .replace(Regex("""[^\w\u4e00-\u9fa5\u0600-\u06FF_-]"""), "_")
                        .ifBlank { "sada_subtitles" }
                    exportSrtLauncher.launch("$safeTitle.srt")
                },
                onShareAudio = { shareRecord(record) },
            )
        }
    }
}
