package com.foleyit.itflow.ui.util

/**
 * Display helpers for user-entered names. The backend permits blank names (and, through Gson,
 * a null can slip into a non-null Kotlin property), so UI code must never assume a name has a
 * first character.
 */

/** Avatar initials: the first letters of the first two words of [name], or "?" when there are none. */
fun initialOf(name: String?): String {
    val words = name.orEmpty().split(Regex("\\s+")).filter { word -> word.any(Char::isLetterOrDigit) }
    val initials = words.take(2).map { it.first(Char::isLetterOrDigit).uppercaseChar() }.joinToString("")
    return initials.ifEmpty { name?.trim()?.take(1).orEmpty().ifEmpty { "?" } }
}

/** [name] when it has visible text, otherwise [fallback] (e.g. "Unnamed client"). */
fun nameOrFallback(name: String?, fallback: String): String =
    if (name.isNullOrBlank()) fallback else name
