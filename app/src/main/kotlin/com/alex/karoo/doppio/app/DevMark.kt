package com.alex.karoo.doppio.app

/**
 * What Doppio DEV says about itself, so that nobody takes it for the Doppio beside it, or one build
 * of it for another (KE-213). Many branches build it, and only one of them is installed.
 *
 * [branch]: the branch it was built on, empty on none. [stamp]: its commit (`BUILD_STAMP`).
 */
data class DevMark(val branch: String, val stamp: String) {
    /**
     * In place of the version on Home, where there is room for a word: `DEV KE-213`, the ticket of
     * the branch. The branch itself where it names no ticket (`DEV main`), the commit on none.
     */
    val short: String
        get() {
            val from = TICKET.find(branch)?.value
                ?: branch.substringAfterLast('/').ifEmpty { stamp.substringBefore('-') }
            return "$DEV ${from.take(ROOM)}"
        }

    /** In place of the version in the footer of Settings: `DEV KE-213-dev 1a2b3c4-dirty`. */
    val long: String
        get() = listOf(DEV, branch.substringAfterLast('/'), stamp)
            .filter { it.isNotEmpty() }.joinToString(" ")

    companion object {
        const val DEV = "DEV"

        /** The letters after `DEV` that Home has room for. */
        private const val ROOM = 8

        private val TICKET = Regex("KE-\\d+")

        /**
         * Whether the screens show it. A debug tool takes it away while it compares them with the
         * recorded ones, which name the version there (`ScreenCheck`).
         */
        @Volatile
        var shown: Boolean = true

        /** The mark of this build. `null`: it is not Doppio DEV, or the mark is not [shown]. */
        val ofThisBuild: DevMark?
            get() = DevMark(BuildConfig.BUILD_BRANCH, BuildConfig.BUILD_STAMP)
                .takeIf { BuildConfig.DEV && shown }
    }
}
