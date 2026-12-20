/**
 * Copyright (c) 2025 by Kristoffer Paulsson <kristoffer.paulsson@talenten.se>.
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

import org.angproj.io.buf.mem.MemoryManager
import org.angproj.io.buf.seg.Segment
import org.angproj.io.sel.channel.ClientSocket
import org.angproj.io.sel.channel.FileSocket
import org.angproj.io.sel.channel.Pipe
import org.angproj.io.sel.channel.SelectableChannel
import org.angproj.io.sel.channel.ServerSocket

public interface SelectorProvider {

    public fun openSelector(): AbstractSelector

    public suspend fun<S: Segment<S>> openPipe(memMgr: MemoryManager<S>, mode: Pipe.Mode = Pipe.Mode.PUSH): Pipe

    public fun<S: SelectableChannel<*>> openFileSocket(): FileSocket<S>

    public fun<S: SelectableChannel<*>> openServerSocket(): ServerSocket<S>

    public fun<S: SelectableChannel<*>> openClientSocket(): ClientSocket<S>

}