package com.shieldstream.tv.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnwantedSourcesTest {
    private fun source(title: String, fileName: String? = null, languages: List<String> = emptyList()) = StreamSource(
        id = title, title = title, infoHash = title, fileIdx = null, magnet = "", quality = Quality.FHD_1080,
        hdrType = HdrType.SDR, sizeBytes = 0, seeders = null, isCached = true, fileName = fileName, languages = languages,
    )

    @Test
    fun `cinema recordings are left out`() {
        listOf(
            "Pelicula.2025.1080p.CAM.x264",
            "Pelicula 2025 HDCAM Castellano",
            "Pelicula.2025.CAMRip",
            "Pelicula.2025.1080p.TS.AAC",
            "Pelicula 2025 HD-TS",
            "Pelicula.2025.TeleSync.720p",
            "Pelicula.2025.HDTC",
        ).forEach { assertTrue(it, UnwantedSources.isCinemaRip(source(it))) }
    }

    @Test
    fun `normal releases and video files are kept`() {
        listOf(
            source("Pelicula.2025.1080p.WEB-DL.DTS-HD.MA"),
            source("Pelicula 2025 1080p", fileName = "pelicula.2025.ts"),
            source("Cam.2018.1080p.NF.WEB-DL"),
            source("Pelicula.2025.2160p.BluRay.REMUX.TrueHD"),
        ).forEach { assertFalse(it.title, UnwantedSources.isCinemaRip(it)) }
    }

    @Test
    fun `latino only is left out but castellano with latino stays`() {
        assertTrue(UnwantedSources.isLatinoOnly(source("Pelicula.2025.1080p.Latino")))
        assertTrue(UnwantedSources.isLatinoOnly(source("Pelicula 2025 1080p Dual LAT-ENG")))
        assertTrue(UnwantedSources.isLatinoOnly(source("Pelicula 2025 1080p", languages = listOf("LAT", "EN"))))
        assertFalse(UnwantedSources.isLatinoOnly(source("Pelicula 2025 1080p Castellano Latino")))
        assertFalse(UnwantedSources.isLatinoOnly(source("Pelicula 2025 1080p CAST-LAT-ENG")))
        assertFalse(UnwantedSources.isLatinoOnly(source("Pelicula 2025 1080p", languages = listOf("ES", "LAT"))))
        assertFalse(UnwantedSources.isLatinoOnly(source("Pelicula.2025.1080p.Castellano")))
    }
}
