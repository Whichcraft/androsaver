package com.androsaver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoQueueTest {
    @Test
    fun keepsTenPhotosAheadWhileAdvancingAndRevisitingHistory() {
        val queue = PhotoQueue<Int>()
        queue.updatePool((0..29).toList())
        assertEquals((0..9).toList(), queue.upcoming)
        assertEquals(0, queue.next())
        assertEquals((1..10).toList(), queue.upcoming)
        assertNull(queue.previous())

        for (i in 1..15) {
            assertEquals(i, queue.next())
            assertEquals((i + 1..i + 10).toList(), queue.upcoming)
        }
        assertEquals(14, queue.previous())
        assertEquals(13, queue.previous())
        assertEquals(14, queue.next())
        assertEquals(15, queue.next())
        assertEquals(16, queue.next())
        assertEquals((17..26).toList(), queue.upcoming)
    }

    @Test
    fun refreshPreservesHistoryAndReplacesFuturePool() {
        val queue = PhotoQueue<Int>()
        queue.updatePool(listOf(1, 2, 3))
        assertEquals(1, queue.next())
        assertEquals(2, queue.next())
        queue.updatePool(listOf(4, 5))
        assertEquals(1, queue.previous())
        assertEquals(2, queue.next())
        assertEquals(listOf(4, 5, 4, 5, 4, 5, 4, 5, 4, 5), queue.upcoming)
        assertEquals(4, queue.next())
        assertEquals(10, queue.upcoming.size)
    }

    @Test
    fun emptyPoolHasNoPhotos() {
        val queue = PhotoQueue<Int>()
        queue.updatePool(emptyList())
        assertNull(queue.next())
        assertNull(queue.previous())
        assertEquals(emptyList<Int>(), queue.upcoming)
    }
}
