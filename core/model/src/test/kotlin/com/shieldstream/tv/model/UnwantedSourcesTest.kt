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
            "Pelicula (2025) [HDCAMRip][Castellano]",
            "Pelicula.2025.HD-CAM-Rip.x264",
            "Pelicula.2025.HQCAM.1080p",
            "Pelicula.2025.HDTSRip",
            "Pelicula.2025.TCRip",
        ).forEach { assertTrue(it, UnwantedSources.isCinemaRip(source(it))) }
    }

    @Test
    fun `home release origin is recognised`() {
        listOf("Peli.2026.1080p.WEB.H264", "Peli 2026 WEB-DL 1080p", "Peli.2026.BluRay.x265", "Peli.2026.AMZN.WEBRip")
            .forEach { assertTrue(it, UnwantedSources.saysHomeRelease(source(it))) }
        listOf("Peli 2026 1080p x264", "Mad.Max.2026.1080p", "Peli (2026) [4K]")
            .forEach { assertFalse(it, UnwantedSources.saysHomeRelease(source(it))) }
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

    @Test
    fun `only spanish or english sources stay`() {
        assertTrue(UnwantedSources.isOtherLanguage(source("Film 2025 1080p", languages = listOf("FR"))))
        assertTrue(UnwantedSources.isOtherLanguage(source("Film 2025 1080p", languages = listOf("IT", "DE"))))
        assertTrue(UnwantedSources.isOtherLanguage(source("Film.2025.1080p.TRUEFRENCH.WEB")))
        assertFalse(UnwantedSources.isOtherLanguage(source("Film.2025.1080p.iTA.WEB"))) // «iTA» no es código en mayúsculas
        assertTrue(UnwantedSources.isOtherLanguage(source("Film.2025.1080p.ITA.WEB")))
        assertTrue(UnwantedSources.isOtherLanguage(source("Film.2025.1080p.Dublado")))
        assertFalse(UnwantedSources.isOtherLanguage(source("Film 2025 1080p", languages = listOf("FR", "EN"))))
        assertFalse(UnwantedSources.isOtherLanguage(source("Film 2025 1080p", languages = listOf("ES"))))
        assertFalse(UnwantedSources.isOtherLanguage(source("Film.2025.1080p.WEB-DL")))
        assertFalse(UnwantedSources.isOtherLanguage(source("Film.2025.1080p.ITA.ENG.WEB")))
        assertFalse(UnwantedSources.isOtherLanguage(source("Film.2025.1080p.FRENCH.Castellano")))
    }

    @Test
    fun `a movie from another year is another movie`() {
        fun other(name: String, year: Int, title: String, file: String? = null) =
            UnwantedSources.isOtherYear(source(name).copy(fileName = file), year, listOf(title))
        val sunrise = "Los juegos del hambre: Amanecer en la cosecha"
        assertTrue(other("Hunger Games Mockingjay Part 2 (2015) VF2-ENG AC3 BluRay 1080p x264.GHT.mkv", 2026, sunrise))
        assertTrue(other("The Hunger Games Collection", 2026, sunrise, file = "Hunger.Games.Mockingjay.2015.mkv"))
        assertTrue(other("Hunger Games 2012-2026", 2026, sunrise, file = "Mockingjay (2015).mkv"))
        assertFalse(other("Hunger Games 2012-2026", 2026, sunrise))
        assertFalse(other("The Hunger Games Sunrise on the Reaping 2026 1080p 10bit WEBRip", 2026, sunrise))
        assertFalse(other("The.Hunger.Games.Sunrise.on.the.Reaping.1080p.WEB", 2026, sunrise))
        // Estreno entre dos años, y números que son parte del título o de la resolución.
        assertFalse(other("Film.2025.1080p.WEB", 2026, "Film"))
        assertFalse(other("Blade.Runner.2049.1080p.BluRay", 2017, "Blade Runner 2049"))
        assertFalse(other("Blade.Runner.2049.2017.1080p.BluRay", 2017, "Blade Runner 2049"))
        assertFalse(other("1917.1080p.BluRay", 2019, "1917"))
        assertFalse(other("Film 1920x1080 WEB", 2026, "Film"))
    }

    @Test
    fun `zero seeds go away unless the debrid already has it`() {
        val base = source("Film.2025.1080p.WEB")
        assertTrue(UnwantedSources.isDead(base.copy(seeders = 0, isCached = false)))
        assertFalse(UnwantedSources.isDead(base.copy(seeders = 0, isCached = true)))
        assertFalse(UnwantedSources.isDead(base.copy(seeders = 3, isCached = false)))
        assertFalse(UnwantedSources.isDead(base.copy(seeders = null, isCached = false)))
    }
}
