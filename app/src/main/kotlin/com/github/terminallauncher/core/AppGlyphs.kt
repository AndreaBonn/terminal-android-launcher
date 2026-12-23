package com.github.terminallauncher.core

/**
 * Icons drawn by the bundled subset of JetBrains Mono Nerd Font Mono (res/font/nerd_icons_subset.ttf), one Private
 * Use Area character each: one per app in the notification band (Q14), apps without an entry keep their two-letter
 * code, and the microphone of the voice button.
 */
object AppGlyphs {
    private const val WHATSAPP = '\uF232'
    private const val TELEGRAM = '\uF2C6'
    private const val SLACK = '\uF198'
    private const val GOOGLE = '\uF1A0'
    private const val MICROSOFT = '\uED04'
    private const val SMS = '\uEF68'

    /** Font Awesome `microphone` (solid), the idle label of the voice button. */
    const val MICROPHONE = '\uF130'

    private val BY_PACKAGE = mapOf(
        "com.whatsapp" to WHATSAPP, "com.whatsapp.w4b" to WHATSAPP,
        "org.telegram.messenger" to TELEGRAM, "org.telegram.messenger.web" to TELEGRAM,
        "com.Slack" to SLACK,
        "com.google.android.gm" to GOOGLE,
        "com.microsoft.office.outlook" to MICROSOFT,
        "com.google.android.apps.messaging" to SMS,
    )

    /** Every codepoint the subset font must contain. */
    val ALL: Set<Char> = BY_PACKAGE.values.toSet() + MICROPHONE

    fun of(packageName: String): Char? = BY_PACKAGE[packageName]

    /** True for the characters this table hands out: they are drawn with the icon font. */
    fun isGlyph(char: Char): Boolean = char in ALL
}
