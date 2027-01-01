package com.familycall.launcher.domain

object PhoneNumbers {
    /** Keeps only characters a phone can dial. Returns null if nothing useful is left. */
    fun clean(raw: String): String? {
        val kept = raw.filterIndexed { i, c -> c in '0'..'9' || c == '*' || c == '#' || (c == '+' && raw.take(i).none { it in '0'..'9' || it == '+' }) }
        return kept.takeIf { number -> number.any { it in '0'..'9' } }
    }
}

object GridRules {
    /** One child fills the width, otherwise two big tiles per row, or three on tablets. */
    fun columns(childCount: Int, widthDp: Int): Int = when {
        childCount <= 1 -> 1
        widthDp >= 600 && childCount >= 3 -> 3
        else -> 2
    }
}
