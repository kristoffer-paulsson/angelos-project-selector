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

import kotlinx.coroutines.cancel
import org.angproj.io.sel.driver.loop

object Stubs {
    suspend fun stubCoroSelectorLoopUntilZeroKeys(
        provider: SelectorProvider,
        run: suspend (SelectorProvider, AbstractSelector) -> Unit
    ) {
        val selector = provider.openSelector()
        run(provider, selector)
        var ticks = 0
        loop {
            selector.selectNow()
            ticks++
            selector.wakeup()
            selector.keys { k -> takeIf { k.isEmpty() }?.let { selector.close() } }
            takeUnless { selector.isOpen() }?.let { cancel() }
        }.join()
    }
}