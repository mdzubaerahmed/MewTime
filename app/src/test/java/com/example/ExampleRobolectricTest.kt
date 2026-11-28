package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.MewYearMonth
import com.example.util.dayOfWeekOf
import com.example.util.formatMonthYear
import com.example.util.formatTime12h
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MewTime", appName)
        assertEquals(
            "ai-studio-android-mewtime-19becac6-4a11-466b-b138-9b516a125e13",
            context.getString(R.string.firestore_database_id),
        )
    }

    @Test
    fun `date and time utilities format cleanly`() {
        assertEquals("9:00 AM", formatTime12h("09:00"))
        assertEquals("1:30 PM", formatTime12h("13:30"))
        assertEquals(6, dayOfWeekOf("2026-11-28")) // Saturday
        val ym = MewYearMonth(2026, 11)
        assertEquals("November 2026", formatMonthYear(ym))
        assertEquals(30, ym.lengthOfMonth())
        assertEquals(0, ym.firstDayOfWeekIndex()) // Nov 1, 2026 is Sunday
    }
}
