package com.nuvio.app.features.streams

import java.awt.GraphicsEnvironment

internal actual object SmartDevice {
    actual fun read(): DeviceStrength {
        val cores = Runtime.getRuntime().availableProcessors()
        val screen = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.maxOf { minOf(it.displayMode.width, it.displayMode.height) }
        }.getOrDefault(1080)
        return DeviceStrength(
            screenHeight = screen,
            // Without the chip's help, two cores cannot keep up with 4K.
            maxHeight = if (cores >= 4) 2160 else 1080,
            playsHevc = true,
            playsAv1 = cores >= 4,
            showsDolbyVision = true,
        )
    }
}
