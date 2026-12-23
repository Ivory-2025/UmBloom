package com.umbloom.app.data.remote

/**
 * Text that is safe to show for this error. Supabase puts the request address and headers, including
 * the user's login token, on the lines after the first one, so those lines must never reach the screen.
 */
fun Throwable?.userMessage(fallback: String): String = this?.message.asUserMessage(fallback)

/** The same rule for an error text that has already been read from the error. */
fun String?.asUserMessage(fallback: String): String {
    val firstLine = this?.lineSequence()?.firstOrNull()?.trim().orEmpty()
    return if (firstLine.isEmpty() || "://" in firstLine) fallback else firstLine
}
