package org.gkt.jazzscales

/** The in-app appearance choice; [System] follows the device setting. */
enum class ThemeMode(val label: String) {
    System("System"), Light("Light"), Dark("Dark");

    fun isDark(systemDark: Boolean) = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        fun fromName(name: String?) = entries.firstOrNull { it.name == name } ?: System
    }
}
