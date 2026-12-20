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
package org.angproj.io.sel

import kotlinx.coroutines.sync.Mutex
import org.angproj.io.sel.driver.task
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal class CoroSelector(provider: SelectorProvider): AbstractSelector() {

    private val _provider: SelectorProvider = provider
    private val mutex: Mutex = Mutex()
    override suspend fun pollReady(cancelledCount: Int, timeout: Long): Int {
        wakeupReceived()
        return 0
    }

    override fun provider(): SelectorProvider = _provider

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