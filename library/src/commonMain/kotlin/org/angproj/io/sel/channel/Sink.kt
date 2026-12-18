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
import org.angproj.io.buf.seg.SegmentException
import org.angproj.io.sel.WriteStream
import org.angproj.sec.util.TypeSize

public class Sink(
    key: ChannelSelectionKey<SegmentQueue<*>>,
    action: suspend CoroutineScope.() -> Unit
): Channel(key, action), WriteStream {
    public fun notifyRead() {
        _key.readyOps(SelectChannelOperation.OP_READ)
    }

    private inline fun<reified R: Any> nextSegment(write: () -> Unit) {
        try {
            write()
        } catch (_: SegmentException) {
            segment.limitAt(pos)
            pos = 0
            with(segQueue) {
                pushSegment()
                segment = readySegment()
            }
            segment.limitAt(segment.size)

            write()
        }
    }

    override fun writeByte(value: Byte) {
        nextSegment<Unit> {
            segment.setByte(pos++, value)
        }
    }

    override fun writeShort(value: Short, revOrder: Boolean) {
        nextSegment<Unit> {
            segment.setShort(pos, value, revOrder)
            pos += TypeSize.shortSize
        }
    }

    override fun writeInt(value: Int, revOrder: Boolean) {
        nextSegment<Unit> {
            segment.setInt(pos, value, revOrder)
            pos += TypeSize.intSize
        }
    }

    override fun writeLong(value: Long, revOrder: Boolean) {
        nextSegment<Unit> {
            segment.setLong(pos, value, revOrder)
            pos += TypeSize.longSize
        }
    }
}