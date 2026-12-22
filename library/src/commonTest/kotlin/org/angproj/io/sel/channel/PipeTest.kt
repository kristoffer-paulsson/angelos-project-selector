package org.angproj.io.sel.channel

import kotlinx.coroutines.test.runTest
import org.angproj.io.buf.mem.Default
import org.angproj.io.buf.seg.Segment
import org.angproj.io.sel.Mocks
import org.angproj.io.sel.Sampler
import org.angproj.io.sel.Stubs
import org.angproj.sec.util.TypeSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertSame


class PipeTest {

    @Test
    fun testPipe() = runTest {
        val pipe = Mocks.mockSelectorProvider().openPipe(Default)

        assertFailsWith<IllegalStateException> {
            pipe.sinkChannel()
        }

        assertFailsWith<IllegalStateException> {
            pipe.sourceChannel()
        }

        val sink = pipe.sinkChannel { }
        assertNotNull(sink)

        val source = pipe.sourceChannel { }
        assertNotNull(source)

        assertSame(sink, pipe.sinkChannel())
        assertSame(source, pipe.sourceChannel())

        assertTrue { pipe.isOpen }

        pipe.close()

        assertFalse { pipe.isOpen }
    }

    suspend fun breakSegmentDataShuffle(
        size: Int,
        sinkWrite: (Sink, Segment<*>, Int) -> Unit,
        sourceAssert: (Source, Segment<*>, Int) -> Unit
    ) {
        Stubs.stubCoroSelectorLoopUntilZeroKeys(Mocks.mockSelectorProvider()) { sp, _ ->
            val testSeg = Sampler.healthySample()
            with(sp.openPipe(Default)) {
                val sink = sinkChannel { }
                sourceChannel {
                    assertEquals(0x7F, readByte())
                    (0 until testSeg.limit step size).forEach {
                        sourceAssert(this, testSeg, it)
                    }
                    close()
                }

                with(sink) {
                    writeByte(0x7F)
                    (0 until testSeg.limit step size).forEach {
                        sinkWrite(this, testSeg, it)
                    }
                    notifyRead()
                }
            }
        }
    }

    @Test
    fun testNotifyReadWrite() = runTest {
        var sinkNotified = false
        var sourceNotified = false
        Stubs.stubCoroSelectorLoopUntilZeroKeys(Mocks.mockSelectorProvider()) { sp, _ ->
            with(sp.openPipe(Default)) {
                sinkChannel {
                    sinkNotified = true
                    close()
                }
                sourceChannel {
                    sourceNotified = true
                    notifyWrite()
                }

                sinkChannel().notifyRead()
            }
        }
        assertTrue { sinkNotified }
        assertTrue { sourceNotified }
    }

    @Test
    fun testNotifyWriteRead() = runTest {
        var sinkNotified = false
        var sourceNotified = false
        Stubs.stubCoroSelectorLoopUntilZeroKeys(Mocks.mockSelectorProvider()) { sp, _ ->
            with(sp.openPipe(Default, Pipe.Mode.PULL)) {
                sinkChannel {
                    sinkNotified = true
                    notifyRead()
                }
                sourceChannel {
                    sourceNotified = true
                    close()
                }

                sourceChannel().notifyWrite()
            }
        }
        assertTrue { sinkNotified }
        assertTrue { sourceNotified }
    }

    @Test
    fun testPipeLong() = runTest {
        breakSegmentDataShuffle(
            TypeSize.longSize,
            { s, seg, idx -> s.writeLong(seg.getLong(idx, false), false) },
            { s, seg, idx -> assertEquals(seg.getLong(idx, false), s.readLong(false)) }
        )
    }

    @Test
    fun testPipeInt() = runTest {
        breakSegmentDataShuffle(
            TypeSize.intSize,
            { s, seg, idx -> s.writeInt(seg.getInt(idx, false), false) },
            { s, seg, idx -> assertEquals(seg.getInt(idx, false), s.readInt(false)) }
        )
    }

    @Test
    fun testPipeShort() = runTest {
        breakSegmentDataShuffle(
            TypeSize.shortSize,
            { s, seg, idx -> s.writeShort(seg.getShort(idx, false), false) },
            { s, seg, idx -> assertEquals(seg.getShort(idx, false), s.readShort(false)) }
        )
    }

    @Test
    fun testPipeByte() = runTest {
        breakSegmentDataShuffle(
            TypeSize.byteSize,
            { s, seg, idx -> s.writeByte(seg.getByte(idx)) },
            { s, seg, idx -> assertEquals(seg.getByte(idx), s.readByte()) }
        )
    }

    @Test
    fun testFixNTrix() = runTest {
        println(Default.totalSize)
        println(Default.segmentSize)
    }
}