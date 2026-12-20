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
package org.angproj.io.sel.driver

import kotlinx.coroutines.sync.Mutex
import org.angproj.io.buf.mem.Default
import org.angproj.io.sel.AbstractSelectionKey
import org.angproj.io.sel.AbstractSelector
import org.angproj.io.sel.Closeable
import org.angproj.io.sel.SelectOperation
import org.angproj.io.sel.Selector
import org.angproj.io.sel.SelectorProvider
import org.angproj.io.sel.channel.ClientSocket
import org.angproj.io.sel.channel.FileSocket
import org.angproj.io.sel.channel.Pipe
import org.angproj.io.sel.channel.SegmentQueue
import org.angproj.io.sel.channel.SelectableChannel
import org.angproj.io.sel.channel.ServerSocket
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

public object Driver : SelectorProvider {

    private val innerSelector: AbstractSelector by lazy {
        buildSelector()
    }

    override fun openSelector(): AbstractSelector {
        return innerSelector
    }

    private fun buildSelector(): AbstractSelector = object : AbstractSelector() {

        private val mutex: Mutex = Mutex()
        override suspend fun pollReady(cancelledCount: Int, timeout: Long): Int {
            wakeupReceived()
            return 0
        }

        override fun provider(): SelectorProvider = this@Driver

        override suspend fun select(timeout: Duration): Int {
            val numCancelled = cleanCancelled()
            val numReady = pollReady(numCancelled, timeout.inWholeMilliseconds)

            val numChanged = selectChanged()
            val numInvoked = if(numChanged > 0) invokeSelected() else 0
            return numInvoked
        }

        override fun selectNow(): Int {
            var selectCount = 0
            task { selectCount = select(0.milliseconds) }
            return selectCount
        }

        override suspend fun wakeup(): Selector {
            if(mutex.isLocked)
                mutex.unlock()
            return this
        }

        override suspend fun wakeupReceived() {
            mutex.lock()
        }

        override suspend fun<A: Closeable, E : SelectOperation<*>> implCleanCancelled(
            key: AbstractSelectionKey<A, E>,
            altCnt: Int
        ): Int { return altCnt }

        override suspend fun implCloseSelector() {}
        override suspend fun <A : Closeable, E : SelectOperation<*>> reportInterestImpl(
            key: AbstractSelectionKey<A, E>
        ) { }

        override suspend fun <A : Closeable, E : SelectOperation<*>> deregisterImpl(
            key: AbstractSelectionKey<A, E>
        ) {}

        override suspend fun <A : Closeable, E : SelectOperation<*>> registerImpl(
            key: AbstractSelectionKey<A, E>
        ) {}
    }

    public override suspend fun openPipe(mode: Pipe.Mode): Pipe {
        return Pipe(innerSelector, mode).apply {
            open(SegmentQueue(Default))
        }
    }

    override fun <S : SelectableChannel<*>> openFileSocket(): FileSocket<S> {
        throw UnsupportedOperationException()
    }

    override fun <S : SelectableChannel<*>> openServerSocket(): ServerSocket<S> {
        throw UnsupportedOperationException()
    }

    override fun <S : SelectableChannel<*>> openClientSocket(): ClientSocket<S> {
        throw UnsupportedOperationException()
    }
}