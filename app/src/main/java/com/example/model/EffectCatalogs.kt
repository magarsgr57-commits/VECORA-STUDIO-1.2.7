package com.example.model

enum class PlanGate { FREE, PRO, PRO_MAX }

data class VfxCatalogItem(
  val id: String,
  val name: String,
  val category: String,
  val tier: PlanGate,
  val primaryColorHex: Long,
  val secondaryColorHex: Long
)

data class LutCatalogItem(
  val id: String,
  val name: String,
  val category: String,
  val tier: PlanGate,
  val redGain: Float,
  val greenGain: Float,
  val blueGain: Float,
  val contrastBoost: Float,
  val saturationBoost: Float,
  val warmth: Float
)

data class FilterCatalogItem(
  val id: String,
  val name: String,
  val category: String,
  val tier: PlanGate,
  val brightness: Float,
  val contrast: Float,
  val saturation: Float,
  val warmth: Float
)

data class TextStyleItem(
  val id: String,
  val name: String,
  val tier: PlanGate,
  val textColorHex: Long,
  val strokeColorHex: Long,
  val bgColorHex: Long,
  val shadowRadius: Float
)

data class TextAnimItem(
  val id: String,
  val name: String,
  val tier: PlanGate
)

data class FontOptionItem(
  val id: String,
  val name: String,
  val sampleText: String,
  val tier: PlanGate
)

data class TransitionCatalogItem(
  val id: String,
  val name: String,
  val tier: PlanGate
)

data class SfxCatalogItem(
  val id: String,
  val name: String,
  val category: String,
  val durationMs: Long,
  val baseFreqHz: Float,
  val endFreqHz: Float,
  val tier: PlanGate
)

data class TemplateCatalogItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val aspectRatio: String,
  val lutId: String,
  val vfxId: String,
  val textPreset: String,
  val tier: PlanGate,
  val accentHex: Long
)

data class BillingPlanOption(
  val productId: String,
  val title: String,
  val tier: MembershipTier,
  val fallbackPrice: String,
  val renewalPeriod: String,
  val isSubscription: Boolean,
  val savingsBadge: String? = null
)

object EffectCatalogs {

  val vfxCategories = listOf("ELECTRIC", "FIRE", "DIGITAL", "CINEMATIC", "WEATHER", "ANIME")

  val vfxItems = listOf(
    // ELECTRIC
    VfxCatalogItem("elec_lightning", "Lightning", "ELECTRIC", PlanGate.FREE, 0xFF00D4FF, 0xFFFFFFFF),
    VfxCatalogItem("elec_aura", "Electric Aura", "ELECTRIC", PlanGate.FREE, 0xFF9D4EDD, 0xFF00D4FF),
    VfxCatalogItem("elec_ring", "Energy Ring", "ELECTRIC", PlanGate.PRO, 0xFF38BDF8, 0xFFC084FC),
    VfxCatalogItem("elec_sparks", "Electric Sparks", "ELECTRIC", PlanGate.FREE, 0xFF00D4FF, 0xFFFBBF24),
    VfxCatalogItem("elec_thunder", "Thunder", "ELECTRIC", PlanGate.PRO, 0xFF7DD3FC, 0xFF6D28D9),
    VfxCatalogItem("elec_neon", "Neon Energy", "ELECTRIC", PlanGate.PRO_MAX, 0xFFC084FC, 0xFF00F5D4),

    // FIRE
    VfxCatalogItem("fire_overlay", "Fire Overlay", "FIRE", PlanGate.FREE, 0xFFFF6B00, 0xFFFFD166),
    VfxCatalogItem("fire_smoke", "Smoke", "FIRE", PlanGate.FREE, 0xFF94A3B8, 0xFF475569),
    VfxCatalogItem("fire_flame", "Flame Particles", "FIRE", PlanGate.PRO, 0xFFFF4500, 0xFFFFB703),
    VfxCatalogItem("fire_sparks", "Fire Sparks", "FIRE", PlanGate.FREE, 0xFFFB923C, 0xFFFDE047),
    VfxCatalogItem("fire_edges", "Burning Edges", "FIRE", PlanGate.PRO_MAX, 0xFFDC2626, 0xFFF97316),

    // DIGITAL
    VfxCatalogItem("dig_rgb", "RGB Split", "DIGITAL", PlanGate.FREE, 0xFFFF006E, 0xFF00F5D4),
    VfxCatalogItem("dig_glitch", "Glitch", "DIGITAL", PlanGate.FREE, 0xFF00D4FF, 0xFFFF007F),
    VfxCatalogItem("dig_vhs", "VHS", "DIGITAL", PlanGate.PRO, 0xFFEC4899, 0xFF22D3EE),
    VfxCatalogItem("dig_hologram", "Hologram", "DIGITAL", PlanGate.PRO, 0xFF00D4FF, 0xFF6366F1),
    VfxCatalogItem("dig_pixel", "Pixel Distortion", "DIGITAL", PlanGate.PRO_MAX, 0xFFA855F7, 0xFF06B6D4),
    VfxCatalogItem("dig_noise", "Digital Noise", "DIGITAL", PlanGate.FREE, 0xFFE2E8F0, 0xFF64748B),

    // CINEMATIC
    VfxCatalogItem("cin_flare", "Lens Flare", "CINEMATIC", PlanGate.FREE, 0xFFFDE047, 0xFFFB923C),
    VfxCatalogItem("cin_leak", "Light Leak", "CINEMATIC", PlanGate.FREE, 0xFFFF7B54, 0xFFFFB26B),
    VfxCatalogItem("cin_burn", "Film Burn", "CINEMATIC", PlanGate.PRO, 0xFFEA580C, 0xFFFACC15),
    VfxCatalogItem("cin_bokeh", "Bokeh", "CINEMATIC", PlanGate.FREE, 0xFFC084FC, 0xFF38BDF8),
    VfxCatalogItem("cin_grain", "Film Grain", "CINEMATIC", PlanGate.FREE, 0xFFCBD5E1, 0xFF334155),
    VfxCatalogItem("cin_dust", "Dust Particles", "CINEMATIC", PlanGate.PRO, 0xFFE2E8F0, 0xFF94A3B8),
    VfxCatalogItem("cin_mblur", "Motion Blur", "CINEMATIC", PlanGate.PRO, 0xFF818CF8, 0xFF38BDF8),
    VfxCatalogItem("cin_shake", "Camera Shake", "CINEMATIC", PlanGate.FREE, 0xFF9D4EDD, 0xFF00D4FF),
    VfxCatalogItem("cin_3dzoom", "3D Zoom", "CINEMATIC", PlanGate.PRO_MAX, 0xFF00D4FF, 0xFF9D4EDD),

    // WEATHER
    VfxCatalogItem("wea_rain", "Rain", "WEATHER", PlanGate.FREE, 0xFF7DD3FC, 0xFFE0F2FE),
    VfxCatalogItem("wea_snow", "Snow", "WEATHER", PlanGate.FREE, 0xFFFFFFFF, 0xFFBAE6FD),
    VfxCatalogItem("wea_fog", "Fog", "WEATHER", PlanGate.PRO, 0xFFCBD5E1, 0xFF64748B),
    VfxCatalogItem("wea_wind", "Wind", "WEATHER", PlanGate.PRO, 0xFFA5F3FC, 0xFF67E8F9),
    VfxCatalogItem("wea_storm", "Storm", "WEATHER", PlanGate.PRO_MAX, 0xFF38BDF8, 0xFF312E81),
    VfxCatalogItem("wea_cloud", "Cloud Overlay", "WEATHER", PlanGate.FREE, 0xFFF1F5F9, 0xFF94A3B8),

    // ANIME
    VfxCatalogItem("ani_impact", "Anime Impact", "ANIME", PlanGate.FREE, 0xFFFFFFFF, 0xFF9D4EDD),
    VfxCatalogItem("ani_speed", "Speed Lines", "ANIME", PlanGate.FREE, 0xFFE2E8F0, 0xFF00D4FF),
    VfxCatalogItem("ani_aura", "Energy Aura", "ANIME", PlanGate.PRO, 0xFFC084FC, 0xFF00D4FF),
    VfxCatalogItem("ani_flash", "Manga Flash", "ANIME", PlanGate.PRO, 0xFFFFFFFF, 0xFF09090F),
    VfxCatalogItem("ani_trails", "Motion Trails", "ANIME", PlanGate.PRO_MAX, 0xFF9D4EDD, 0xFF38BDF8)
  )

  val luts = listOf(
    LutCatalogItem("none", "Original", "Original", PlanGate.FREE, 1f, 1f, 1f, 0f, 0f, 0f),
    LutCatalogItem("teal_orange", "Teal & Orange", "Teal and Orange", PlanGate.FREE, 1.12f, 0.96f, 0.88f, 0.14f, 0.16f, 0.12f),
    LutCatalogItem("dark_moody", "Dark Moody", "Dark Moody", PlanGate.FREE, 0.88f, 0.90f, 0.96f, 0.22f, -0.18f, -0.08f),
    LutCatalogItem("golden_film", "Golden Film", "Golden Film", PlanGate.FREE, 1.15f, 1.04f, 0.82f, 0.10f, 0.12f, 0.28f),
    LutCatalogItem("vintage_film", "Vintage Film", "Vintage Film", PlanGate.FREE, 1.06f, 0.98f, 0.86f, -0.05f, -0.14f, 0.18f),
    LutCatalogItem("cyberpunk", "Cyberpunk Neon", "Cyberpunk", PlanGate.PRO, 1.05f, 0.86f, 1.24f, 0.24f, 0.30f, -0.18f),
    LutCatalogItem("nature_film", "Nature Film", "Nature Film", PlanGate.FREE, 0.96f, 1.10f, 0.94f, 0.08f, 0.14f, 0.04f),
    LutCatalogItem("kodak_2383", "Kodak Inspired", "Kodak Inspired", PlanGate.PRO, 1.10f, 1.01f, 0.90f, 0.18f, 0.08f, 0.14f),
    LutCatalogItem("fuji_eterna", "Fuji Inspired", "Fuji Inspired", PlanGate.PRO, 0.94f, 1.06f, 1.04f, 0.06f, -0.06f, -0.04f),
    LutCatalogItem("cinema_blue", "Cinema Blue", "Cinema Blue", PlanGate.PRO, 0.86f, 0.98f, 1.20f, 0.16f, -0.04f, -0.22f),
    LutCatalogItem("orange_blue", "Orange & Blue", "Orange and Blue", PlanGate.PRO, 1.14f, 0.95f, 1.08f, 0.18f, 0.15f, 0.08f),
    LutCatalogItem("bw_noir", "Noir Monochrome", "Black and White", PlanGate.FREE, 1.0f, 1.0f, 1.0f, 0.28f, -1.0f, 0f),
    LutCatalogItem("soft_pastel", "Soft Pastel", "Soft Pastel", PlanGate.FREE, 1.06f, 1.02f, 1.08f, -0.14f, -0.12f, 0.05f),
    LutCatalogItem("anime_color", "Anime Vivid", "Anime Color", PlanGate.PRO_MAX, 1.08f, 1.05f, 1.14f, 0.15f, 0.32f, 0.02f),
    LutCatalogItem("night_city", "Night City", "Night City", PlanGate.PRO, 0.92f, 0.94f, 1.18f, 0.20f, 0.10f, -0.16f),
    LutCatalogItem("sunset_glow", "Sunset Glow", "Sunset", PlanGate.FREE, 1.18f, 0.98f, 0.84f, 0.12f, 0.18f, 0.32f),
    LutCatalogItem("wedding_film", "Wedding Film", "Wedding Film", PlanGate.PRO_MAX, 1.05f, 1.03f, 0.98f, -0.04f, -0.05f, 0.10f),
    LutCatalogItem("travel_film", "Travel Film", "Travel Film", PlanGate.PRO_MAX, 1.08f, 1.04f, 0.95f, 0.14f, 0.20f, 0.10f)
  )

  val filterCategories = listOf(
    "Cinematic", "Portrait", "Vintage", "Gaming", "Anime", "Travel",
    "Nature", "Wedding", "Night", "Food", "Black and White", "Social Media"
  )

  val filters = listOf(
    FilterCatalogItem("flt_cinematic_1", "Anamorphic Prime", "Cinematic", PlanGate.FREE, 0.0f, 0.18f, 0.06f, -0.05f),
    FilterCatalogItem("flt_cinematic_2", "IMAX Drama", "Cinematic", PlanGate.PRO, -0.04f, 0.26f, -0.08f, -0.10f),
    FilterCatalogItem("flt_portrait_1", "Soft Skin Glow", "Portrait", PlanGate.FREE, 0.06f, -0.06f, 0.05f, 0.12f),
    FilterCatalogItem("flt_portrait_2", "Studio Key", "Portrait", PlanGate.PRO, 0.04f, 0.12f, 0.02f, 0.04f),
    FilterCatalogItem("flt_vintage_1", "8mm Retro", "Vintage", PlanGate.FREE, 0.02f, -0.08f, -0.22f, 0.24f),
    FilterCatalogItem("flt_gaming_1", "Esports Hyper", "Gaming", PlanGate.FREE, 0.02f, 0.22f, 0.32f, -0.14f),
    FilterCatalogItem("flt_anime_1", "Sakura Pop", "Anime", PlanGate.PRO, 0.08f, 0.10f, 0.28f, 0.06f),
    FilterCatalogItem("flt_travel_1", "Himalayan Crisp", "Travel", PlanGate.FREE, 0.04f, 0.14f, 0.18f, 0.04f),
    FilterCatalogItem("flt_nature_1", "Emerald Valley", "Nature", PlanGate.FREE, 0.0f, 0.12f, 0.22f, -0.02f),
    FilterCatalogItem("flt_wedding_1", "Ivory Dream", "Wedding", PlanGate.PRO, 0.08f, -0.04f, -0.06f, 0.14f),
    FilterCatalogItem("flt_night_1", "Midnight Neon", "Night", PlanGate.FREE, -0.06f, 0.20f, 0.16f, -0.22f),
    FilterCatalogItem("flt_food_1", "Warm Savory", "Food", PlanGate.FREE, 0.05f, 0.12f, 0.24f, 0.20f),
    FilterCatalogItem("flt_bw_1", "Silver Gelatin", "Black and White", PlanGate.FREE, 0.0f, 0.25f, -1.0f, 0f),
    FilterCatalogItem("flt_social_1", "Reel Punch", "Social Media", PlanGate.PRO_MAX, 0.04f, 0.18f, 0.26f, 0.08f)
  )

  val textStyles = listOf(
    TextStyleItem("3d_chrome", "3D Chrome", PlanGate.PRO, 0xFFE2E8F0, 0xFF64748B, 0x00000000, 10f),
    TextStyleItem("metallic_gold", "Metallic Gold", PlanGate.PRO, 0xFFFDE047, 0xFFB45309, 0x00000000, 12f),
    TextStyleItem("neon_glow", "Neon Glow", PlanGate.FREE, 0xFFFFFFFF, 0xFF9D4EDD, 0x00000000, 18f),
    TextStyleItem("fire_text", "Fire Text", PlanGate.PRO, 0xFFFFB703, 0xFFDC2626, 0x00000000, 16f),
    TextStyleItem("electric_text", "Electric Text", PlanGate.FREE, 0xFF00D4FF, 0xFF6D28D9, 0x00000000, 16f),
    TextStyleItem("gradient", "Gradient", PlanGate.FREE, 0xFFC084FC, 0xFF00D4FF, 0x00000000, 8f),
    TextStyleItem("glass_text", "Glass Text", PlanGate.PRO, 0xFFFFFFFF, 0x80FFFFFF, 0x441A1A28, 6f),
    TextStyleItem("outline", "Outline", PlanGate.FREE, 0x00000000, 0xFFFFFFFF, 0x00000000, 0f),
    TextStyleItem("shadow", "Shadow", PlanGate.FREE, 0xFFFFFFFF, 0xFF000000, 0x00000000, 14f),
    TextStyleItem("retro", "Retro", PlanGate.FREE, 0xFFFDA4AF, 0xFFBE123C, 0xCC1E1B4B, 6f),
    TextStyleItem("gaming", "Gaming", PlanGate.PRO, 0xFF38BDF8, 0xFF9D4EDD, 0xCC09090F, 12f),
    TextStyleItem("cinematic_title", "Cinematic Titles", PlanGate.PRO_MAX, 0xFFF8FAFC, 0xFF000000, 0x8809090F, 8f)
  )

  val textAnimations = listOf(
    TextAnimItem("fade", "Fade", PlanGate.FREE),
    TextAnimItem("bounce", "Bounce", PlanGate.FREE),
    TextAnimItem("typewriter", "Typewriter", PlanGate.FREE),
    TextAnimItem("slide", "Slide", PlanGate.FREE),
    TextAnimItem("pop", "Pop", PlanGate.FREE),
    TextAnimItem("rotate", "Rotate", PlanGate.PRO),
    TextAnimItem("zoom", "Zoom", PlanGate.FREE),
    TextAnimItem("glitch", "Glitch", PlanGate.PRO),
    TextAnimItem("wave", "Wave", PlanGate.PRO),
    TextAnimItem("kinetic", "Kinetic Typography", PlanGate.PRO_MAX)
  )

  val fonts = listOf(
    FontOptionItem("space_grotesk", "Space Grotesk", "VEXORA STUDIO", PlanGate.FREE),
    FontOptionItem("plus_jakarta", "Plus Jakarta Sans", "Clean Modern Sans", PlanGate.FREE),
    FontOptionItem("noto_devanagari", "नेपाली युनिकोड (Noto)", "नमस्ते नेपाल • भेक्सोरा", PlanGate.FREE),
    FontOptionItem("jetbrains_mono", "JetBrains Mono", "00:15 • 60FPS", PlanGate.FREE),
    FontOptionItem("bebas_neue", "Bebas Neue", "CINEMA TITLE", PlanGate.FREE),
    FontOptionItem("orbitron", "Orbitron Cyber", "CYBER 2077", PlanGate.PRO),
    FontOptionItem("playfair", "Playfair Display", "Luxury Serif", PlanGate.PRO),
    FontOptionItem("pacifico", "Pacifico Script", "Travel Story", PlanGate.FREE)
  )

  val transitions = listOf(
    TransitionCatalogItem("fade", "Fade", PlanGate.FREE),
    TransitionCatalogItem("zoom", "Zoom", PlanGate.FREE),
    TransitionCatalogItem("spin", "Spin", PlanGate.FREE),
    TransitionCatalogItem("swipe", "Swipe", PlanGate.FREE),
    TransitionCatalogItem("blur", "Blur", PlanGate.FREE),
    TransitionCatalogItem("flash", "Flash", PlanGate.FREE),
    TransitionCatalogItem("glitch", "Glitch", PlanGate.PRO),
    TransitionCatalogItem("rgb", "RGB", PlanGate.PRO),
    TransitionCatalogItem("light_leak", "Light Leak", PlanGate.PRO),
    TransitionCatalogItem("3d_rotation", "3D Rotation", PlanGate.PRO),
    TransitionCatalogItem("camera_shake", "Camera Shake", PlanGate.FREE),
    TransitionCatalogItem("whip_pan", "Whip Pan", PlanGate.PRO_MAX),
    TransitionCatalogItem("smooth_velocity", "Smooth Velocity", PlanGate.PRO_MAX),
    TransitionCatalogItem("film_burn", "Film Burn", PlanGate.PRO)
  )

  val sfxLibrary = listOf(
    SfxCatalogItem("sfx_whoosh", "Cinematic Whoosh", "Transition", 800L, 180f, 620f, PlanGate.FREE),
    SfxCatalogItem("sfx_impact", "Sub Bass Impact", "Impact", 1100L, 140f, 42f, PlanGate.FREE),
    SfxCatalogItem("sfx_zap", "Electric Zap", "Sci-Fi", 650L, 880f, 210f, PlanGate.FREE),
    SfxCatalogItem("sfx_riser", "Tension Riser", "Cinematic", 1800L, 120f, 960f, PlanGate.PRO),
    SfxCatalogItem("sfx_pop", "UI Pop Click", "Social", 300L, 520f, 980f, PlanGate.FREE),
    SfxCatalogItem("sfx_thunder", "Thunder Crack", "Weather", 1600L, 160f, 55f, PlanGate.PRO)
  )

  val templates = listOf(
    TemplateCatalogItem("tpl_cyber_reel", "Neon Cyber Reel", "9:16 • Glitch + Electric VFX", "9:16", "cyberpunk", "dig_glitch", "VEXORA CYBER", PlanGate.FREE, 0xFF9D4EDD),
    TemplateCatalogItem("tpl_himalaya_vlog", "Himalayan Travel", "16:9 • Golden Film LUT", "16:9", "golden_film", "cin_flare", "NEPAL JOURNEY", PlanGate.FREE, 0xFF00D4FF),
    TemplateCatalogItem("tpl_anime_amv", "Anime Speed Impact", "9:16 • Speed Lines + Aura", "9:16", "anime_color", "ani_speed", "UNLEASHED", PlanGate.PRO, 0xFFC084FC),
    TemplateCatalogItem("tpl_noir_cinema", "Noir Cinema Short", "4:5 • Monochrome + Grain", "4:5", "bw_noir", "cin_grain", "CHAPTER ONE", PlanGate.FREE, 0xFF38BDF8)
  )

  val billingPlans = listOf(
    BillingPlanOption("vexora_pro_monthly", "Vexora Pro Monthly", MembershipTier.PRO, "$4.99", "Billed monthly • Cancel anytime in Google Play", true),
    BillingPlanOption("vexora_pro_yearly", "Vexora Pro Yearly", MembershipTier.PRO, "$34.99", "Billed annually • Save 41%", true, "SAVE 41%"),
    BillingPlanOption("vexora_pro_lifetime", "Vexora Pro Lifetime", MembershipTier.PRO, "$69.99", "One-time purchase • No recurring renewal", false, "ONE-TIME"),
    BillingPlanOption("vexora_promax_monthly", "Vexora Pro Max Monthly", MembershipTier.PRO_MAX, "$8.99", "Billed monthly • Cancel anytime in Google Play", true),
    BillingPlanOption("vexora_promax_yearly", "Vexora Pro Max Yearly", MembershipTier.PRO_MAX, "$59.99", "Billed annually • Save 44%", true, "BEST VALUE")
  )
}
