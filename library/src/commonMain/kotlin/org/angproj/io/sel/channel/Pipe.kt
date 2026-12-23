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
import org.angproj.io.sel.AbstractSelector
import org.angproj.io.sel.Closeable
import org.angproj.io.sel.SelectorException
import org.angproj.io.sel.Streamable
import org.angproj.io.sel.driver.Driver
import org.angproj.io.sel.driver.Steward
import org.angproj.sec.util.ensure

public class Pipe(
    selector: AbstractSelector = Driver.openSelector(),
    public val mode: Mode = Mode.PUSH
): SelectableChannel<SegmentQueue<*>>(selector) {

    public enum class Mode { PULL, PUSH; }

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
                    else -> ensure { SelectorException("Unhandleable operation type in pipe") }
                }
            }
        } as ChannelSelectionKey
    }

    /**
     * The key is canceled in SelectableChannel and the attachment (SegmentQueue) is
     * closed from deregister in AbstractSelector.
     */
    override fun closeImpl() {
        if(::_source.isInitialized) { sourceChannel().close() }
        if(::_sink.isInitialized) { sinkChannel().close() }
    }

    private lateinit var _source: Source
    public fun sourceChannel(action: suspend Source.(CoroutineScope) -> Unit): Source {
        check(!::_source.isInitialized && isOpen) { "Pipe has already been initialized" }
        _source = Source(_key, this, action)
        return _source
    }

    public fun sourceChannel(): Source {
        check(::_source.isInitialized) { "Pipe must be initialized" }
        return _source
    }

    private lateinit var _sink: Sink
    public fun sinkChannel(action: suspend Sink.(CoroutineScope) -> Unit): Sink {
        check(!::_sink.isInitialized && isOpen) { "Pipe has already been initialized" }
        _sink = Sink(_key, this, action)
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
    private enum class Mode {WRITE, READ;}

    private var _mode = Mode.WRITE

    private var _closed = false

    private val segmentQueue: ArrayDeque<S> = ArrayDeque()

    public val queueSize: Int
        get() = segmentQueue.size

    private var _bytesAllocated = 0
    public val bytesAllocated: Int
        get() = _bytesAllocated

    private var _effectiveBytes = 0
    public val effectiveBytes: Int
        get() = _effectiveBytes

    private var _current: S? = null

    public val current: Segment<*>
        get() = _current ?: Segment.nullSegment

    public fun toggleMode() {
        check(_current == null) { "Can't toggle mode with a blocking segment" }
        _mode = when(_mode) {
            Mode.WRITE -> Mode.READ
            Mode.READ -> Mode.WRITE
        }
    }

    public fun readySegment(): Segment<*> {
        check(_mode == Mode.WRITE)
        check(!_closed) { "Pipe has already closed" }
        check(_current == null) { "Blocking segment" }
        _current = memoryManager.allocate()
        _current?.let {
            it.limitAt(it.size)
            _bytesAllocated += it.size
        }
        return _current ?: Segment.nullSegment
    }

    public fun pushSegment() {
        check(_mode == Mode.WRITE)
        segmentQueue.addFirst(checkNotNull(_current))
        _effectiveBytes += _current!!.limit
        _current = null
    }

    public fun popSegment(): Segment<*> {
        check(_mode == Mode.READ)
        check(_current == null) { "Blocking segment" }
        _current = segmentQueue.removeLast()
        _effectiveBytes -= _current!!.limit
        return _current ?: Segment.nullSegment
    }

    public fun recycleSegment() {
        check(_mode == Mode.READ)
        checkNotNull(_current).let {
            _bytesAllocated -= it.size
        }
        memoryManager.recycle(_current!!)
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
        _bytesAllocated = 0
        _effectiveBytes = 0
        segmentQueue.clear()
    }
}

public abstract class Channel<E>(
    protected val _key: ChannelSelectionKey<SegmentQueue<*>>,
    private val parent: Pipe
): Streamable {
    internal abstract val steward: Steward<E>

    private var _closed = false

    override val isOpen: Boolean
        get() = !_closed

    protected val segQueue: SegmentQueue<*> = _key.attachment()

    protected var segment: Segment<*> = Segment.nullSegment

    protected var pos: Int = 0

    protected var _byteCount: Long = 0L
    public val byteCount: Long
        get() = _byteCount + pos

    public val remaining: Int
        get() = segment.limit - pos

    protected fun resetPosition() {
        _byteCount += pos
        pos = 0
    }

    internal fun wakeUp(): Int = steward.wakeUp()

    protected abstract fun closeImpl()

    override fun close() {
        if(isOpen) {
            _closed = true
            steward.job.cancel()
            closeImpl()
            parent.close()
        }
    }
}