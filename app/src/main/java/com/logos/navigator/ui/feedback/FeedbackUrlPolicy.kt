package com.logos.navigator.ui.feedback

import java.net.URI

/** The app only hands this fixed feedback page to the user's browser. */
internal object FeedbackUrlPolicy {
    const val ENTRY_URL = "https://logos-guide.ru/feedback"
    private const val ALLOWED_HOST = "logos-guide.ru"
    private const val ALLOWED_PATH = "/feedback"
    private const val HTTPS_PORT = 443

    fun allows(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.isAbsolute &&
            uri.scheme.equals("https", ignoreCase = true) &&
            uri.host?.equals(ALLOWED_HOST, ignoreCase = true) == true &&
            uri.rawUserInfo == null &&
            (uri.port == -1 || uri.port == HTTPS_PORT) &&
            uri.rawPath == ALLOWED_PATH &&
            uri.rawQuery == null &&
            uri.rawFragment == null
    }
}
