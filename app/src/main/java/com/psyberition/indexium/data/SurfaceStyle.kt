package com.psyberition.indexium.data

enum class SurfaceStyle(val label: String, val description: String) {
    Amoled("Amoled", "Solid black"),
    Dark("Dark", "Translucent black"),
    Transparent("Transparent", "No fill, faint outline"),
    Light("Light", "Translucent white"),
    Flashbang("Flashbang", "Solid white"),
    ;

    /** True when text and icons on the surface are dark. */
    val isLight: Boolean get() = this == Light || this == Flashbang

    companion object {
        val Default = Dark
        fun fromName(name: String?): SurfaceStyle = entries.firstOrNull { it.name == name } ?: Default
    }
}
