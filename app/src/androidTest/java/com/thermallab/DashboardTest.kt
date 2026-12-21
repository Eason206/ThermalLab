package com.thermallab

import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun switchesBothLanguagesAndKeepsSelectionAcrossActivityRecreation() {
        openDashboard()
        val startedInChinese = startWithEnglish()
        try {
            awaitText("Battery temperature")
            click("中文")
            awaitText("电池温度")
            recreateDashboard()
            awaitText("电池温度")
            click("传感器")
            awaitText("传感器诊断")
            click("完成")
            click("English")
            awaitText("Battery temperature")
        } finally {
            if (startedInChinese && nodes().any { it.text?.toString() == "中文" }) click("中文")
        }
    }

    @Test
    fun opensDiagnosticsAndRunsUnprivilegedDiscovery() {
        openDashboard()
        val startedInChinese = startWithEnglish()
        try {
            click("Sensors")
            awaitNode { it.text?.startsWith("Raw (0.1 °C)") == true }
            click("Scan with app access")
            awaitText("Stop discovery")
            val discoveryResult = awaitNode {
                val text = it.text?.toString().orEmpty()
                text.contains("/sys/class/power_supply/") || text.contains("unreadable to the app") ||
                    text.contains("No readable power supply")
            }
            val diagnostics = nodes().mapNotNull { it.text?.toString() }
                .filter { it.startsWith("Raw (") || it.contains("power supply") || it.contains("power-supply") }
            Log.i("ThermalLabTest", listOf(discoveryResult.text, diagnostics.joinToString(" | ")).joinToString(" | "))
            click("Done")
        } finally {
            if (startedInChinese && nodes().any { it.text?.toString() == "中文" }) click("中文")
        }
    }

    @Test
    fun editsAmbientTemperatureInTheMiuixDialog() {
        openDashboard()
        val startedInChinese = startWithEnglish()
        try {
            click("Ambient temperature")
            val field = awaitNode { it.isEditable }
            val setText = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "24.5")
            }
            assertTrue(field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, setText))
            click("Done")
            awaitText("24.5 °C")
        } finally {
            if (startedInChinese && nodes().any { it.text?.toString() == "中文" }) click("中文")
        }
    }

    private fun openDashboard() {
        val output = instrumentation.uiAutomation.executeShellCommand("am start -W -n com.thermallab/.MainActivity")
        val launch = ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }
        assertTrue(launch, launch.contains("Status: ok"))
    }

    private fun recreateDashboard() {
        val lifecycle = ActivityLifecycleMonitorRegistry.getInstance()
        lateinit var original: MainActivity
        instrumentation.runOnMainSync {
            original = lifecycle.getActivitiesInStage(Stage.RESUMED).filterIsInstance<MainActivity>().single()
            original.recreate()
        }
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            var recreated = false
            instrumentation.runOnMainSync {
                recreated = lifecycle.getActivitiesInStage(Stage.RESUMED).any { it is MainActivity && it !== original }
            }
            if (recreated) return
            SystemClock.sleep(100)
        }
        throw AssertionError("Dashboard did not recreate")
    }

    private fun startWithEnglish(): Boolean {
        val language = awaitNode { it.text?.toString() == "中文" || it.text?.toString() == "English" }
        val startedInChinese = language.text?.toString() == "English"
        if (startedInChinese) click("English")
        return startedInChinese
    }

    private fun click(text: String) {
        var node: AccessibilityNodeInfo? = awaitText(text)
        while (node != null && !node.isClickable) node = node.parent
        assertTrue("Could not click $text", node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true)
    }

    private fun awaitText(text: String) = awaitNode { it.text?.toString() == text }

    private fun awaitNode(matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 15_000L
        while (SystemClock.uptimeMillis() < deadline) {
            nodes().firstOrNull(matches)?.let { return it }
            SystemClock.sleep(100L)
        }
        throw AssertionError("Element missing. Visible app text: " + nodes().mapNotNull { it.text })
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        val root = instrumentation.uiAutomation.rootInActiveWindow ?: return emptyList()
        if (root.packageName?.toString() != "com.thermallab") return emptyList()
        val nodes = mutableListOf(root)
        var index = 0
        while (index < nodes.size) {
            val node = nodes[index++]
            for (childIndex in 0 until node.childCount) node.getChild(childIndex)?.let(nodes::add)
        }
        return nodes
    }
}
