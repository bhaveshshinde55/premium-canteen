
package com.yourname.smartcanteen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private fun nextStatus(s: String) = when (s) {
    "placed" -> "preparing"
    "preparing" -> "ready"
    else -> "collected"
}

private fun nextLabel(s: String) = when (s) {
    "placed" -> "Start preparing"
    "preparing" -> "Mark ready"
    else -> "Mark collected"
}

@Composable
fun OwnerApp(onLogout: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var orders by remember { mutableStateOf(listOf<OwnerOrder>()) }

    DisposableEffect(Unit) {
        val a = CanteenRepo.listenActiveOrders { orders = it }
        val b = CanteenRepo.listenMenu { menu = it }
        onDispose {
            a.remove()
            b.remove()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Text("🧾") },
                    label = { Text("Orders (${orders.size})") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Text("🍽️") },
                    label = { Text("Menu") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Text("📊") },
                    label = { Text("Report") }
                )
            }
        }
    ) { inner ->
        Box(Modifier.padding(inner)) {
            when (tab) {
                0 -> OwnerOrdersTab(orders)
                1 -> OwnerMenuTab(onLogout)
                else -> OwnerReportTab()
            }
        }
    }
}

@Composable
fun OwnerOrdersTab(orders: List<OwnerOrder>) {
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Text(
            "OWNER WORKSPACE",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            "Incoming orders",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(12.dp))

        if (orders.isEmpty()) {
            Text("No orders yet. New orders will appear here.")
        } else {
            LazyColumn {
                items(orders, key = { it.docId }) { o ->
                    Card(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        shape = RoundedCornerShape(22.dp),
                        elevation = CardDefaults.cardElevation(3.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Token #${o.token}",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    "₹${o.total}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Text(
                                "Pickup ${o.slot} · ${o.phone}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))

                            o.lines.forEach { Text(it) }

                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Status: ${o.status}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    CanteenRepo.updateStatus(
                                        o.docId,
                                        nextStatus(o.status)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(nextLabel(o.status))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerMenuTab(onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Text(
            "OWNER WORKSPACE",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            "Menu availability",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(12.dp))

        LazyColumn(Modifier.weight(1f)) {
            items(menu, key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item.emoji,
                        style = MaterialTheme.typography.headlineMedium
                    )

                    Column(
                        Modifier.weight(1f).padding(horizontal = 12.dp)
                    ) {
                        Text(item.name)
                        Text(
                            if (item.available) "Available" else "Sold out",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Switch(
                        checked = item.available,
                        onCheckedChange = {
                            CanteenRepo.setAvailable(item.id, it)
                        }
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Log out")
        }
    }
}

@Composable
fun OwnerReportTab() {
    var offset by remember { mutableStateOf(0) }

    val day = remember(offset) {
        CanteenRepo.dayString(offset)
    }

    var report by remember {
        mutableStateOf<DayReport?>(null)
    }

    DisposableEffect(day) {
        report = null
        val reg = CanteenRepo.listenReport(day) {
            report = it
        }
        onDispose { reg.remove() }
    }

    val label = when (offset) {
        0 -> "Today"
        -1 -> "Yesterday"
        else -> day
    }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            "OWNER WORKSPACE",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            "Sales report",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = { offset -= 1 }) {
                Text("←")
            }

            Text(label, style = MaterialTheme.typography.titleMedium)

            OutlinedButton(
                onClick = { offset += 1 },
                enabled = offset < 0
            ) {
                Text("→")
            }
        }

        Spacer(Modifier.height(16.dp))

        val r = report

        if (r == null) {
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Total sales")
                Text(
                    "₹${r.sales}",
                    style = MaterialTheme.typography.displaySmall
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(Modifier.weight(1f)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Orders", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${r.orders}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }

            Card(Modifier.weight(1f)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Avg order", style = MaterialTheme.typography.bodySmall)
                    val avg = if (r.orders > 0) r.sales / r.orders else 0
                    Text(
                        "₹$avg",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }
        }

        if (r.pending > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "${r.pending} order(s) not yet collected.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(Modifier.height(20.dp))
        Text("Top items", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        if (r.items.isEmpty()) {
            Text("No sales recorded for this day.")
        } else {
            val max = r.items.first().qty.coerceAtLeast(1)

            r.items.forEach { i ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(i.name)
                    Text("${i.qty} × · ₹${i.revenue}")
                }

                LinearProgressIndicator(
                    progress = { i.qty / max.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Busy pickup slots", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        if (r.slots.isEmpty()) {
            Text("No pickup slot data.")
        } else {
            val max = r.slots.first().second.coerceAtLeast(1)

            r.slots.forEach { (slot, count) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(slot)
                    Text("$count orders")
                }

                LinearProgressIndicator(
                    progress = { count / max.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp)
                )
            }
        }
    }
}
