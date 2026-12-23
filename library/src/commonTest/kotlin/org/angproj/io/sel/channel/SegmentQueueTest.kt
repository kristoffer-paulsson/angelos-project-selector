package org.angproj.io.sel.channel

import org.angproj.io.buf.mem.Default
import org.angproj.sec.util.TypeSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertSame
import kotlin.test.assertFailsWith

class SegmentQueueTest {
    @Test
    fun testInitialize() {
        val segmentQueue = SegmentQueue(Default)

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
        assertTrue(segmentQueue.current.isNull())
    }

    @Test
    fun testToggleMode() {
        val segmentQueue = SegmentQueue(Default)

        segmentQueue.toggleMode()

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
    }

    @Test
    fun testToggleModeWhenBusy() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment()

        assertFailsWith<IllegalStateException> { segmentQueue.toggleMode() }
    }

    @Test
    fun testReadySegment() {
        val segmentQueue = SegmentQueue(Default)

        val segment = segmentQueue.readySegment()

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(4096, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
        assertSame(segmentQueue.current, segment)
        assertTrue(!segmentQueue.current.isNull())
    }

    @Test
    fun testReadySegmentWrongMode() {
        val segmentQueue = SegmentQueue(Default)

        segmentQueue.toggleMode()

        assertFailsWith<IllegalStateException> { segmentQueue.readySegment() }
    }

    @Test
    fun testReadySegmentWhenBusy() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment()

        assertFailsWith<IllegalStateException> { segmentQueue.readySegment() }

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(4096, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
    }

    @Test
    fun testPushSegmentWhenEmpty() {
        val segmentQueue = SegmentQueue(Default)

        assertFailsWith<IllegalStateException> { segmentQueue.pushSegment() }

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
    }

    @Test
    fun testPushSegment() {
        val segmentQueue = SegmentQueue(Default)
        val segment = segmentQueue.readySegment()

        segment.setLong(0, 0x7F70605040302010, false)
        segment.limitAt(TypeSize.longSize)
        segmentQueue.pushSegment()

        assertEquals(1, segmentQueue.queueSize)
        assertEquals(4096, segmentQueue.bytesAllocated)
        assertEquals(TypeSize.longSize, segmentQueue.effectiveBytes)
        assertTrue(segmentQueue.current.isNull())
    }

    @Test
    fun testPushSegmentWrongMode() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment()
        segmentQueue.pushSegment()
        segmentQueue.toggleMode()
        segmentQueue.popSegment()

        assertFailsWith<IllegalStateException> { segmentQueue.pushSegment() }

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(4096, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
        assertTrue(!segmentQueue.current.isNull())
    }

    @Test
    fun testPopSegmentWhenBusy() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment()

        assertFailsWith<IllegalStateException> { segmentQueue.popSegment() }

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(4096, segmentQueue.bytesAllocated)
        assertTrue(!segmentQueue.current.isNull())
    }

    @Test
    fun testPopSegment() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.toggleMode()

        assertFailsWith<NoSuchElementException> { segmentQueue.popSegment() }

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertTrue(segmentQueue.current.isNull())
    }

    @Test
    fun testPopSegmentWithQueueWrongMode() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment().apply {
            setLong(0, 0x7F70605040302010, false)
            limitAt(TypeSize.longSize)
        }
        segmentQueue.pushSegment()

        assertFailsWith<IllegalStateException> { segmentQueue.popSegment() }

        assertEquals(1, segmentQueue.queueSize)
        assertEquals(4096, segmentQueue.bytesAllocated)
        assertEquals(TypeSize.longSize, segmentQueue.effectiveBytes)
        assertTrue(segmentQueue.current.isNull())
    }

    @Test
    fun testPopSegmentWithQueue() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment().apply {
            setLong(0, 0x7F70605040302010, false)
            limitAt(TypeSize.longSize)
        }
        segmentQueue.pushSegment()
        segmentQueue.toggleMode()

        val segment = segmentQueue.popSegment()

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(4096, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
        assertSame(segmentQueue.current, segment)
    }

    @Test
    fun testRecycleSegmentWhenEmpty() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.toggleMode()

        assertFailsWith<IllegalStateException> { segmentQueue.recycleSegment() }

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
    }

    @Test
    fun testRecycleSegment() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment().apply {
            setLong(0, 0x7F70605040302010, false)
            limitAt(TypeSize.longSize)
        }
        segmentQueue.pushSegment()
        segmentQueue.toggleMode()
        segmentQueue.popSegment()

        segmentQueue.recycleSegment()

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
        assertTrue(segmentQueue.current.isNull())
    }

    @Test
    fun testRecycleSegmentWrongMode() {
        val segmentQueue = SegmentQueue(Default)

        assertFailsWith<IllegalStateException> { segmentQueue.recycleSegment() }

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
        assertTrue(segmentQueue.current.isNull())
    }

    @Test
    fun testClose() {
        val segmentQueue = SegmentQueue(Default)
        segmentQueue.readySegment().apply {
            setLong(0, 0x7F70605040302010, false)
            limitAt(TypeSize.longSize)
        }
        segmentQueue.pushSegment()
        segmentQueue.readySegment()

        segmentQueue.close()

        assertEquals(0, segmentQueue.queueSize)
        assertEquals(0, segmentQueue.bytesAllocated)
        assertEquals(0, segmentQueue.effectiveBytes)
        assertTrue(segmentQueue.current.isNull())
        assertFailsWith<IllegalStateException> { segmentQueue.readySegment() }
    }
}