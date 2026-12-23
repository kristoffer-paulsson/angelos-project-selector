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

import org.angproj.io.buf.mem.Default
import org.angproj.io.buf.mem.MemoryManager
import org.angproj.io.buf.seg.Segment
import org.angproj.io.sel.channel.ClientSocket
import org.angproj.io.sel.channel.FileSocket
import org.angproj.io.sel.channel.Pipe
import org.angproj.io.sel.channel.SegmentQueue
import org.angproj.io.sel.channel.SelectableChannel
import org.angproj.io.sel.channel.ServerSocket
import org.angproj.io.sel.driver.Driver
import org.angproj.sec.util.ensure

object Mocks {
    fun mockSelectorProvider(): SelectorProvider = object : SelectorProvider {
        private val innerSelector by lazy { CoroSelector(this) }

        override fun openSelector(): AbstractSelector = innerSelector

        override suspend fun <S : Segment<S>> openPipe(
            memMgr: MemoryManager<S>,
            mode: Pipe.Mode
        ) = Pipe(innerSelector, mode).apply {
                val segmentQueue = SegmentQueue(Default)
                if(mode == Pipe.Mode.PULL) segmentQueue.toggleMode()
                open(segmentQueue)
        }

        override fun <S : SelectableChannel<*>> openFileSocket(): FileSocket<S> {
            ensure { UnsupportedOperationException("Not available") }
        }

        override fun <S : SelectableChannel<*>> openServerSocket(): ServerSocket<S> {
            ensure { UnsupportedOperationException("Not available") }
        }

        override fun <S : SelectableChannel<*>> openClientSocket(): ClientSocket<S> {
            ensure { UnsupportedOperationException("Not available") }
        }
    }
}