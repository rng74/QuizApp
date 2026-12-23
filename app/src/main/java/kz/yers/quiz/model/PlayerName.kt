package kz.yers.quiz.model

const val DEFAULT_PLAYER_NAME = "Игрок"

/** Must match the name limit in firestore.rules. */
const val MAX_PLAYER_NAME_LENGTH = 24

/** Cleans a typed name for storage and the public boards; null when nothing usable is left. */
fun cleanPlayerName(raw: String): String? =
    raw
        .filterNot { it.isISOControl() || it.category == CharCategory.FORMAT }
        .trim()
        .replace(Regex("\\s+"), " ")
        .take(MAX_PLAYER_NAME_LENGTH)
        // take() counts UTF-16 units and may cut an emoji in half.
        .let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
        .trim()
        .ifEmpty { null }
