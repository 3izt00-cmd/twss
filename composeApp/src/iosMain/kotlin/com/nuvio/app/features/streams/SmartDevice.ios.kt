package com.nuvio.app.features.streams

import kotlinx.cinterop.ExperimentalForeignApi
import platform.VideoToolbox.VTIsHardwareDecodeSupported

@OptIn(ExperimentalForeignApi::class)
internal actual object SmartDevice {
    /** "hvc1" and "av01", as Apple names them. */
    private const val HEVC = 0x68766331u
    private const val AV1 = 0x61763031u

    actual fun read(): DeviceStrength {
        val playsHevc = VTIsHardwareDecodeSupported(HEVC)
        return DeviceStrength(
            screenHeight = 1080,
            maxHeight = if (playsHevc) 2160 else 1080,
            playsHevc = playsHevc,
            playsAv1 = VTIsHardwareDecodeSupported(AV1),
            showsDolbyVision = playsHevc,
        )
    }
}
