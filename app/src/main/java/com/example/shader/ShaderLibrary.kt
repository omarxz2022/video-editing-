package com.example.shader

enum class ShaderCategory(val label: String) {
  GLOW_COLOR("Glow & Color"),
  GLITCH_CRT("Glitch & CRT"),
  BLUR_DISTORTION("Blur & Lens"),
  ATMOSPHERE("Atmosphere"),
  MOTION("Motion"),
}

enum class ParamType {
  FLOAT,
  BOOL,
}

data class ShaderParamSpec(
  val key: String,
  val label: String,
  val min: Float,
  val max: Float,
  val defaultValue: Float,
  val type: ParamType = ParamType.FLOAT,
)

data class ShaderSpec(
  val id: String,
  val displayName: String,
  val category: ShaderCategory,
  val assetFile: String,
  val params: List<ShaderParamSpec>,
) {
  fun defaultParamMap(): Map<String, Float> = params.associate { it.key to it.defaultValue }
}

object ShaderLibrary {
  val allShaders: List<ShaderSpec> =
    listOf(
      // 1
      ShaderSpec(
        id = "bloom_new",
        displayName = "Bloom Glow",
        category = ShaderCategory.GLOW_COLOR,
        assetFile = "shaders/bloom_new.frag",
        params =
          listOf(
            ShaderParamSpec("Threshold", "Threshold", 0.0f, 0.95f, 0.45f),
            ShaderParamSpec("Intensity", "Intensity", 0.0f, 4.0f, 1.5f),
            ShaderParamSpec("MipBias", "Spread", 1.0f, 12.0f, 4.0f),
          ),
      ),
      // 2
      ShaderSpec(
        id = "barrel_blur",
        displayName = "Barrel Blur",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/barrel_blur.frag",
        params =
          listOf(
            ShaderParamSpec("barrel", "Barrel", 0.0f, 2.0f, 0.45f),
            ShaderParamSpec("zoom", "Zoom", 0.4f, 2.0f, 1.0f),
            ShaderParamSpec("doChroma", "Chromatic", 0.0f, 1.0f, 1.0f, ParamType.BOOL),
            ShaderParamSpec("angle", "Angle", -180.0f, 180.0f, 0.0f),
            ShaderParamSpec("x", "Offset X", -0.5f, 0.5f, 0.0f),
            ShaderParamSpec("y", "Offset Y", -0.5f, 0.5f, 0.0f),
          ),
      ),
      // 3
      ShaderSpec(
        id = "bars",
        displayName = "Cinema Bars",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/bars.frag",
        params =
          listOf(
            ShaderParamSpec("effect", "Top/Bottom", 0.0f, 0.45f, 0.12f),
            ShaderParamSpec("effect2", "Left/Right", 0.0f, 0.45f, 0.0f),
            ShaderParamSpec("angle1", "Angle H", -1.57f, 1.57f, 0.0f),
            ShaderParamSpec("angle2", "Angle V", -1.57f, 1.57f, 0.0f),
          ),
      ),
      // 4
      ShaderSpec(
        id = "better_blur",
        displayName = "Better Blur",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/better_blur.frag",
        params =
          listOf(
            ShaderParamSpec("strength", "Strength", 0.0f, 30.0f, 10.0f),
            ShaderParamSpec("loops", "Loops", 4.0f, 20.0f, 12.0f),
            ShaderParamSpec("quality", "Quality", 1.0f, 5.0f, 3.0f),
          ),
      ),
      // 5
      ShaderSpec(
        id = "chroma_aberr",
        displayName = "Chroma Aberr",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/chroma_aberr.frag",
        params = listOf(ShaderParamSpec("strength", "Strength", 0.0f, 5.0f, 1.2f)),
      ),
      // 6
      ShaderSpec(
        id = "chrom_ab_blue_swap",
        displayName = "ChromAb Blue Swap",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/chrom_ab_blue_swap.frag",
        params = listOf(ShaderParamSpec("strength", "Strength", -0.05f, 0.05f, 0.012f)),
      ),
      // 7
      ShaderSpec(
        id = "chrom_ab",
        displayName = "ChromAb Split",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/chrom_ab.frag",
        params = listOf(ShaderParamSpec("strength", "Strength", -0.05f, 0.05f, 0.012f)),
      ),
      // 8
      ShaderSpec(
        id = "chromatic_radial_blur",
        displayName = "Chromatic Radial",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/chromatic_radial_blur.frag",
        params =
          listOf(
            ShaderParamSpec("blur", "Blur", 0.0f, 1.5f, 0.35f),
            ShaderParamSpec("falloff", "Falloff", 0.2f, 4.0f, 1.5f),
          ),
      ),
      // 9
      ShaderSpec(
        id = "cinematic_2",
        displayName = "Cinematic Grade",
        category = ShaderCategory.GLOW_COLOR,
        assetFile = "shaders/cinematic_2.frag",
        params =
          listOf(
            ShaderParamSpec("EExposure", "Exposure", -2.0f, 2.0f, 0.1f),
            ShaderParamSpec("EContrast", "Contrast", 0.5f, 2.0f, 1.2f),
            ShaderParamSpec("ESaturation", "Saturation", 0.0f, 2.0f, 1.0f),
            ShaderParamSpec("EVibrance", "Vibrance", -1.0f, 1.0f, 0.3f),
            ShaderParamSpec("ETemp", "Temp (K)", 2500.0f, 10000.0f, 6100.0f),
            ShaderParamSpec("ECurve", "Tonemap", 0.05f, 0.9f, 0.2f),
          ),
      ),
      // 10
      ShaderSpec(
        id = "color_override",
        displayName = "Color Override",
        category = ShaderCategory.GLOW_COLOR,
        assetFile = "shaders/color_override.frag",
        params =
          listOf(
            ShaderParamSpec("red", "Red", 0.0f, 2.0f, 1.2f),
            ShaderParamSpec("green", "Green", 0.0f, 2.0f, 0.5f),
            ShaderParamSpec("blue", "Blue", 0.0f, 2.0f, 0.5f),
          ),
      ),
      // 11
      ShaderSpec(
        id = "color_swap",
        displayName = "Color Swap HSV",
        category = ShaderCategory.GLOW_COLOR,
        assetFile = "shaders/color_swap.frag",
        params =
          listOf(
            ShaderParamSpec("hue", "Hue Shift", -1.0f, 1.0f, 0.25f),
            ShaderParamSpec("saturation", "Saturation", -1.0f, 1.0f, 0.0f),
            ShaderParamSpec("brightness", "Brightness", -0.8f, 1.5f, 0.0f),
            ShaderParamSpec("awesomeOutline", "Edge Outline", 0.0f, 1.0f, 0.0f, ParamType.BOOL),
          ),
      ),
      // 12
      ShaderSpec(
        id = "dirty_edge",
        displayName = "Dirty Edge",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/dirty_edge.frag",
        params =
          listOf(
            ShaderParamSpec("offsetScale", "Edge Spread", 0.001f, 0.08f, 0.015f),
            ShaderParamSpec("darken", "Darken", 0.1f, 0.99f, 0.92f),
          ),
      ),
      // 13
      ShaderSpec(
        id = "distortion",
        displayName = "Wave Distortion",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/distortion.frag",
        params = listOf(ShaderParamSpec("size", "Distort Size", 0.0f, 0.25f, 0.05f)),
      ),
      // 14
      ShaderSpec(
        id = "eye_fish",
        displayName = "Fisheye",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/eye_fish.frag",
        params = listOf(ShaderParamSpec("power", "Power", -1.0f, 1.5f, 0.45f)),
      ),
      // 15
      ShaderSpec(
        id = "frequency",
        displayName = "Frequency Bars",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/frequency.frag",
        params =
          listOf(
            ShaderParamSpec("fVBars", "Bar Count", 10.0f, 120.0f, 50.0f),
            ShaderParamSpec("fHSpacing", "Spacing", 1.0f, 2.0f, 1.5f),
            ShaderParamSpec("intensity", "Intensity", 0.0f, 1.0f, 1.0f),
          ),
      ),
      // 16
      ShaderSpec(
        id = "gaussian_blur",
        displayName = "Gaussian Blur",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/gaussian_blur.frag",
        params =
          listOf(
            ShaderParamSpec("Size", "Radius", 0.0f, 30.0f, 8.0f),
            ShaderParamSpec("Directions", "Directions", 6.0f, 24.0f, 16.0f),
            ShaderParamSpec("Quality", "Quality", 1.0f, 5.0f, 3.0f),
          ),
      ),
      // 17
      ShaderSpec(
        id = "glitch_crt",
        displayName = "CRT VHS Glitch",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/glitch_crt.frag",
        params =
          listOf(
            ShaderParamSpec("strength", "VHS Strength", 0.0f, 2.0f, 1.0f),
            ShaderParamSpec("vignetteAmt", "CRT Vignette", 0.0f, 5.0f, 3.0f),
          ),
      ),
      // 18
      ShaderSpec(
        id = "glitch_chromatic_2",
        displayName = "Glitch Chromatic 2",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/glitch_chromatic_2.frag",
        params = listOf(ShaderParamSpec("density", "Density", 0.0f, 0.15f, 0.03f)),
      ),
      // 19
      ShaderSpec(
        id = "glitched",
        displayName = "Glitch Slices",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/glitched.frag",
        params = listOf(ShaderParamSpec("AMT", "Glitch Amount", 0.0f, 1.0f, 0.35f)),
      ),
      // 20
      ShaderSpec(
        id = "godrays",
        displayName = "Godrays",
        category = ShaderCategory.GLOW_COLOR,
        assetFile = "shaders/godrays.frag",
        params =
          listOf(
            ShaderParamSpec("decay", "Decay", 0.8f, 0.99f, 0.95f),
            ShaderParamSpec("density", "Density", 0.1f, 2.0f, 0.9f),
            ShaderParamSpec("weigth", "Weight", 0.05f, 1.0f, 0.35f),
          ),
      ),
      // 21
      ShaderSpec(
        id = "mirror",
        displayName = "Mirror Tile",
        category = ShaderCategory.MOTION,
        assetFile = "shaders/mirror.frag",
        params =
          listOf(
            ShaderParamSpec("zoom", "Zoom", 0.3f, 3.0f, 1.5f),
            ShaderParamSpec("angle", "Angle", -180.0f, 180.0f, 0.0f),
            ShaderParamSpec("x", "Pan X", -1.0f, 1.0f, 0.0f),
            ShaderParamSpec("y", "Pan Y", -1.0f, 1.0f, 0.0f),
          ),
      ),
      // 22
      ShaderSpec(
        id = "mosaic",
        displayName = "Mosaic Pixelate",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/mosaic.frag",
        params = listOf(ShaderParamSpec("strength", "Block Size", 1.0f, 64.0f, 12.0f)),
      ),
      // 23
      ShaderSpec(
        id = "perlin_smoke",
        displayName = "Perlin Smoke",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/perlin_smoke.frag",
        params =
          listOf(
            ShaderParamSpec("waveStrength", "Wave", 0.0f, 0.08f, 0.015f),
            ShaderParamSpec("smokeStrength", "Smoke", 0.0f, 2.0f, 0.8f),
          ),
      ),
      // 24
      ShaderSpec(
        id = "pixel_glitch",
        displayName = "Pixel Glitch",
        category = ShaderCategory.GLITCH_CRT,
        assetFile = "shaders/pixel_glitch.frag",
        params =
          listOf(
            ShaderParamSpec("strength", "Intensity", 0.0f, 2.0f, 1.0f),
            ShaderParamSpec("stepVal", "Pixel Steps", 2.0f, 12.0f, 4.0f),
          ),
      ),
      // 25
      ShaderSpec(
        id = "rain",
        displayName = "Rain Drops",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/rain.frag",
        params =
          listOf(
            ShaderParamSpec("intensity", "Drop Density", 0.0f, 2.0f, 1.0f),
            ShaderParamSpec("refraction", "Refraction", 0.05f, 0.6f, 0.3f),
          ),
      ),
      // 26
      ShaderSpec(
        id = "vignette",
        displayName = "Vignette",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/vignette.frag",
        params =
          listOf(
            ShaderParamSpec("strength", "Strength", 1.0f, 40.0f, 15.0f),
            ShaderParamSpec("size", "Falloff", 0.05f, 1.5f, 0.25f),
            ShaderParamSpec("red", "Tint Red", 0.0f, 255.0f, 0.0f),
            ShaderParamSpec("green", "Tint Green", 0.0f, 255.0f, 0.0f),
            ShaderParamSpec("blue", "Tint Blue", 0.0f, 255.0f, 0.0f),
          ),
      ),
      // 27
      ShaderSpec(
        id = "water",
        displayName = "Water Ripple",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/water.frag",
        params = listOf(ShaderParamSpec("strength", "Strength", 0.0f, 20.0f, 5.0f)),
      ),
      // 28
      ShaderSpec(
        id = "wave_burst",
        displayName = "Wave Burst",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/wave_burst.frag",
        params = listOf(ShaderParamSpec("strength", "Strength", 0.0f, 20.0f, 8.0f)),
      ),
      // 29
      ShaderSpec(
        id = "zoom_blur",
        displayName = "Zoom Blur",
        category = ShaderCategory.BLUR_DISTORTION,
        assetFile = "shaders/zoom_blur.frag",
        params =
          listOf(
            ShaderParamSpec("posX", "Center X", 0.0f, 1.0f, 0.5f),
            ShaderParamSpec("posY", "Center Y", 0.0f, 1.0f, 0.5f),
            ShaderParamSpec("focusPower", "Focus Power", -30.0f, 60.0f, 18.0f),
          ),
      ),
      // +1 Built-in Motion Effect requested by user
      ShaderSpec(
        id = "shake",
        displayName = "Camera Shake",
        category = ShaderCategory.MOTION,
        assetFile = "shaders/shake.frag",
        params =
          listOf(
            ShaderParamSpec("intensity", "Intensity", 0.0f, 0.15f, 0.035f),
            ShaderParamSpec("speed", "Speed", 1.0f, 40.0f, 18.0f),
            ShaderParamSpec("rotIntensity", "Roll Angle", 0.0f, 15.0f, 2.5f),
            ShaderParamSpec("zoomScale", "Edge Zoom", 1.0f, 1.35f, 1.06f),
          ),
      ),
      // +2 Built-in Blood Dripping Effect (Red Rain variant)
      ShaderSpec(
        id = "blood_drip",
        displayName = "Blood Drip",
        category = ShaderCategory.ATMOSPHERE,
        assetFile = "shaders/blood_drip.frag",
        params =
          listOf(
            ShaderParamSpec("intensity", "Drop Density", 0.0f, 2.0f, 1.15f),
            ShaderParamSpec("refraction", "Refraction", 0.05f, 0.6f, 0.3f),
            ShaderParamSpec("crimson", "Red Depth", 0.3f, 1.6f, 1.05f),
          ),
      ),
    )

  private val byId = allShaders.associateBy { it.id }

  fun get(id: String): ShaderSpec = byId[id] ?: allShaders.first()
}
