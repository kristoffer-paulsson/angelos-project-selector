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

    suspend fun pipeEnv(
        env: suspend Pipe.() -> Unit,
    ) {
        val pipe = Mocks.mockSelectorProvider().openPipe(Default)
        pipe.env()
        pipe.close()
    }

    @Test
    fun testPipe() = runTest {
        val pipe = Mocks.mockSelectorProvider().openPipe(Default)

        pipe.close()

        assertFalse { pipe.isOpen }
    }

    @Test
    fun testNonInitSink() = runTest {
        pipeEnv {
            assertFailsWith<IllegalStateException> {
                sinkChannel()
            }
        }
    }

    @Test
    fun testInitSink() = runTest {
        pipeEnv {
            val sink = sinkChannel { }

            assertNotNull(sink)
            assertSame(sink, sinkChannel())
        }
    }

    @Test
    fun testNonInitSource() = runTest {
        pipeEnv {
            assertFailsWith<IllegalStateException> {
                sourceChannel()
            }
        }
    }

    @Test
    fun testInitSource() = runTest {
        pipeEnv {
            val source = sourceChannel { }

            assertNotNull(source)
            assertSame(source, sourceChannel())
        }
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
                    assertEquals(4097, bytesToRead)
                    assertEquals(0x7F, readByte())
                    (0 until testSeg.limit step size).forEach {
                        sourceAssert(this, testSeg, it)
                    }
                    assertEquals(0, bytesToRead)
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

        breakSegmentDataShuffle(
            TypeSize.longSize,
            { s, seg, idx -> s.writeLong(seg.getLong(idx, true), true) },
            { s, seg, idx -> assertEquals(seg.getLong(idx, true), s.readLong(true)) }
        )
    }

    @Test
    fun testPipeInt() = runTest {
        breakSegmentDataShuffle(
            TypeSize.intSize,
            { s, seg, idx -> s.writeInt(seg.getInt(idx, false), false) },
            { s, seg, idx -> assertEquals(seg.getInt(idx, false), s.readInt(false)) }
        )

        breakSegmentDataShuffle(
            TypeSize.intSize,
            { s, seg, idx -> s.writeInt(seg.getInt(idx, true), true) },
            { s, seg, idx -> assertEquals(seg.getInt(idx, true), s.readInt(true)) }
        )
    }

    @Test
    fun testPipeShort() = runTest {
        breakSegmentDataShuffle(
            TypeSize.shortSize,
            { s, seg, idx -> s.writeShort(seg.getShort(idx, false), false) },
            { s, seg, idx -> assertEquals(seg.getShort(idx, false), s.readShort(false)) }
        )

        breakSegmentDataShuffle(
            TypeSize.shortSize,
            { s, seg, idx -> s.writeShort(seg.getShort(idx, true), true) },
            { s, seg, idx -> assertEquals(seg.getShort(idx, true), s.readShort(true)) }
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
}