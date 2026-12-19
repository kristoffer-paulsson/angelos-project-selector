package org.angproj.io.sel.channel

import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.angproj.io.sel.driver.Driver
import org.angproj.io.sel.driver.loop
import kotlin.test.Test

class PipeTest {
    @Test
    fun testPipe() = runTest {
        var loops = 0
        val selector = Driver.openSelector()
        with(Driver.openPipe()) {
            sinkChannel {
                println("So what?")
                writeByte(0xf4.toByte())
                writeShort(0x54610.toShort(), false)
                writeInt(0x345654368.toInt(), false)
                writeLong(0x85f24790034bc43, false)
                if (loops > 100)
                    close()
                notifyRead()
            }
            sourceChannel {
                println("Hello world")
                println(readByte())
                println(readShort(false))
                println(readInt(false))
                println(readLong(false))
                loops++
                notifyWrite()
            }
            with(sinkChannel()) {
                writeByte(0xf4.toByte())
                writeShort(0x54610.toShort(), false)
                writeInt(0x345654368.toInt(), false)
                writeLong(0x85f24790034bc43, false)
                notifyRead()
            }
        }

        var ticks = 0
        loop {
            selector.selectNow()
            ticks++
            selector.wakeup()
            selector.keys { k -> takeIf { k.isEmpty() }?.let { selector.close() } }
            takeUnless { selector.isOpen() }?.let { cancel() }
        }.join()
        println("Ticks: $ticks")
    }
}