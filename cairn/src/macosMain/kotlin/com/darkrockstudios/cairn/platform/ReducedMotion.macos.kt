package com.darkrockstudios.cairn.platform

import androidx.compose.runtime.Composable
import platform.AppKit.NSWorkspace
import platform.AppKit.accessibilityDisplayShouldReduceMotion

@Composable
internal actual fun isReducedMotionEnabled(): Boolean =
    NSWorkspace.sharedWorkspace.accessibilityDisplayShouldReduceMotion
