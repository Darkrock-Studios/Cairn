package com.darkrockstudios.cairn.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.darkrockstudios.cairn.catalog.InstallSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.AppKit.NSWorkspace
import platform.Foundation.NSLocale
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSURL
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier

@Composable
internal actual fun rememberUrlOpener(): UrlOpener = remember {
    UrlOpener { url ->
        NSURL.URLWithString(url)?.let { NSWorkspace.sharedWorkspace.openURL(it) }
    }
}

@Composable
internal actual fun rememberAppAvailability(): AppAvailability = NoAppAvailability

@Composable
internal actual fun rememberInstallSource(): InstallSource = InstallSource.None

@Composable
internal actual fun rememberSharePresenter(): SharePresenter? = null

@OptIn(ExperimentalForeignApi::class)
internal actual fun platformDebugString(): String {
    val version = NSProcessInfo.processInfo.operatingSystemVersion.useContents {
        "$majorVersion.$minorVersion.$patchVersion"
    }
    return "macOS $version · Kotlin/Native · ${NSLocale.currentLocale.localeIdentifier}"
}
