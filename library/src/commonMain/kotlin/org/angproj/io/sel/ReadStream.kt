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

/**
 * Interface for read access to a memory block.
 *
 * This interface provides methods to read primitive data types from a memory block at specified indices.
 * It is designed to be used with buffers that support random access to their contents.
 */
public interface ReadStream {

    /**
     * Returns the byte at the specified index.
     *
     * @return the byte at the specified index
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public  fun readByte(): Byte

    /**
     * Returns the short at the specified index.
     *
     * @param revOrder whether to read in reverse byte order
     * @return the short at the specified index
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public fun readShort(revOrder: Boolean): Short

    /**
     * Returns the int at the specified index.
     *
     * @param revOrder whether to read in reverse byte order
     * @return the int at the specified index
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public fun readInt(revOrder: Boolean): Int

    /**
     * Returns the long at the specified index.
     *
     * @param revOrder whether to read in reverse byte order
     * @return the long at the specified index
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public fun readLong(revOrder: Boolean): Long
}