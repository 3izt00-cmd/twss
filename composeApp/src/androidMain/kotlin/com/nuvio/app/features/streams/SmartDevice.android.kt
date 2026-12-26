package com.nuvio.app.features.streams

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.view.Display

internal actual object SmartDevice {
    private var context: Context? = null

    fun initialize(context: Context) {
        this.context = context.applicationContext
    }

    actual fun read(): DeviceStrength {
        val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder && it.isInTheChip() }
        fun plays(type: String) = decoders.any { info -> info.supportedTypes.any { it.equals(type, ignoreCase = true) } }
        fun playsUhd(type: String) = decoders.any { info ->
            info.supportedTypes.any { it.equals(type, ignoreCase = true) } &&
                runCatching { info.getCapabilitiesForType(type).videoCapabilities?.isSizeSupported(3840, 2160) == true }.getOrDefault(false)
        }
        val isWeak = context?.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
        val screen = context?.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            ?.supportedModes?.maxOfOrNull { minOf(it.physicalWidth, it.physicalHeight) }
        return DeviceStrength(
            screenHeight = screen ?: 1080,
            maxHeight = if (!isWeak && playsUhd("video/hevc")) 2160 else 1440,
            playsHevc = plays("video/hevc"),
            playsAv1 = plays("video/av01"),
            showsDolbyVision = plays("video/dolby-vision"),
        )
    }

    private fun MediaCodecInfo.isInTheChip(): Boolean =
        if (Build.VERSION.SDK_INT >= 29) isHardwareAccelerated
        else !name.startsWith("OMX.google.", ignoreCase = true) && !name.startsWith("c2.android.", ignoreCase = true)
}
