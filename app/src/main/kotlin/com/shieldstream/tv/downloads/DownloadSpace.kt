package com.shieldstream.tv.downloads

/** Espacio que se deja siempre libre: con el disco lleno del todo la tele entera va mal. */
internal const val WORKER_SPACE_MARGIN = 200L * 1024 * 1024

/** Si cabe lo que falta por bajar. Con el tamaño desconocido ([totalBytes] 0) no se puede saber: se intenta. */
internal fun fitsOnDisk(totalBytes: Long, haveBytes: Long, freeBytes: Long): Boolean =
    totalBytes <= 0 || totalBytes - haveBytes + WORKER_SPACE_MARGIN <= freeBytes

/** Android avisa del disco lleno con un error de escritura normal que lleva «ENOSPC» en el texto. */
internal fun isDiskFull(error: Throwable): Boolean =
    generateSequence(error) { it.cause }.take(8).any { it.message?.contains("ENOSPC") == true }
