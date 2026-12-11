
package com.yourname.smartcanteen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.ceil

data class MenuItem(
    val id: Int,
    val name: String,
    val price: Int,
    val emoji: String,
    val available: Boolean = true
)

// Customer history
data class Order(
    val token: Int,
    val lines: List<String>,
    val total: Int,
    val slot: String,
    val placedAt: String,
    val status: String = "placed",
    val estMinutes: Int = 0,
    val readyBy: String = ""
)

// Owner orders
data class OwnerOrder(
    val docId: String,
    val token: Int,
    val phone: String,
    val lines: List<String>,
    val total: Int,
    val slot: String,
    val status: String,
    val createdMs: Long
)

// Sales report
data class ReportItem(
    val name: String,
    val qty: Int,
    val revenue: Int
)

data class DayReport(
    val day: String,
    val sales: Int,
    val orders: Int,
    val pending: Int,
    val items: List<ReportItem>,
    val slots: List<Pair<String, Int>>
)

// Bottom navigation
enum class Tab(val label: String, val icon: String) {
    MENU("Menu", "🍽️"),
    SEARCH("Search", "🔍"),
    HISTORY("History", "🕘"),
    ACCOUNT("Account", "👤")
}

// Pickup slots
val SLOTS = listOf(
    "10:30",
    "11:15",
    "12:30",
    "1:15",
    "3:30"
)

// Shared menu state
var menu by mutableStateOf<List<MenuItem>>(emptyList())

// Estimated preparation time
const val BASE_MINUTES = 3
const val MINUTES_PER_ITEM = 1.5

fun estimateMinutes(
    queueItems: Int,
    myItems: Int
): Int = ceil(
    BASE_MINUTES +
        MINUTES_PER_ITEM * (queueItems + myItems)
).toInt()
