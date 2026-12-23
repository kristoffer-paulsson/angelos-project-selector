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
import org.angproj.sec.util.Octet
import org.angproj.sec.util.TypeSize

public class Source(
    key: ChannelSelectionKey<SegmentQueue<*>>,
    parent: Pipe,
    action: suspend Source.(CoroutineScope) -> Unit
): Channel<Source>(key, parent), ReadStream {

    private var _readableBytes: Int = 0
    public val bytesToRead: Int
        get() = _readableBytes - pos

    override val steward: Steward<Source> = attend(this) {
        prepareSegment<Unit>()
        this.action(it)
    }

    init {
        _key.interestOps(SelectChannelOperation.OP_WRITE)
    }

    public fun notifyWrite() {
        cleanupSegment<Unit>()
        segQueue.toggleMode()
        _key.readyOps(SelectChannelOperation.OP_WRITE)
    }

    private inline fun<reified R: Any> prepareSegment() {
        _readableBytes = segQueue.effectiveBytes
        segment = segQueue.popSegment()
    }

    private inline fun<reified R: Any> cleanupSegment() {
        if(segment.isNull()) return
        segment.limitAt(segment.size)
        resetPosition()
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

    private inline fun<reified R: Any> joinOverSegment(size: Int, revOrder: Boolean): Long {
        return when(revOrder) {
            false -> Octet.read(this, pos, size) { _ -> readByte() }
            else -> Octet.readRev(this, pos, size) { _ -> readByte() }
        }
    }

    override fun readByte(): Byte = nextSegment {
        segment.getByte(pos).also { pos++ }
    }

    override fun readShort(revOrder: Boolean): Short {
        try {
            return segment.getShort(pos, revOrder).also { pos += TypeSize.shortSize }
        } catch (_: SegmentException) {
            return joinOverSegment<Unit>(TypeSize.shortSize, revOrder).toShort()
        }
    }

    override fun readInt(revOrder: Boolean): Int {
        try {
            return segment.getInt(pos, revOrder).also { pos += TypeSize.intSize }
        } catch (_: SegmentException) {
            return joinOverSegment<Unit>(TypeSize.intSize, revOrder).toInt()
        }
    }

    override fun readLong(revOrder: Boolean): Long {
        try {
            return segment.getLong(pos, revOrder).also { pos += TypeSize.longSize }
        } catch (_: SegmentException) {
            return joinOverSegment<Unit>(TypeSize.longSize, revOrder)
        }
    }

    override fun closeImpl() {
        _key.clearOps(SelectChannelOperation.OP_READ)
    }
}