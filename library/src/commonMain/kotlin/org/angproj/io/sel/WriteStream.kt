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
 * Interface for write access to a memory block.
 *
 * This interface provides methods to write primitive data types to a memory block at specified indices.
 * It is designed to be used with buffers that support random access to their contents.
 */
public interface WriteStream {

    /**
     * Sets the value at the specified index to the given byte value.
     *
     * @param value The byte value to set.
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public fun writeByte(value: Byte)

    /**
     * Sets the value at the specified index to the given short value.
     *
     * @param value The short value to set.
     * @param revOrder Whether to write in reverse byte order.
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public fun writeShort(value: Short, revOrder: Boolean)

    /**
     * Sets the value at the specified index to the given integer value.
     *
     * @param value The integer value to set.
     * @param revOrder Whether to write in reverse byte order.
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public fun writeInt(value: Int, revOrder: Boolean)

    /**
     * Sets the value at the specified index to the given long value.
     *
     * @param value The long value to set.
     * @param revOrder Whether to write in reverse byte order.
     * @throws IndexOutOfBoundsException if the index is out of bounds
     */
    public fun writeLong(value: Long, revOrder: Boolean)
}