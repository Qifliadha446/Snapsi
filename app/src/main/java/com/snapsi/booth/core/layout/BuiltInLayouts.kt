package com.snapsi.booth.core.layout

/**
 * Bundled layouts (D40). The thermal 3-shot strip is the F09-layout-format example and the default for new
 * events, because the Stage 1 printer is an 80 mm thermal printer.
 */
object BuiltInLayouts {
    const val THERMAL_STRIP_ID = "0c7e3a9d-58b1-4f62-a1d4-93e2b6c8f701"
    const val THERMAL_SINGLE_ID = "5b2f8e41-7c3a-4d19-9e60-1a8b4c2d7e93"
    const val THERMAL_FOUR_ID = "9e4a1c27-3b5d-4f8e-a062-7d1c9b3e5f48"

    val THERMAL_STRIP = """
    {
      "format": "boothlayout",
      "formatVersion": 1,
      "id": "$THERMAL_STRIP_ID",
      "name": "Thermal strip, 3 shots",
      "canvas": { "width": 576, "height": 1960, "dpi": 203, "background": "#FFFFFF" },
      "print": { "media": "80mm" },
      "tags": ["thermal", "strip"],
      "layers": [
        { "id": "title", "type": "field", "x": 16, "y": 16, "w": 544, "h": 72, "z": 1,
          "source": "eventName", "font": { "family": "sans-serif", "size": 44, "weight": 700 }, "color": "#000000" },
        { "id": "s1", "type": "photo", "x": 16, "y": 104,  "w": 544, "h": 408, "z": 1, "shot": 1 },
        { "id": "s2", "type": "photo", "x": 16, "y": 528,  "w": 544, "h": 408, "z": 1, "shot": 2 },
        { "id": "s3", "type": "photo", "x": 16, "y": 952,  "w": 544, "h": 408, "z": 1, "shot": 3 },
        { "id": "rule", "type": "shape", "x": 16, "y": 1384, "w": 544, "h": 4, "z": 1, "fill": "#000000" },
        { "id": "qr", "type": "qr", "x": 168, "y": 1412, "w": 240, "h": 240, "z": 1,
          "content": "offlineLink", "errorCorrection": "M", "quietZone": 4 },
        { "id": "hint", "type": "text", "x": 16, "y": 1668, "w": 544, "h": 56, "z": 1,
          "text": "Scan to download your photos", "font": { "family": "sans-serif", "size": 28 }, "color": "#000000" },
        { "id": "date", "type": "field", "x": 16, "y": 1740, "w": 544, "h": 48, "z": 1,
          "source": "datetime", "format": "dd/MM/yyyy HH:mm", "font": { "family": "sans-serif", "size": 26 }, "color": "#000000" },
        { "id": "couple", "type": "field", "x": 16, "y": 1796, "w": 544, "h": 52, "z": 1,
          "source": "coupleNames", "font": { "family": "sans-serif", "size": 32, "weight": 700 }, "color": "#000000" },
        { "id": "hashtag", "type": "field", "x": 16, "y": 1852, "w": 544, "h": 44, "z": 1,
          "source": "hashtag", "font": { "family": "sans-serif", "size": 26 }, "color": "#000000" },
        { "id": "custom", "type": "field", "x": 16, "y": 1900, "w": 544, "h": 44, "z": 1,
          "source": "customText", "font": { "family": "sans-serif", "size": 24 }, "color": "#000000" }
      ]
    }
    """.trimIndent()

    val THERMAL_SINGLE = """
    {
      "format": "boothlayout",
      "formatVersion": 1,
      "id": "$THERMAL_SINGLE_ID",
      "name": "Thermal, 1 photo",
      "canvas": { "width": 576, "height": 1040, "dpi": 203, "background": "#FFFFFF" },
      "print": { "media": "80mm" },
      "tags": ["thermal", "single"],
      "layers": [
        { "id": "title", "type": "field", "x": 16, "y": 16, "w": 544, "h": 64, "z": 1,
          "source": "eventName", "font": { "family": "sans-serif", "size": 40, "weight": 700 }, "color": "#000000" },
        { "id": "s1", "type": "photo", "x": 16, "y": 96, "w": 544, "h": 544, "z": 1, "shot": 1 },
        { "id": "qr", "type": "qr", "x": 188, "y": 664, "w": 200, "h": 200, "z": 1,
          "content": "offlineLink", "errorCorrection": "M", "quietZone": 4 },
        { "id": "hint", "type": "text", "x": 16, "y": 876, "w": 544, "h": 48, "z": 1,
          "text": "Scan to download your photo", "font": { "family": "sans-serif", "size": 26 }, "color": "#000000" },
        { "id": "date", "type": "field", "x": 16, "y": 936, "w": 544, "h": 44, "z": 1,
          "source": "datetime", "format": "dd/MM/yyyy HH:mm", "font": { "family": "sans-serif", "size": 24 }, "color": "#000000" }
      ]
    }
    """.trimIndent()

    val THERMAL_FOUR = """
    {
      "format": "boothlayout",
      "formatVersion": 1,
      "id": "$THERMAL_FOUR_ID",
      "name": "Thermal grid, 4 shots",
      "canvas": { "width": 576, "height": 1000, "dpi": 203, "background": "#FFFFFF" },
      "print": { "media": "80mm" },
      "tags": ["thermal", "grid"],
      "layers": [
        { "id": "title", "type": "field", "x": 16, "y": 16, "w": 544, "h": 64, "z": 1,
          "source": "eventName", "font": { "family": "sans-serif", "size": 40, "weight": 700 }, "color": "#000000" },
        { "id": "s1", "type": "photo", "x": 16,  "y": 96,  "w": 264, "h": 352, "z": 1, "shot": 1 },
        { "id": "s2", "type": "photo", "x": 296, "y": 96,  "w": 264, "h": 352, "z": 1, "shot": 2 },
        { "id": "s3", "type": "photo", "x": 16,  "y": 464, "w": 264, "h": 352, "z": 1, "shot": 3 },
        { "id": "s4", "type": "photo", "x": 296, "y": 464, "w": 264, "h": 352, "z": 1, "shot": 4 },
        { "id": "date", "type": "field", "x": 16, "y": 836, "w": 360, "h": 48, "z": 1, "align": "left",
          "source": "datetime", "format": "dd/MM/yyyy HH:mm", "font": { "family": "sans-serif", "size": 24 }, "color": "#000000" },
        { "id": "qr", "type": "qr", "x": 400, "y": 832, "w": 160, "h": 160, "z": 1,
          "content": "offlineLink", "errorCorrection": "M", "quietZone": 4 }
      ]
    }
    """.trimIndent()

    val ALL: List<Pair<String, String>> = listOf(
        THERMAL_STRIP_ID to THERMAL_STRIP,
        THERMAL_SINGLE_ID to THERMAL_SINGLE,
        THERMAL_FOUR_ID to THERMAL_FOUR,
    )

    const val DEFAULT_ID = THERMAL_STRIP_ID
}
