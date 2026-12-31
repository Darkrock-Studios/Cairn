package com.darkrockstudios.cairn.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal actual fun createPcmPlayer(): PcmPlayer = remember { ApplePcmPlayer() }
