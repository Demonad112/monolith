package io.demonad.monolith

/**
 * MONOLITH's own network endpoints and links. Upstream files reference these constants instead of
 * hardcoding `ryanbr/noop`, so an upstream sync conflicts on one line per call site, not on URLs.
 */
object MonolithLinks {
    const val REPO_SLUG = "Demonad112/monolith"
    const val PROJECT_HOME = "https://github.com/$REPO_SLUG"
    const val PROJECT_HOME_DISPLAY = "github.com/$REPO_SLUG"
    const val RELEASES_LATEST_API = "https://api.github.com/repos/$REPO_SLUG/releases/latest"

    /** Upstream NOOP, credited per PolyForm Noncommercial 1.0.0 (see NOTICE). */
    const val UPSTREAM_HOME = "https://github.com/ryanbr/noop"
}
