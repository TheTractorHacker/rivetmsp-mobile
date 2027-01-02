package com.foleyit.itflow.ui.util

/** Quotes often have no subject; the number still identifies them. */
fun quoteTitle(subject: String?, number: String?): String =
    subject?.takeIf { it.isNotBlank() } ?: number?.takeIf { it.isNotBlank() }?.let { "Quote #$it" } ?: "Quote"

/** The heading of a quote or invoice line. The server may send a name, a description, both or neither. */
fun lineTitle(name: String?, description: String?): String =
    name?.takeIf { it.isNotBlank() } ?: description?.takeIf { it.isNotBlank() } ?: "Item"

fun joinPresent(vararg parts: String?): String = parts.filterNot { it.isNullOrBlank() }.joinToString(" · ")
