package com.example.data.model

enum class CameraSource(val label: String, val subtitle: String) {
    TABLET_CAMERA(
        label = "Kamera Tablet (CameraX)",
        subtitle = "Live view & jepret langsung dari kamera perangkat"
    ),
    WATCH_FOLDER(
        label = "Pantau Folder (SAF)",
        subtitle = "Otomatis proses setiap foto baru di folder pilihan"
    ),
    WIFI_FTP(
        label = "Wi-Fi FTP (Sony A6400)",
        subtitle = "Server FTP lokal tertanam untuk transfer langsung dari kamera"
    ),
    USB_OTG(
        label = "USB / OTG (PTP/MTP)",
        subtitle = "Deteksi kamera Sony/DSLR via kabel USB-C OTG"
    )
}

enum class OperationMode(val label: String) {
    OPERATOR("Mode Operator"),
    SELF_SERVICE("Mode Mandiri")
}

enum class PhotoStatus(val label: String) {
    RECEIVED("Diterima"),
    PROCESSED("Diproses"),
    WAITING_UPLOAD("Menunggu"),
    UPLOADING("Mengunggah"),
    UPLOADED("Selesai"),
    FAILED("Gagal"),
    ARCHIVED("Arsip")
}

enum class AspectRatioPreset(
    val label: String,
    val outputWidth: Int,
    val outputHeight: Int
) {
    RATIO_3_2("3:2 Lanskap", 1800, 1200),
    RATIO_4_5("4:5 Potret", 1200, 1500),
    RATIO_1_1("1:1 Persegi", 1440, 1440),
    RATIO_2_3("2:3 Strip / 4R", 1200, 1800);

    val isLandscape: Boolean
        get() = outputWidth > outputHeight

    val isPortrait: Boolean
        get() = outputHeight > outputWidth

    val isSquare: Boolean
        get() = outputWidth == outputHeight

    val orientationLabel: String
        get() = when {
            isLandscape -> "Landscape"
            isPortrait -> "Portrait"
            else -> "Persegi 1:1"
        }
}

enum class ThemeOrientationFilter(val label: String) {
    ALL("Semua"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
    SQUARE("Persegi")
}

enum class PhotoFilter(val label: String) {
    NONE("Asli"),
    MONOCHROME("Hitam-Putih"),
    WARM("Hangat"),
    BRIGHT("Cerah")
}

enum class PrintPaperSize(val label: String, val shortLabel: String) {
    A6("A6 (105×148 mm)", "A6"),
    A5("A5 (148×210 mm)", "A5"),
    A4("A4 (210×297 mm)", "A4")
}

enum class PrintOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class PrintLayout(val label: String, val photosPerSheet: Int) {
    ONE_PER_PAGE("1 Foto / Lembar", 1),
    TWO_PER_PAGE("2 Foto / Lembar", 2),
    FOUR_PER_PAGE("4 Foto / Lembar", 4)
}

enum class LogoPosition(val label: String) {
    TOP_LEFT("Kiri Atas"),
    TOP_RIGHT("Kanan Atas"),
    BOTTOM_LEFT("Kiri Bawah"),
    BOTTOM_RIGHT("Kanan Bawah")
}

enum class FrameStylePreset(val label: String) {
    CLASSIC_GALLERY("Galeri Klasik"),
    POLAROID_SCHOOL("Polaroid Sekolah"),
    CINEMATIC_DARK("Sinematik Gelap"),
    FILM_35MM("Film 35mm"),
    GOLDEN_FESTIVAL("Festival Emas"),
    MINIMAL_WHITE("Minimalis Putih"),
    EDITORIAL_MAGAZINE("Editorial Majalah"),
    NEON_STUDIO("Studio Modern"),
    STRIP_DUAL_3("Strip Kembar 3 Pose"),
    COLLAGE_2X2("Kolase 4 Pose (2×2)"),
    CUSTOM_PNG("Frame PNG Kustom")
}
