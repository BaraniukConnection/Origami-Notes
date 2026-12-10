package com.origaminotes.core.model

/**
 * Which ground the dark theme stands on (B38). The accent stays Oxygen green in every one; only
 * the grounds and the text change.
 */
enum class DarkStyle(val label: String) {
    /** The design system's own dark: green-black grounds. */
    GREEN("Green"),

    /** Neutral greys with no green in them. */
    BLACK("Black"),

    /** A pure black ground, for OLED screens: those pixels stay off. */
    AMOLED("AMOLED");

    companion object {
        val DEFAULT = GREEN

        /** Tolerates unknown/absent stored values so a renamed entry can't crash startup. */
        fun fromName(name: String?): DarkStyle = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
