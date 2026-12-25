package com.vinted.salescan

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

object AppExecutors {
    @Volatile
    var runSynchronously: Boolean = false

    private val io = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun io(block: () -> Unit) {
        if (runSynchronously) {
            block()
        } else {
            io.execute(block)
        }
    }

    fun main(block: () -> Unit) {
        if (runSynchronously || Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
