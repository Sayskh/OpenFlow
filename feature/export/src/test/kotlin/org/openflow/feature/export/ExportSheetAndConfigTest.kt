package org.openflow.feature.export

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.openflow.core.designsystem.OpenFlowTheme
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h600dp-mdpi")
class ExportSheetAndConfigTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun exportConfigEstimatesBytesAndEnforcesStorageBuffer() {
        val config = ExportConfig(
            resolution = ExportResolution.P1080,
            fps = ExportFps.FPS_30,
            codec = ExportCodec.H264,
            bitrateMbps = 12
        )
        val estimated = config.estimateBytes(60.0)
        assertEquals(90_000_000L, estimated)
        assertTrue(
            ExportConfig.hasSufficientStorage(
                freeBytes = estimated + ExportConfig.SAFETY_BUFFER_BYTES,
                estimatedBytes = estimated
            )
        )
        assertFalse(
            ExportConfig.hasSufficientStorage(
                freeBytes = estimated + ExportConfig.SAFETY_BUFFER_BYTES - 1L,
                estimatedBytes = estimated
            )
        )
        assertEquals("video/avc", ExportCodec.H264.mimeType)
        assertEquals("video/hevc", ExportCodec.H265.mimeType)
        assertEquals(1280 to 720, ExportResolution.P720.width to ExportResolution.P720.height)
        assertEquals(3840 to 2160, ExportResolution.P4K.width to ExportResolution.P4K.height)
    }

    @Test
    fun exportSheetSwitchesOptionsAndStartsExportWithChosenConfig() {
        var started: ExportConfig? = null
        composeRule.setContent {
            OpenFlowTheme {
                ExportSheet(
                    durationSeconds = 60.0,
                    freeBytes = 2L * 1024 * 1024 * 1024,
                    onStartExport = { started = it },
                    onCancelExport = {}
                )
            }
        }

        composeRule.onNodeWithText("720p").performClick()
        composeRule.onNodeWithText("4K").performClick()
        composeRule.onNodeWithText("60").performClick()
        composeRule.onNodeWithText("H.265").performClick()
        composeRule.onNodeWithTag("export_bitrate_slider").performTouchInput { swipeRight() }
        composeRule.onNodeWithTag("export_start").performClick()
        composeRule.waitForIdle()

        val config = started ?: error("Start export callback was not invoked")
        assertEquals(ExportResolution.P4K, config.resolution)
        assertEquals(ExportFps.FPS_60, config.fps)
        assertEquals(ExportCodec.H265, config.codec)
        assertTrue("Expected slider to raise bitrate above 12, got ${config.bitrateMbps}", config.bitrateMbps > 12)
    }

    @Test
    fun exportSheetBlocksLowStorageWithWarning() {
        composeRule.setContent {
            OpenFlowTheme {
                ExportSheet(
                    durationSeconds = 60.0,
                    freeBytes = 250L * 1024 * 1024,
                    onStartExport = {},
                    onCancelExport = {}
                )
            }
        }

        composeRule.onNodeWithTag("export_storage_warning").assertIsDisplayed()
        composeRule.onNodeWithTag("export_start").assertIsNotEnabled()
    }

    @Test
    fun exportSheetShowsProgressAndCancelsExport() {
        var cancels = 0
        var started = 0
        composeRule.setContent {
            OpenFlowTheme {
                ExportSheet(
                    durationSeconds = 60.0,
                    freeBytes = 2L * 1024 * 1024 * 1024,
                    progress = ExportProgress(isExporting = true, progress = 0.5f),
                    onStartExport = { started++ },
                    onCancelExport = { cancels++ }
                )
            }
        }

        composeRule.onNodeWithTag("export_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("export_cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cancels)
        assertEquals(0, started)
    }
}
