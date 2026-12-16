package com.dorfik.ansettings

enum class RowShape { GROUPED, SEPARATE, PILL }
enum class IconStyle { CIRCLE, SQUIRCLE, PLAIN }

/**
 * How the lists look. The three presets only imitate the general feel of the custom ROM settings apps
 * (grouped rounded sections, separate big cards, pill rows); no code or assets of those apps are used.
 */
enum class StyleId(val uk: String, val en: String, val shape: RowShape, val icon: IconStyle, val centerTitle: Boolean, val grid: Boolean, val deviceCard: Boolean) {
    LINEAGE("LineageOS", "LineageOS", RowShape.GROUPED, IconStyle.CIRCLE, false, false, false),
    EVOLUTION("Evolution X", "Evolution X", RowShape.SEPARATE, IconStyle.SQUIRCLE, false, true, true),
    INFINITY("Project Infinity X", "Project Infinity X", RowShape.PILL, IconStyle.PLAIN, true, false, false);

    val label get() = en
}
