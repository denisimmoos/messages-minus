package com.redpantyhose.messages_minus.ui

/** Lets one action run at a time: a tap while the last one is still being
 *  carried out is ignored. Main thread only. */
internal class SingleFlight {
    var running = false
        private set

    fun begin(): Boolean {
        if (running) return false
        running = true
        return true
    }

    fun end() {
        running = false
    }
}
