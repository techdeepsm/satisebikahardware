package com.satisebika.hardware.core.data

import android.util.Log
import com.satisebika.hardware.core.analytics.AnalyticsEvent
import com.satisebika.hardware.core.analytics.AnalyticsTracker
import javax.inject.Inject

/** Phase (a) tracker: writes events to the debug log. Phase (f) adds the dashboard counters. */
class LogAnalyticsTracker @Inject constructor() : AnalyticsTracker {
    override fun log(event: AnalyticsEvent) {
        if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "${event.name} ${event.params}")
    }

    private companion object {
        const val TAG = "SbAnalytics"
    }
}
