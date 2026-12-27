package com.budscompanion.app.media

import android.os.Handler
import android.os.Looper
import com.budscompanion.app.data.TouchGesture

/**
 * Classifies rapid earbud headset/media button presses into:
 * - Single press (1 tap)
 * - Double press (2 taps within multiTapWindowMs)
 * - Triple press (3 taps within multiTapWindowMs)
 * - Long press (held down >= longPressThresholdMs)
 */
class TouchGestureDetector(
    private val multiTapWindowMs: Long = 420L,
    private val longPressThresholdMs: Long = 650L,
    private val onGestureDetected: (TouchGesture) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var tapCount = 0
    private var downTimestamp = 0L
    private var longPressFiredForCurrentHold = false

    private val flushTapsRunnable = Runnable {
        when (tapCount) {
            1 -> onGestureDetected(TouchGesture.SINGLE_PRESS)
            2 -> onGestureDetected(TouchGesture.DOUBLE_PRESS)
            in 3..Int.MAX_VALUE -> onGestureDetected(TouchGesture.TRIPLE_PRESS)
        }
        tapCount = 0
    }

    private val longPressRunnable = Runnable {
        longPressFiredForCurrentHold = true
        tapCount = 0
        handler.removeCallbacks(flushTapsRunnable)
        onGestureDetected(TouchGesture.LONG_PRESS)
    }

    fun onKeyDown(repeatCount: Int = 0) {
        if (repeatCount == 0) {
            downTimestamp = System.currentTimeMillis()
            longPressFiredForCurrentHold = false
            handler.removeCallbacks(longPressRunnable)
            handler.postDelayed(longPressRunnable, longPressThresholdMs)
        } else if (repeatCount >= 1 && !longPressFiredForCurrentHold) {
            handler.removeCallbacks(longPressRunnable)
            longPressFiredForCurrentHold = true
            tapCount = 0
            handler.removeCallbacks(flushTapsRunnable)
            onGestureDetected(TouchGesture.LONG_PRESS)
        }
    }

    fun onKeyUp() {
        handler.removeCallbacks(longPressRunnable)
        if (longPressFiredForCurrentHold) {
            longPressFiredForCurrentHold = false
            return
        }

        val elapsed = System.currentTimeMillis() - downTimestamp
        if (elapsed >= longPressThresholdMs) {
            tapCount = 0
            handler.removeCallbacks(flushTapsRunnable)
            onGestureDetected(TouchGesture.LONG_PRESS)
            return
        }

        tapCount += 1
        handler.removeCallbacks(flushTapsRunnable)
        if (tapCount >= 3) {
            tapCount = 0
            onGestureDetected(TouchGesture.TRIPLE_PRESS)
        } else {
            handler.postDelayed(flushTapsRunnable, multiTapWindowMs)
        }
    }

    fun cancel() {
        handler.removeCallbacks(flushTapsRunnable)
        handler.removeCallbacks(longPressRunnable)
        tapCount = 0
        longPressFiredForCurrentHold = false
    }
}
