package com.umbloom.app.ui.auth

import android.content.SharedPreferences

/**
 * Remembers when the user last touched the app, so a phone left alone gets signed out.
 *
 * The time is saved on the phone, so it still counts while the app is closed. It is never
 * cleared on sign-out: every new sign-in calls [touch] first, and an old session that is
 * restored late is then still recognised as expired.
 */
class InactivityTimeout(private val preferences: SharedPreferences) {

    fun touch() {
        preferences.edit().putLong(LAST_ACTIVITY_KEY, System.currentTimeMillis()).apply()
    }

    fun isExpired(): Boolean =
        hasTimedOut(preferences.getLong(LAST_ACTIVITY_KEY, 0L), System.currentTimeMillis())

    companion object {
        const val TIMEOUT_MS = 2 * 60 * 60 * 1000L // 2 hours
        private const val LAST_ACTIVITY_KEY = "last_activity_time"

        /** [lastActivityMs] is 0 when nothing was recorded yet, which never counts as expired. */
        fun hasTimedOut(lastActivityMs: Long, nowMs: Long): Boolean =
            lastActivityMs > 0L && nowMs - lastActivityMs >= TIMEOUT_MS
    }
}
