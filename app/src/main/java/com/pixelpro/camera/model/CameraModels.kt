package com.pixelpro.camera.model

enum class CameraCategory(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
    MORE("More")
}

enum class CameraMode(
    val title: String,
    val shortBadge: String,
    val category: CameraCategory,
    val description: String,
    val isVideoCapture: Boolean = false
) {
    // PHOTO CATEGORY (10 Modes)
    PHOTO("Photo", "HDR+", CameraCategory.PHOTO, "Standard Pixel HDR+ multi-frame photo"),
    ULTRA_HDR("Ultra HDR", "UHDR", CameraCategory.PHOTO, "High-dynamic-range tone-mapped capture with highlight & shadow boost"),
    WIDE_PHOTO("Wide", "0.6x", CameraCategory.PHOTO, "Ultrawide lens field of view"),
    BOKEH("Bokeh", "f/1.8", CameraCategory.PHOTO, "Portrait depth blur with adjustable aperture"),
    LIVE_PHOTO("Live", "LIVE", CameraCategory.PHOTO, "Captures still frame plus short motion clip"),
    NIGHT_SIGHT("Night Sight", "NIGHT", CameraCategory.PHOTO, "Low-light long-exposure boost & AI denoise"),
    PRO_PHOTO("Pro", "PRO", CameraCategory.PHOTO, "Full manual ISO, Shutter, Focus & White Balance"),
    MACRO_PHOTO("Macro", "MACRO", CameraCategory.PHOTO, "Close-up macro focus lock & micro-detail boost"),
    ASTRO("Astro", "ASTRO", CameraCategory.PHOTO, "Long-exposure night sky & star-trail capture"),
    RAW_DNG("RAW", "DNG", CameraCategory.PHOTO, "High-bit-depth capture with full EXIF metadata"),

    // VIDEO CATEGORY (15 Modes)
    VIDEO("Video", "4K", CameraCategory.VIDEO, "Standard stabilized video recording", true),
    SLOW_MO("Slow-Mo", "120FPS", CameraCategory.VIDEO, "High-frame-rate slow motion capture (1/4x - 1/8x)", true),
    CINEMATIC("Cinematic", "24FPS", CameraCategory.VIDEO, "2.39:1 anamorphic framing with cinematic grade", true),
    PRO_VIDEO("Pro", "PRO", CameraCategory.VIDEO, "Manual ISO, Shutter angle, Focus & WB video", true),
    LOG_VIDEO("Log Video", "P-LOG", CameraCategory.VIDEO, "Flat wide-latitude Log profile for color grading", true),
    HDR_VIDEO("HDR", "10-BIT", CameraCategory.VIDEO, "High dynamic range video tone profile", true),
    WIDE_VIDEO("Wide", "0.6x", CameraCategory.VIDEO, "Ultrawide perspective stabilized video", true),
    SHORT_VIDEO("Short", "15s", CameraCategory.VIDEO, "Vertical short-form clip with countdown timer", true),
    TIME_LAPSE("Time Lapse", "30x", CameraCategory.VIDEO, "Accelerated interval video capture", true),
    ACTION_PAN("Action Pan", "PAN", CameraCategory.VIDEO, "High-shutter action stabilization mode", true),
    NIGHT_VIDEO("Night Video", "LOW", CameraCategory.VIDEO, "Low-light boosted night recording", true),
    DUAL_VIEW("Dual View", "PIP", CameraCategory.VIDEO, "Front + Rear switching vlogger workflow", true),
    MACRO_VIDEO("Macro", "MACRO", CameraCategory.VIDEO, "Close-focus macro video recording", true),
    TELEPHOTO_VIDEO("Telephoto", "5x", CameraCategory.VIDEO, "Zoomed telephoto video with lock stabilization", true),
    DIRECTOR_MODE("Director", "DIR", CameraCategory.VIDEO, "Broadcast safe zones, timecode HUD & framing guides", true),

    // MORE CATEGORY (5 Modes)
    PANORAMA("Pano", "PANO", CameraCategory.MORE, "Guided multi-frame horizontal panorama stitcher"),
    PHOTO_SPHERE("Photo Sphere", "360°", CameraCategory.MORE, "360-degree gyro-guided spherical capture"),
    LONG_EXPOSURE("Long Exp", "TRAIL", CameraCategory.MORE, "Light trail & silky motion blur capture"),
    DOCUMENT_SCAN("Doc Scan", "DOC", CameraCategory.MORE, "High-contrast crisp document enhancement"),
    QR_LENS("QR & Lens", "LENS", CameraCategory.MORE, "Smart viewfinder reticle for visual & QR scan");

    companion object {
        fun modesFor(category: CameraCategory): List<CameraMode> =
            entries.filter { it.category == category }
    }
}

enum class CameraFilter(
    val displayName: String,
    val accentHex: Long,
    val matrix: FloatArray
) {
    ORIGINAL("Original", 0xFF9AA0A6, floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )),
    PIXEL_VIVID("Pixel Vivid", 0xFF4285F4, floatArrayOf(
        1.18f, -0.06f, -0.06f, 0f, 4f,
        -0.06f, 1.18f, -0.06f, 0f, 4f,
        -0.06f, -0.06f, 1.22f, 0f, 6f,
        0f, 0f, 0f, 1f, 0f
    )),
    TEAL_ORANGE("Teal & Orange", 0xFFFF8F00, floatArrayOf(
        1.22f, 0.05f, -0.10f, 0f, 10f,
        -0.04f, 1.04f, 0.06f, 0f, 2f,
        -0.12f, 0.14f, 1.16f, 0f, 8f,
        0f, 0f, 0f, 1f, 0f
    )),
    PORTRA_400("Portra 400", 0xFFE6A57E, floatArrayOf(
        1.08f, 0.06f, 0.00f, 0f, 12f,
        0.02f, 1.03f, 0.02f, 0f, 8f,
        0.00f, 0.04f, 0.92f, 0f, 6f,
        0f, 0f, 0f, 1f, 0f
    )),
    FUJI_VELVIA("Fuji Velvia", 0xFF34A853, floatArrayOf(
        1.20f, -0.08f, -0.04f, 0f, 0f,
        -0.04f, 1.26f, -0.08f, 0f, 2f,
        -0.06f, -0.04f, 1.22f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )),
    NOIR_BW("Noir B&W", 0xFFBDC1C6, floatArrayOf(
        0.34f, 0.66f, 0.12f, 0f, -18f,
        0.34f, 0.66f, 0.12f, 0f, -18f,
        0.34f, 0.66f, 0.12f, 0f, -18f,
        0f, 0f, 0f, 1f, 0f
    )),
    CYBERPUNK("Cyberpunk", 0xFFE040FB, floatArrayOf(
        1.25f, 0.00f, 0.18f, 0f, -5f,
        -0.08f, 0.95f, 0.12f, 0f, 0f,
        0.15f, 0.10f, 1.32f, 0f, 12f,
        0f, 0f, 0f, 1f, 0f
    )),
    GOLDEN_HOUR("Golden Hour", 0xFFFDD663, floatArrayOf(
        1.20f, 0.08f, 0.00f, 0f, 14f,
        0.04f, 1.06f, 0.00f, 0f, 6f,
        0.00f, 0.00f, 0.82f, 0f, -8f,
        0f, 0f, 0f, 1f, 0f
    )),
    MOODY_MATTE("Moody Matte", 0xFF78909C, floatArrayOf(
        0.88f, 0.04f, 0.04f, 0f, 18f,
        0.04f, 0.90f, 0.04f, 0f, 18f,
        0.04f, 0.06f, 0.94f, 0f, 22f,
        0f, 0f, 0f, 1f, 0f
    )),
    LOG_FLAT("P-Log Flat", 0xFF90A4AE, floatArrayOf(
        0.74f, 0.08f, 0.08f, 0f, 32f,
        0.08f, 0.74f, 0.08f, 0f, 32f,
        0.08f, 0.08f, 0.74f, 0f, 32f,
        0f, 0f, 0f, 1f, 0f
    )),
    ULTRA_HDR_BOOST("Ultra HDR+", 0xFF8AB4F8, floatArrayOf(
        1.24f, -0.05f, -0.05f, 0f, -8f,
        -0.05f, 1.24f, -0.05f, 0f, -8f,
        -0.05f, -0.05f, 1.24f, 0f, -8f,
        0f, 0f, 0f, 1f, 0f
    )),
    VINTAGE_70S("Vintage 70s", 0xFFD4A373, floatArrayOf(
        1.05f, 0.14f, 0.06f, 0f, 10f,
        0.08f, 0.96f, 0.08f, 0f, 8f,
        0.04f, 0.08f, 0.78f, 0f, 14f,
        0f, 0f, 0f, 1f, 0f
    )),
    EMERALD("Emerald", 0xFF00BFA5, floatArrayOf(
        0.88f, 0.00f, 0.00f, 0f, -4f,
        0.04f, 1.18f, 0.06f, 0f, 6f,
        0.00f, 0.08f, 1.02f, 0f, 4f,
        0f, 0f, 0f, 1f, 0f
    )),
    DESERT_WARM("Desert Warm", 0xFFFFAB40, floatArrayOf(
        1.18f, 0.10f, 0.00f, 0f, 12f,
        0.02f, 1.02f, 0.00f, 0f, 4f,
        0.00f, 0.00f, 0.85f, 0f, -6f,
        0f, 0f, 0f, 1f, 0f
    )),
    ARCTIC_BLUE("Arctic Blue", 0xFF40C4FF, floatArrayOf(
        0.88f, 0.00f, 0.04f, 0f, -4f,
        0.00f, 1.02f, 0.08f, 0f, 4f,
        0.04f, 0.10f, 1.24f, 0f, 12f,
        0f, 0f, 0f, 1f, 0f
    )),
    DRAMATIC_MONO("Dramatic Mono", 0xFFECEFF1, floatArrayOf(
        0.42f, 0.72f, 0.14f, 0f, -34f,
        0.42f, 0.72f, 0.14f, 0f, -34f,
        0.42f, 0.72f, 0.14f, 0f, -34f,
        0f, 0f, 0f, 1f, 0f
    )),
    PASTEL_DREAM("Pastel Dream", 0xFFF48FB1, floatArrayOf(
        1.02f, 0.06f, 0.06f, 0f, 22f,
        0.06f, 1.00f, 0.06f, 0f, 20f,
        0.08f, 0.06f, 1.08f, 0f, 24f,
        0f, 0f, 0f, 1f, 0f
    )),
    TOKYO_NIGHT("Tokyo Night", 0xFF7C4DFF, floatArrayOf(
        1.08f, -0.05f, 0.14f, 0f, -10f,
        -0.04f, 0.98f, 0.10f, 0f, -4f,
        0.10f, 0.08f, 1.28f, 0f, 10f,
        0f, 0f, 0f, 1f, 0f
    )),
    INFRARED("Infrared Art", 0xFFFF5252, floatArrayOf(
        0.10f, 1.15f, 0.10f, 0f, 0f,
        0.80f, 0.10f, 0.10f, 0f, -8f,
        0.20f, 0.10f, 0.85f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )),
    SEPIA_ARCHIVE("Sepia Archive", 0xFFBCAAA4, floatArrayOf(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    ))
}

data class ProManualState(
    val iso: Int = 200,
    val autoIso: Boolean = true,
    val shutterSpeedDenom: Int = 120,
    val autoShutter: Boolean = true,
    val focusDistance: Float = 0.5f,
    val autoFocus: Boolean = true,
    val wbKelvin: Int = 5500,
    val autoWb: Boolean = true,
    val evCompensation: Float = 0f,
    val bokehAperture: Float = 2.0f,
    val zoomRatio: Float = 1.0f,
    val filterIntensity: Float = 1.0f,
    val slowMoFactor: Int = 4,
    val timeLapseSpeed: Int = 30,
    val shortDurationSec: Int = 15
)

enum class SettingType { TOGGLE, SLIDER, CHOICE }

enum class SettingCategory(val title: String, val subtitle: String) {
    GENERAL("General & UI", "Grid, leveler, gestures, haptics & quick controls"),
    PHOTO_HDR("Photo & HDR+ Engine", "Ultra HDR, multi-frame merge, Sabre & AWB"),
    VIDEO_CINEMA("Video & Cinema Engine", "Resolution, FPS, codecs, bitrate, Log & EIS"),
    PRO_CAMERA2("Pro Manual & Camera2", "ISO bounds, focus peaking, zebra & HAL controls"),
    LIBPATCHER("Color Science & LibPatcher", "Sharpness, denoise, tone curves & micro-contrast"),
    LENSES("Lenses & Multi-Camera", "Main, Wide, Macro, Telephoto & Front calibration"),
    MOTION_TIMELAPSE("Slow-Mo, Time Lapse & Motion", "High-FPS, interval, Astro & Live Photo"),
    PANO_SPHERE("Panorama & Photo Sphere", "Stitching quality, gyro calibration & 360° options"),
    FILTERS_LUTS("Filters, LUTs & Grading", "3D LUT engine, film grain, split-tone & halation"),
    AI_COMPUTATIONAL("AI & Computational", "Portrait depth, Night Sight AI & Top Shot"),
    STORAGE_EXIF("Storage, Formats & EXIF", "JPEG/HEIF/RAW, watermark, GPS & custom naming"),
    AUDIO_MIC("Audio & External Mic", "USB-C mic, stereo gain, wind filter & AAC"),
    PLUGINS_CONFIG("Plugins & Extensions", "Modular AI packs, OpenCV, LUTs & XML configs"),
    DEVELOPER("Developer & Diagnostics", "Camera2 inspector, thermal & 4GB RAM guard")
}

data class CameraSettingItem(
    val key: String,
    val title: String,
    val description: String,
    val category: SettingCategory,
    val type: SettingType,
    val defaultValue: String,
    val options: List<String> = emptyList(),
    val minVal: Float = 0f,
    val maxVal: Float = 100f,
    val step: Float = 1f,
    val unit: String = ""
)

data class PluginModule(
    val id: String,
    val name: String,
    val version: String,
    val category: String,
    val estimatedSizeMb: Int,
    val description: String,
    val assetPath: String,
    val enabledByDefault: Boolean = true
)
