package com.uwasu.agent

import android.accessibilityservice.AccessibilityService
import android.content.Context
import java.math.BigDecimal
import java.time.LocalDate
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet

class UwasuToolRegistry(context: Context) : ToolSet {
    private val sales = context.getSharedPreferences("sales", Context.MODE_PRIVATE)

    @Tool(description = "Record a sale the user reports, amount in naira")
    fun recordSale(@ToolParam(description = "Amount") amount: Double): String {
        if (amount <= 0) return "invalid amount"
        val day = LocalDate.now().toString()
        val total = (sales.getString(day, null)?.toBigDecimal() ?: BigDecimal.ZERO) + amount.toBigDecimal()
        sales.edit().putString(day, total.toPlainString()).apply()
        return "saved. Today's total: $total naira"
    }

    @Tool(description = "Get today's total sales")
    fun getDailySales() = "${sales.getString(LocalDate.now().toString(), "0")} naira"

    // Actions the model may not perform; the user taps these.
    private val risky = listOf("send", "pay", "buy", "delete", "transfer", "confirm", "install",
        "withdraw", "order", "checkout", "submit", "aika", "tura", "biya", "saya", "goge", "tabbatar")

    private fun act(block: (UwasuAccessibilityService) -> String): String {
        val service = UwasuAccessibilityService.instance ?: return "Accessibility service is off"
        return block(service).also { Thread.sleep(1200) }
    }

    private fun result(ok: Boolean) = if (ok) "done" else "failed"

    @Tool(description = "Open an installed app by its name")
    fun openApp(@ToolParam(description = "App name") name: String) = act { result(it.openApp(name)) }

    @Tool(description = "Read the text on the current screen")
    fun readScreen() = act { it.readScreen() }

    @Tool(description = "Tap the item with this exact label")
    fun clickText(@ToolParam(description = "Visible label") label: String) = act { s ->
        if (risky.any { label.contains(it, true) }) "blocked: ask the user to tap it"
        else result(s.tap(label))
    }

    @Tool(description = "Type text into the focused field")
    fun typeText(@ToolParam(description = "Text") text: String) = act { result(it.type(text)) }

    @Tool(description = "Press the Back button")
    fun goBack() = act { result(it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)) }
}
