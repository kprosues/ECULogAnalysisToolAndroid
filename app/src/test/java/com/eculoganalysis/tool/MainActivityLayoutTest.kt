package com.eculoganalysis.tool

import com.github.mikephil.charting.charts.LineChart
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLayoutTest {

    @Test
    fun rendersPhoneLayoutWithCharts() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val bottomNav = activity.findViewById<BottomNavigationView>(R.id.bottomNavigation)
        assertNotNull(bottomNav)
        assertEquals("All five tabs should be available on phones", 5, bottomNav.menu.size())
        val chart = activity.findViewById<LineChart>(R.id.chartPrimary)
        assertNotNull("Knock analysis chart should be inflated on phones", chart)
        assertTrue(
            "Phone configuration should be below tablet breakpoint",
            activity.resources.configuration.smallestScreenWidthDp in 0 until 600
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "sw600dp-land")
    fun rendersTabletLayoutWithCharts() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val bottomNav = activity.findViewById<BottomNavigationView>(R.id.bottomNavigation)
        assertNotNull(bottomNav)
        val chart = activity.findViewById<LineChart>(R.id.chartPrimary)
        assertNotNull("Knock analysis chart should be inflated on tablets", chart)
        assertTrue(
            "Tablet configuration should report >=600dp smallest width",
            activity.resources.configuration.smallestScreenWidthDp >= 600
        )
    }
}

