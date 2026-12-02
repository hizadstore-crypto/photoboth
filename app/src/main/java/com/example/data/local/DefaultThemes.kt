package com.example.data.local

import com.example.data.model.AspectRatioPreset
import com.example.data.model.FrameStylePreset
import com.example.data.model.LogoPosition
import com.example.data.model.PhotoFilter

object DefaultThemes {
    fun buildInitialThemes(): List<BoothThemeEntity> = listOf(
        BoothThemeEntity(
            id = "theme_01",
            name = "Galeri Emas Obsidian",
            category = "Pameran",
            stylePreset = FrameStylePreset.CLASSIC_GALLERY.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#12151C",
            accentColorHex = "#F2B84B",
            textColorHex = "#F7F5F0",
            titleText = "PAMERAN FOTOGRAFI SEKOLAH 2026",
            subtitleText = "LENSA KARYA • GALERI UTAMA"
        ),
        BoothThemeEntity(
            id = "theme_02",
            name = "Polaroid Gading Klasik",
            category = "Polaroid",
            stylePreset = FrameStylePreset.POLAROID_SCHOOL.name,
            aspectRatio = AspectRatioPreset.RATIO_4_5.name,
            primaryColorHex = "#FAF7F2",
            accentColorHex = "#C98A2E",
            textColorHex = "#1E222B",
            titleText = "Kenangan Pameran Foto",
            subtitleText = "Klub Fotografi Sekolah • 2026"
        ),
        BoothThemeEntity(
            id = "theme_03",
            name = "Roll Film 35mm Noir",
            category = "Analog",
            stylePreset = FrameStylePreset.FILM_35MM.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#101012",
            accentColorHex = "#E59838",
            textColorHex = "#F4EFE6",
            titleText = "KODAK 400 • PAMERAN SEKOLAH",
            subtitleText = "FRAME 35MM • ARSIP EKSPOSUR",
            defaultFilter = PhotoFilter.WARM.name
        ),
        BoothThemeEntity(
            id = "theme_04",
            name = "Monokrom Kurator",
            category = "Editorial",
            stylePreset = FrameStylePreset.CLASSIC_GALLERY.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#F4F4F0",
            accentColorHex = "#1B1B1E",
            textColorHex = "#161618",
            titleText = "EKSHIBISI MONOKROM",
            subtitleText = "CAHAYA & BAYANGAN • 2026",
            defaultFilter = PhotoFilter.MONOCHROME.name
        ),
        BoothThemeEntity(
            id = "theme_05",
            name = "Sinematik Layar Lebar",
            category = "Sinema",
            stylePreset = FrameStylePreset.CINEMATIC_DARK.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#0B0D12",
            accentColorHex = "#38BDF8",
            textColorHex = "#F1F5F9",
            titleText = "FESTIVAL LENSA & VISUAL",
            subtitleText = "DIRECTOR'S CUT • STUDIO SEKOLAH"
        ),
        BoothThemeEntity(
            id = "theme_06",
            name = "Festival Emas Nusantara",
            category = "Festival",
            stylePreset = FrameStylePreset.GOLDEN_FESTIVAL.name,
            aspectRatio = AspectRatioPreset.RATIO_4_5.name,
            primaryColorHex = "#1F140E",
            accentColorHex = "#F59E0B",
            textColorHex = "#FEF3C7",
            titleText = "GEBYAR SENI & FOTOGRAFI",
            subtitleText = "KARYA GENERASI MUDA • 2026"
        ),
        BoothThemeEntity(
            id = "theme_07",
            name = "Editorial Sampul Majalah",
            category = "Editorial",
            stylePreset = FrameStylePreset.EDITORIAL_MAGAZINE.name,
            aspectRatio = AspectRatioPreset.RATIO_4_5.name,
            primaryColorHex = "#18181B",
            accentColorHex = "#F43F5E",
            textColorHex = "#FFFFFF",
            titleText = "LENSA ISSUE NO. 01",
            subtitleText = "EDISI KHUSUS PAMERAN FOTOGRAFI"
        ),
        BoothThemeEntity(
            id = "theme_08",
            name = "Minimalis Galeri Putih",
            category = "Minimalis",
            stylePreset = FrameStylePreset.MINIMAL_WHITE.name,
            aspectRatio = AspectRatioPreset.RATIO_1_1.name,
            primaryColorHex = "#FFFFFF",
            accentColorHex = "#334155",
            textColorHex = "#0F172A",
            titleText = "GALERI FOTOGRAFI",
            subtitleText = "SEKOLAH MENENGAH • 2026"
        ),
        BoothThemeEntity(
            id = "theme_09",
            name = "Studio Cyan Modern",
            category = "Modern",
            stylePreset = FrameStylePreset.NEON_STUDIO.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#0B1320",
            accentColorHex = "#2DD4BF",
            textColorHex = "#ECFEFF",
            titleText = "FUTURE FRAME EXPO",
            subtitleText = "INOVASI VISUAL & LENSA DIGITAL"
        ),
        BoothThemeEntity(
            id = "theme_10",
            name = "Botanical Sage Hangat",
            category = "Organik",
            stylePreset = FrameStylePreset.CLASSIC_GALLERY.name,
            aspectRatio = AspectRatioPreset.RATIO_4_5.name,
            primaryColorHex = "#18241E",
            accentColorHex = "#86EFAC",
            textColorHex = "#F0FDF4",
            titleText = "ALAM DALAM BINGKAI",
            subtitleText = "PAMERAN FOTOGRAFI LINGKUNGAN",
            defaultFilter = PhotoFilter.WARM.name
        ),
        BoothThemeEntity(
            id = "theme_11",
            name = "Polaroid Pastel Senja",
            category = "Polaroid",
            stylePreset = FrameStylePreset.POLAROID_SCHOOL.name,
            aspectRatio = AspectRatioPreset.RATIO_1_1.name,
            primaryColorHex = "#FFF4EB",
            accentColorHex = "#EA580C",
            textColorHex = "#431407",
            titleText = "Senja di Galeri Sekolah",
            subtitleText = "Momen Terbaik Pameran 2026",
            defaultFilter = PhotoFilter.WARM.name
        ),
        BoothThemeEntity(
            id = "theme_12",
            name = "Biru Akademik Klasik",
            category = "Sekolah",
            stylePreset = FrameStylePreset.GOLDEN_FESTIVAL.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#101E3A",
            accentColorHex = "#FACC15",
            textColorHex = "#F8FAFC",
            titleText = "OSIS & EKSTRAKURIKULER FOTOGRAFI",
            subtitleText = "PAMERAN TAHUNAN SEKOLAH",
            logoPosition = LogoPosition.TOP_RIGHT.name
        ),
        BoothThemeEntity(
            id = "theme_13",
            name = "Film Sepia Retro",
            category = "Analog",
            stylePreset = FrameStylePreset.FILM_35MM.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#1C1612",
            accentColorHex = "#D97706",
            textColorHex = "#FEF3C7",
            titleText = "VINTAGE ARCHIVE 1996–2026",
            subtitleText = "RUANG GELAP SEKOLAH",
            defaultFilter = PhotoFilter.WARM.name
        ),
        BoothThemeEntity(
            id = "theme_14",
            name = "Crimson Teater",
            category = "Sinema",
            stylePreset = FrameStylePreset.CINEMATIC_DARK.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#1E0B10",
            accentColorHex = "#FB7185",
            textColorHex = "#FFF1F2",
            titleText = "MALAM APRESIASI KARYA",
            subtitleText = "FOTOGRAFI & SINEMATOGRAFI"
        ),
        BoothThemeEntity(
            id = "theme_15",
            name = "Persegi Galeri Instagram",
            category = "Minimalis",
            stylePreset = FrameStylePreset.MINIMAL_WHITE.name,
            aspectRatio = AspectRatioPreset.RATIO_1_1.name,
            primaryColorHex = "#F8FAFC",
            accentColorHex = "#0EA5E9",
            textColorHex = "#0F172A",
            titleText = "#PAMERANFOTOSEKOLAH",
            subtitleText = "CAPTURE • SHARE • INSPIRE",
            defaultFilter = PhotoFilter.BRIGHT.name
        ),
        BoothThemeEntity(
            id = "theme_16",
            name = "Arsitektur Beton",
            category = "Editorial",
            stylePreset = FrameStylePreset.EDITORIAL_MAGAZINE.name,
            aspectRatio = AspectRatioPreset.RATIO_4_5.name,
            primaryColorHex = "#27272A",
            accentColorHex = "#E4E4E7",
            textColorHex = "#FAFAFA",
            titleText = "PERSPEKTIF & RUANG",
            subtitleText = "KATALOG PAMERAN FOTOGRAFI",
            defaultFilter = PhotoFilter.MONOCHROME.name
        ),
        BoothThemeEntity(
            id = "theme_17",
            name = "Studio Ungu Elektrik",
            category = "Modern",
            stylePreset = FrameStylePreset.NEON_STUDIO.name,
            aspectRatio = AspectRatioPreset.RATIO_4_5.name,
            primaryColorHex = "#140E24",
            accentColorHex = "#C084FC",
            textColorHex = "#FAF5FF",
            titleText = "AFTER HOURS GALLERY",
            subtitleText = "CREATIVE YOUTH EXHIBITION"
        ),
        BoothThemeEntity(
            id = "theme_18",
            name = "Krem Museum Seni",
            category = "Pameran",
            stylePreset = FrameStylePreset.CLASSIC_GALLERY.name,
            aspectRatio = AspectRatioPreset.RATIO_3_2.name,
            primaryColorHex = "#EFE9DC",
            accentColorHex = "#78350F",
            textColorHex = "#292524",
            titleText = "KURASI KARYA SISWA",
            subtitleText = "GALERI AULA UTAMA • 2026"
        ),
        BoothThemeEntity(
            id = "theme_19",
            name = "Polaroid Hitam Elegan",
            category = "Polaroid",
            stylePreset = FrameStylePreset.POLAROID_SCHOOL.name,
            aspectRatio = AspectRatioPreset.RATIO_4_5.name,
            primaryColorHex = "#15171C",
            accentColorHex = "#F2B84B",
            textColorHex = "#F8FAFC",
            titleText = "DARKROOM EDITION",
            subtitleText = "PAMERAN FOTOGRAFI 2026"
        ),
        BoothThemeEntity(
            id = "theme_20",
            name = "Cerah Festival Pagi",
            category = "Festival",
            stylePreset = FrameStylePreset.GOLDEN_FESTIVAL.name,
            aspectRatio = AspectRatioPreset.RATIO_1_1.name,
            primaryColorHex = "#FFFBEB",
            accentColorHex = "#D97706",
            textColorHex = "#451A03",
            titleText = "HARI KARYA FOTOGRAFI",
            subtitleText = "CERIA DALAM SETIAP BIDIKAN",
            defaultFilter = PhotoFilter.BRIGHT.name
        )
    )
}
