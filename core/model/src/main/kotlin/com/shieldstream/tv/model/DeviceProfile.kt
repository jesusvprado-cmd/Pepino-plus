package com.shieldstream.tv.model

object DeviceProfile {
    private const val NOKIA_8010 = "Nokia_Streaming_Box_8010"

    fun isLowPowerBox(model: String): Boolean =
        model.replace(' ', '_').equals(NOKIA_8010, ignoreCase = true)

    fun lightweightUiDefault(model: String): Boolean = isLowPowerBox(model)

    fun defaultBufferSeconds(model: String): Int = if (isLowPowerBox(model)) 40 else 80

    fun imageMemoryCacheBytes(model: String): Int =
        (if (isLowPowerBox(model)) 24 else 64) * 1024 * 1024

    /**
     * 150 MB en todos los aparatos (antes 512 fuera del Nokia): en la Mi Box 4 la caché llegó a 585 MB con solo ~950 MB
     * libres en el aparato. Las imágenes que más se usan siguen guardadas; las demás se vuelven a pedir.
     */
    @Suppress("UNUSED_PARAMETER")
    fun imageDiskCacheBytes(model: String): Long = 150L * 1024 * 1024
}
