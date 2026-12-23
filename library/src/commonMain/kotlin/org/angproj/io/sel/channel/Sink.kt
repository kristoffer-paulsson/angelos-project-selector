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
import org.angproj.io.sel.WriteStream
import org.angproj.io.sel.channel.Pipe.Mode
import org.angproj.io.sel.driver.Steward
import org.angproj.io.sel.driver.attend
import org.angproj.sec.util.Octet
import org.angproj.sec.util.TypeSize

public class Sink(
    key: ChannelSelectionKey<SegmentQueue<*>>,
    parent: Pipe,
    action: suspend Sink.(CoroutineScope) -> Unit
): Channel<Sink>(key, parent), WriteStream {

    override val steward: Steward<Sink> = attend(this) {
        prepareSegment<Unit>()
        this.action(it)
    }

    init {
        if(parent.mode == Mode.PUSH) prepareSegment<Unit>()
        _key.interestOps(SelectChannelOperation.OP_READ)
    }

    public fun notifyRead() {
        cleanupSegment<Unit>()
        segQueue.toggleMode()
        _key.readyOps(SelectChannelOperation.OP_READ)
    }

    private inline fun<reified R: Any> prepareSegment() {
        segment = segQueue.readySegment()
        segment.limitAt(segment.size)
    }

    private inline fun<reified R: Any> cleanupSegment() {
        if(segment.isNull()) return
        segment.limitAt(pos)
        resetPosition()
        segQueue.pushSegment()
        segment = nullSegment
    }

    private inline fun<reified R: Any> nextSegment(write: () -> Unit) {
        try {
            write()
        } catch (_: SegmentException) {
            cleanupSegment<Unit>()
            prepareSegment<Unit>()

            write()
        }
    }

    private inline fun<reified E: Number> splitOverSegment(size: Int, revOrder: Boolean, value: E, write: () -> Unit) {
        try {
            write()
        } catch (_: SegmentException) {
            when(revOrder) {
                false -> Octet.write(value.toLong(), this, pos, size) { _, v -> writeByte(v) }
                else -> Octet.writeRev(value.toLong(), this, pos, size) { _, v -> writeByte(v) }
            }
        }
    }

    override fun writeByte(value: Byte) {
        nextSegment<Unit> {
            segment.setByte(pos, value)
            pos++
        }
    }

    override fun writeShort(value: Short, revOrder: Boolean) {
        splitOverSegment(TypeSize.shortSize, revOrder, value) {
            segment.setShort(pos, value, revOrder)
            pos += TypeSize.shortSize
        }
    }

    override fun writeInt(value: Int, revOrder: Boolean) {
        splitOverSegment(TypeSize.intSize, revOrder, value) {
            segment.setInt(pos, value, revOrder)
            pos += TypeSize.intSize
        }
    }

    override fun writeLong(value: Long, revOrder: Boolean) {
        splitOverSegment(TypeSize.longSize, revOrder, value) {
            segment.setLong(pos, value, revOrder)
            pos += TypeSize.longSize
        }
    }

    override fun closeImpl() {
        _key.clearOps(SelectChannelOperation.OP_WRITE)
    }
}