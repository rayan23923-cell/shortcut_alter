package com.shortcutalter.core.engine

/** A user-facing error raised while validating or running a shortcut. */
class ShortcutException(message: String, cause: Throwable? = null) : Exception(message, cause)
