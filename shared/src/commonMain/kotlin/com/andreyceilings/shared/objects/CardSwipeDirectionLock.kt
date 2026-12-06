package com.andreyceilings.shared.objects

import kotlin.math.abs
import kotlin.math.sign

internal enum class CardSwipeDirection { PENDING, HORIZONTAL, VERTICAL }

/**
 * Classify once using displacement from down and the platform touch slop.
 * Ambiguous threshold crossings belong to scrolling, not to the card.
 */
internal class CardSwipeDirectionLock(private val touchSlop: Float) {
    private var x = 0f
    private var y = 0f
    var direction = CardSwipeDirection.PENDING
        private set

    val horizontalOverSlop: Float
        get() = if (direction == CardSwipeDirection.HORIZONTAL) {
            (abs(x) - touchSlop).coerceAtLeast(0f) * x.sign
        } else 0f

    fun addDelta(dx: Float, dy: Float): CardSwipeDirection {
        if (direction != CardSwipeDirection.PENDING) return direction
        x += dx
        y += dy
        val horizontal = abs(x)
        val vertical = abs(y)
        direction = when {
            horizontal >= touchSlop && horizontal >= 1.7f * vertical && horizontal > 0f ->
                CardSwipeDirection.HORIZONTAL
            vertical >= touchSlop || horizontal >= touchSlop ->
                CardSwipeDirection.VERTICAL
            else -> CardSwipeDirection.PENDING
        }
        return direction
    }
}
