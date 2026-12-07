package io.demonad.monolith

/**
 * MONOLITH ships English only: `resourceConfigurations += "en"` strips upstream's eight other locales
 * from the APK, because they would show NOOP's old vocabulary. Upstream's in-app language picker is
 * hidden behind this flag so it can't offer languages that would render in English anyway. Flip both
 * this and the Gradle filter to bring the locales back.
 */
object MonolithLocale {
    const val LANGUAGE_PICKER = false
}
