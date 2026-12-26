package com.example.mumbailocalwo.net

import android.util.Log
import java.io.IOException

/**
 * Runs a network call, retrying once if it fails. A watch radio is often asleep, so the first
 * attempt can fail while the Bluetooth proxy or Wi-Fi wakes up.
 */
class NetworkGate {
    suspend fun <T> withNetwork(block: suspend () -> T): T = try {
        block()
    } catch (e: IOException) {
        Log.w("NetworkGate", "Network call failed, retrying once", e)
        block()
    }
}
