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
import org.angproj.io.buf.seg.Bytes
import org.angproj.sec.hash.squeezerOf
import org.angproj.sec.util.Octet
import org.angproj.sec.util.TypeSize
import kotlin.random.Random

object Sampler {
    fun healthySample(): Bytes = Default.allocate().apply {
        (0 until limit step TypeSize.longSize).forEach {
            setLong(it, Random.nextLong(), false)
        }
    }
}