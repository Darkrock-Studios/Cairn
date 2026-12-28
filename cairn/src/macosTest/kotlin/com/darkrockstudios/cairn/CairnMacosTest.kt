package com.darkrockstudios.cairn

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.darkrockstudios.cairn.platform.platformDebugString
import com.darkrockstudios.cairn.sound.ApplePcmPlayer
import com.darkrockstudios.cairn.sound.CairnSynth
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import platform.posix.usleep
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class CairnMacosTest {

    /** Composes every macOS actual and loads the bundled fonts and strings. */
    @Test
    fun overlayDraws() {
        ImageComposeScene(width = 420, height = 860, density = Density(1f)) {
            CairnAboutOverlay(
                visible = true,
                config = CairnConfig(
                    currentAppId = CairnAppId.Hammer,
                    versionName = "1.0.0",
                    entrance = CairnEntrance.None,
                ),
                onDismissed = {},
            )
        }.use { scene ->
            var timeNanos = 0L
            repeat(60) {
                scene.render(timeNanos).close()
                timeNanos += 16_000_000L
                usleep(16_000u)
            }
            val colors = distinctColors(scene.render(timeNanos))
            assertTrue(colors > 50, "only $colors colors drawn")
        }
    }

    /** Passes with or without an output device: a CI Mac may have none. */
    @Test
    fun playerSurvivesItsLifecycle() {
        val player = ApplePcmPlayer()
        player.playOneShot(CairnSynth.tap, CairnSynth.SAMPLE_RATE)
        player.startLoop(CairnSynth.humLoop, CairnSynth.SAMPLE_RATE)
        player.setLoopGain(0.1f)
        usleep(100_000u)
        player.stopLoop()
        player.dispose()
        player.playOneShot(CairnSynth.tap, CairnSynth.SAMPLE_RATE)
        player.dispose()
    }

    @Test
    fun debugStringNamesTheSystem() {
        assertTrue(Regex("""macOS \d+\.\d+\.\d+ · .+""").matches(platformDebugString()))
    }

    private fun distinctColors(image: Image): Int {
        val bitmap = Bitmap.makeFromImage(image)
        return buildSet {
            for (y in 0 until bitmap.height step 4) {
                for (x in 0 until bitmap.width step 4) add(bitmap.getColor(x, y))
            }
        }.size
    }
}
