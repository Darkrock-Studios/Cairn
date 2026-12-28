package com.darkrockstudios.cairn.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.setActive

/**
 * Session category Ambient: respects the silent switch and mixes with other
 * audio instead of interrupting it.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun createPcmPlayer(): PcmPlayer = remember {
    ApplePcmPlayer(
        prepareSession = {
            AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, error = null)
            AVAudioSession.sharedInstance().setActive(true, error = null)
        },
    )
}
