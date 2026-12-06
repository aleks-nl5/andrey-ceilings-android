package com.andreyceilings.shared.objects

import kotlin.test.Test
import kotlin.test.assertEquals

class CardSwipeDirectionLockTest {
    @Test fun smallMovementsDoNotCaptureGesture() {
        val lock = CardSwipeDirectionLock(10f)
        assertEquals(CardSwipeDirection.PENDING, lock.addDelta(4f, 3f))
        assertEquals(CardSwipeDirection.PENDING, lock.addDelta(4f, -2f))
        assertEquals(0f, lock.horizontalOverSlop)
        assertEquals(CardSwipeDirection.HORIZONTAL, lock.addDelta(5f, 1f))
        assertEquals(3f, lock.horizontalOverSlop)
    }

    @Test fun deliberateLeftAndRightSwipesUseOnlyDistanceBeyondSlop() {
        for (sign in listOf(-1f, 1f)) {
            val lock = CardSwipeDirectionLock(10f)
            assertEquals(CardSwipeDirection.HORIZONTAL, lock.addDelta(sign * 20f, 8f))
            assertEquals(sign * 10f, lock.horizontalOverSlop)
            assertEquals(CardSwipeDirection.HORIZONTAL, lock.addDelta(0f, 50f))
        }
    }

    @Test fun verticalScrollCannotTurnIntoCardSwipe() {
        for (sign in listOf(-1f, 1f)) {
            val lock = CardSwipeDirectionLock(10f)
            assertEquals(CardSwipeDirection.VERTICAL, lock.addDelta(6f, sign * 11f))
            assertEquals(CardSwipeDirection.VERTICAL, lock.addDelta(100f, 0f))
            assertEquals(0f, lock.horizontalOverSlop)
        }
    }

    @Test fun ambiguousHorizontalThresholdCrossingBelongsToScroll() {
        val lock = CardSwipeDirectionLock(10f)
        assertEquals(CardSwipeDirection.VERTICAL, lock.addDelta(11f, 7f))
        assertEquals(CardSwipeDirection.VERTICAL, lock.addDelta(20f, -7f))
        assertEquals(0f, lock.horizontalOverSlop)
    }

    @Test fun ratioBoundaryAdmitsOnlyClearlyHorizontalGesture() {
        assertEquals(CardSwipeDirection.HORIZONTAL, CardSwipeDirectionLock(10f).addDelta(17f, 10f))
        assertEquals(CardSwipeDirection.VERTICAL, CardSwipeDirectionLock(10f).addDelta(16.9f, 10f))
    }

    @Test fun platformSlopIsNotHardcoded() {
        val lock = CardSwipeDirectionLock(24f)
        assertEquals(CardSwipeDirection.PENDING, lock.addDelta(20f, 0f))
        assertEquals(CardSwipeDirection.HORIZONTAL, lock.addDelta(5f, 0f))
        assertEquals(1f, lock.horizontalOverSlop)
    }
}
