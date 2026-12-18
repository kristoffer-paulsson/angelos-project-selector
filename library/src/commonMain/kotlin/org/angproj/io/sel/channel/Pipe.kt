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
import org.angproj.io.buf.mem.MemoryManager
import org.angproj.io.buf.seg.Segment
import org.angproj.io.buf.util.UtilityAware
import org.angproj.io.sel.AbstractSelector
import org.angproj.io.sel.Closeable
import org.angproj.io.sel.driver.Driver
import org.angproj.io.sel.driver.Steward

public class Pipe(selector: AbstractSelector = Driver.openSelector()): SelectableChannel<SegmentQueue<*>>(selector) {

    override suspend fun openImpl(attachment: SegmentQueue<*>): ChannelSelectionKey<SegmentQueue<*>> {
        return selector.register(this, SelectChannelOperation.OP_WRITE, attachment = attachment) {
            ChannelSelectionKey(selector, it) {
                when{
                    isHandleable(SelectChannelOperation.OP_WRITE) -> {
                        clearOps(SelectChannelOperation.OP_WRITE)
                        sinkChannel().wakeUp()
                        interestOps(SelectChannelOperation.OP_READ)
                    }
                    isHandleable(SelectChannelOperation.OP_READ) -> {
                        clearOps(SelectChannelOperation.OP_READ)
                        sourceChannel().wakeUp()
                        interestOps(SelectChannelOperation.OP_WRITE)
                    }
                    else -> {
                        clearOps(SelectChannelOperation.OP_READ)
                        clearOps(SelectChannelOperation.OP_WRITE)
                        this@Pipe.close()
                    }
                }
            }
        } as ChannelSelectionKey
    }

    /**
     * The key is canceled in SelectableChannel and the attachment (SegmentQueue) is
     * closed from deregister in AbstractSelector.
     */
    override fun closeImpl() {
        if(::_source.isInitialized) { sourceChannel().job.cancel() }
        if(::_sink.isInitialized) { sinkChannel().job.cancel() }
    }

    private lateinit var _source: Source
    public fun sourceChannel(action: suspend CoroutineScope.() -> Unit): Source {
        check(!::_source.isInitialized && isOpen) { "Pipe has already been initialized" }
        _source = Source(_key, action)
        return _source
    }

    public fun sourceChannel(): Source {
        check(::_source.isInitialized) { "Pipe must be initialized" }
        return _source
    }

    private lateinit var _sink: Sink
    public fun sinkChannel(action: suspend CoroutineScope.() -> Unit): Sink {
        check(!::_sink.isInitialized && isOpen) { "Pipe has already been initialized" }
        _sink = Sink(_key, action)
        return _sink
    }

    public fun sinkChannel(): Sink {
        check(::_sink.isInitialized) { "Pipe must be initialized" }
        return _sink
    }
}

public class SegmentQueue<S: Segment<S>>(
    private val memoryManager: MemoryManager<S>
): Closeable {
    private var _closed = false

    private val segmentQueue: ArrayDeque<S> = ArrayDeque()

    public val queueSize: Int
        get() = segmentQueue.size

    private var _current: S? = null

    public val current: Segment<*>
        get() = _current ?: Segment.nullSegment

    public fun readySegment(): Segment<*> {
        check(_current == null) { "Blocking segment" }
        _current = memoryManager.allocate()
        return checkNotNull(_current as Segment<*>)
    }

    public fun pushSegment() {
        segmentQueue.addFirst(checkNotNull(_current))
        _current = null
    }

    public fun popSegment(): Segment<*> {
        check(_current == null) { "Blocking segment" }
        _current = segmentQueue.removeLast()
        return checkNotNull(_current as Segment<*>)
    }

    public fun recycleSegment() {
        memoryManager.recycle(checkNotNull(_current))
        _current = null
    }

    override fun close() {
        if (_closed) return
        _closed = true

        if(_current != null) {
            memoryManager.recycle(_current as S)
            _current = null
        }
        segmentQueue.forEach { memoryManager.recycle(it) }
        segmentQueue.clear()
    }
}

public abstract class Channel(
    protected val _key: ChannelSelectionKey<SegmentQueue<*>>,
    action: suspend CoroutineScope.() -> Unit
) : Steward(action) {
    protected val segQueue: SegmentQueue<*> = _key.attachment()
    protected var segment: Segment<*> = Segment.nullSegment
    protected var pos: Int = 0

    public val remaining: Int
        get() = segment.limit - pos
}