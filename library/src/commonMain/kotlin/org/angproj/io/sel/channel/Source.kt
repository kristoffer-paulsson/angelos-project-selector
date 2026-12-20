/**
 * Copyright (c) 2026 by Kristoffer Paulsson <kristoffer.paulsson@talenten.se>.
 *
 * This software is available under the terms of the MIT license. Parts are licensed
 * under different terms if stated. The legal terms are attached to the LICENSE file
 * and are made available on:
 *
 *      https://opensource.org/licenses/MIT
 *
 * SPDX-License-Identifier: MIT
 *
 * Contributors:
 *      Kristoffer Paulsson - initial implementation
 */
package org.angproj.io.sel.channel

import kotlinx.coroutines.CoroutineScope
import org.angproj.io.buf.seg.Segment.Companion.nullSegment
import org.angproj.io.buf.seg.SegmentException
import org.angproj.io.sel.ReadStream
import org.angproj.io.sel.driver.Steward
import org.angproj.io.sel.driver.attend
import org.angproj.sec.util.TypeSize

public class Source(
    key: ChannelSelectionKey<SegmentQueue<*>>,
    parent: Pipe,
    action: suspend Source.(CoroutineScope) -> Unit
): Channel<Source>(key, parent), ReadStream {

    override val steward: Steward<Source> = attend(this) {
        prepareSegment<Unit>()
        this.action(it)
    }

    init {
        _key.interestOps(SelectChannelOperation.OP_WRITE)
    }

    public fun notifyWrite() {
        cleanupSegment<Unit>()
        _key.readyOps(SelectChannelOperation.OP_WRITE)
    }

    private inline fun<reified R: Any> prepareSegment() {
        segment = segQueue.popSegment()
    }

    private inline fun<reified R: Any> cleanupSegment() {
        if(segment.isNull()) return
        segment.limitAt(segment.size)
        pos = 0
        segQueue.recycleSegment()
        segment = nullSegment
    }

    private inline fun<reified E: Number> nextSegment(read: () -> E): E {
        try {
            return read()
        } catch (_: SegmentException) {
            cleanupSegment<Unit>()
            prepareSegment<Unit>()

            return read()
        }
    }

    override fun readByte(): Byte = nextSegment {
        segment.getByte(pos).also { pos++ }
    }

    override fun readShort(revOrder: Boolean): Short = nextSegment {
        segment.getShort(pos, revOrder).also { pos += TypeSize.shortSize }
    }

    override fun readInt(revOrder: Boolean): Int = nextSegment {
        segment.getInt(pos, revOrder).also { pos += TypeSize.intSize }
    }

    override fun readLong(revOrder: Boolean): Long = nextSegment {
        segment.getLong(pos, revOrder).also { pos += TypeSize.longSize }
    }

    override fun closeImpl() {
        _key.clearOps(SelectChannelOperation.OP_READ)
    }
}