
package com.yourname.smartcanteen

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun MainApp(uid: String, phone: String, onLogout: () -> Unit) {

    val context = LocalContext.current
    val cart = remember { mutableStateMapOf<Int, Int>() }

    var orders by remember { mutableStateOf(listOf<Order>()) }
    var tab by remember { mutableStateOf(Tab.MENU) }
    var overlay by remember { mutableStateOf<String?>(null) }
    var slot by remember { mutableStateOf("12:30") }
    var lastOrder by remember { mutableStateOf<Order?>(null) }
    var placing by remember { mutableStateOf(false) }
    var queueItems by remember { mutableStateOf(0) }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { }

    LaunchedEffect(uid) {
        if (Build.VERSION.SDK_INT >= 33) {
            permissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
        CanteenRepo.registerForPush()
    }

    DisposableEffect(uid) {
        val m = CanteenRepo.listenMenu { menu = it }
        val o = CanteenRepo.listenOrders(uid) { orders = it }
        val q = CanteenRepo.listenQueue { queueItems = it }

        onDispose {
            m.remove()
            o.remove()
            q.remove()
        }
    }

    BackHandler(enabled = overlay != null) {
        overlay = null
    }

    val placed = lastOrder

    when {

        overlay == "cart" -> CartScreen(
            cart = cart,
            slot = slot,
            placing = placing,
            estMinutes = estimateMinutes(
                queueItems,
                cart.values.sum()
            ),
            onSlotChange = { slot = it },
            onBack = { overlay = null },
            onPlaceOrder = {

                if (!placing) {
                    placing = true

                    val items = menu
                        .filter { (cart[it.id] ?: 0) > 0 }
                        .map { it to (cart[it.id] ?: 0) }

                    CanteenRepo.placeOrder(
                        uid,
                        phone,
                        items,
                        slot,
                        estimateMinutes(
                            queueItems,
                            items.sumOf { it.second }
                        ),
                        onDone = { order ->
                            placing = false
                            lastOrder = order
                            cart.clear()
                            overlay = "done"
                        },
                        onError = { msg ->
                            placing = false
                            Toast.makeText(
                                context,
                                msg,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    )
                }
            }
        )

        overlay == "done" && placed != null ->
            OrderPlacedScreen(
                order = placed,
                onOrderAgain = {
                    overlay = null
                    tab = Tab.MENU
                },
                onViewHistory = {
                    overlay = null
                    tab = Tab.HISTORY
                }
            )

        else -> {

            val total = menu.sumOf {
                (cart[it.id] ?: 0) * it.price
            }

            Scaffold(
                bottomBar = {
                    Column {

                        if (total > 0) {
                            Button(
                                onClick = { overlay = "cart" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    )
                            ) {
                                Text("View cart · ₹$total")
                            }
                        }

                        NavigationBar {
                            Tab.values().forEach { t ->
                                NavigationBarItem(
                                    selected = tab == t,
                                    onClick = { tab = t },
                                    icon = { Text(t.icon) },
                                    label = { Text(t.label) }
                                )
                            }
                        }
                    }
                }
            ) { inner ->

                Box(Modifier.padding(inner)) {

                    when (tab) {
                        Tab.MENU -> MenuTab(cart)
                        Tab.SEARCH -> SearchTab(cart)
                        Tab.HISTORY -> HistoryTab(orders)
                        Tab.ACCOUNT -> AccountTab(
                            orders.size,
                            phone,
                            onLogout
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MenuTab(cart: SnapshotStateMap<Int, Int>) {

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "SMART CANTEEN",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Text(
                    "Good food. Great mood.",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    "🌿",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            elevation = CardDefaults.cardElevation(5.dp)
        ) {
            Column(Modifier.padding(20.dp)) {

                Text(
                    "TODAY'S MENU",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primaryContainer
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    "Fresh meals,\njust a tap away.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "Quick pickup · Made fresh · Easy ordering",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primaryContainer
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Explore dishes",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(Modifier.height(8.dp))

        if (menu.isEmpty()) {
            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            MenuList(menu, cart)
        }
    }
}

@Composable
fun SearchTab(cart: SnapshotStateMap<Int, Int>) {

    var query by remember { mutableStateOf("") }

    val results = menu.filter {
        it.name.contains(query.trim(), ignoreCase = true)
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search food or drinks") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        if (results.isEmpty()) {
            Text("No item found for \"$query\".")
        } else {
            MenuList(results, cart)
        }
    }
}

@Composable
fun MenuList(
    list: List<MenuItem>,
    cart: SnapshotStateMap<Int, Int>
) {

    LazyColumn {

        items(list, key = { it.id }) { item ->

            val qty = cart[item.id] ?: 0

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Surface(
                        shape = RoundedCornerShape(17.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            item.emoji,
                            modifier = Modifier.padding(13.dp),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }

                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {

                        Text(
                            item.name,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            "₹${item.price}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (!item.available) {
                            Text(
                                "Currently unavailable",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    when {
                        !item.available -> {
                            OutlinedButton(
                                onClick = {},
                                enabled = false
                            ) {
                                Text("Sold out")
                            }
                        }

                        qty == 0 -> {
                            Button(
                                onClick = { cart[item.id] = 1 },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("+ Add")
                            }
                        }

                        else -> {
                            QtyStepper(
                                qty,
                                onMinus = {
                                    if (qty == 1) {
                                        cart.remove(item.id)
                                    } else {
                                        cart[item.id] = qty - 1
                                    }
                                },
                                onPlus = {
                                    cart[item.id] = qty + 1
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QtyStepper(
    qty: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {

    Row(verticalAlignment = Alignment.CenterVertically) {

        OutlinedButton(onClick = onMinus) {
            Text("−")
        }

        Text("  $qty  ")

        OutlinedButton(onClick = onPlus) {
            Text("+")
        }
    }
}

@Composable
fun HistoryTab(orders: List<Order>) {

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        Text(
            "Order history",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.height(12.dp))

        if (orders.isEmpty()) {

            Text("No orders yet. Your past orders will show here.")

        } else {

            LazyColumn {

                items(orders) { o ->

                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(22.dp),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {

                        Column(Modifier.padding(14.dp)) {

                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Token #${o.token}",
                                    style = MaterialTheme.typography.titleMedium
                                )

                                Text(
                                    "₹${o.total}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Text(
                                o.placedAt,
                                style = MaterialTheme.typography.bodySmall
                            )

                            Spacer(Modifier.height(6.dp))

                            o.lines.forEach {
                                Text(it)
                            }

                            Spacer(Modifier.height(6.dp))

                            Text("Pickup at ${o.slot}")
                            Text("Status: ${o.status}")

                            if (
                                o.readyBy.isNotEmpty() &&
                                (o.status == "placed" || o.status == "preparing")
                            ) {
                                Text("⏱ Ready by ~${o.readyBy}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountTab(
    orderCount: Int,
    phone: String,
    onLogout: () -> Unit
) {

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(Modifier.height(24.dp))

        Text(
            "👤",
            style = MaterialTheme.typography.displayMedium
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Customer",
            style = MaterialTheme.typography.headlineSmall
        )

        Text(phone)

        Spacer(Modifier.height(24.dp))

        Card(Modifier.fillMaxWidth()) {

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                Text("Orders placed")
                Text("$orderCount")
            }
        }

        Spacer(Modifier.height(24.dp))

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Log out")
        }
    }
}

@Composable
fun CartScreen(
    cart: SnapshotStateMap<Int, Int>,
    slot: String,
    placing: Boolean,
    estMinutes: Int,
    onSlotChange: (String) -> Unit,
    onBack: () -> Unit,
    onPlaceOrder: () -> Unit
) {

    val lines = menu.filter {
        (cart[it.id] ?: 0) > 0
    }

    val total = lines.sumOf {
        it.price * (cart[it.id] ?: 0)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {

        TextButton(onClick = onBack) {
            Text("← Back to menu")
        }

        Text(
            "Your order",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(8.dp))

        Box(Modifier.weight(1f)) {

            if (lines.isEmpty()) {

                Text("Your cart is empty. Go back and add something.")

            } else {

                LazyColumn {

                    items(lines, key = { it.id }) { item ->

                        val qty = cart[item.id] ?: 0

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Text(
                                "${item.emoji} ${item.name}",
                                Modifier.weight(1f)
                            )

                            QtyStepper(
                                qty,
                                onMinus = {
                                    if (qty == 1) {
                                        cart.remove(item.id)
                                    } else {
                                        cart[item.id] = qty - 1
                                    }
                                },
                                onPlus = {
                                    cart[item.id] = qty + 1
                                }
                            )

                            Text("  ₹${item.price * qty}")
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Text("Total", style = MaterialTheme.typography.titleMedium)
            Text("₹$total", style = MaterialTheme.typography.titleMedium)
        }

        Text("Pickup time")

        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {

            SLOTS.forEach { s ->

                FilterChip(
                    selected = s == slot,
                    onClick = { onSlotChange(s) },
                    label = { Text(s) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }

        Text("Pay at counter when you collect.")

        Text("⏱ Approximately $estMinutes minutes to prepare")

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onPlaceOrder,
            enabled = lines.isNotEmpty() && !placing,
            modifier = Modifier.fillMaxWidth()
        ) {

            Text(
                if (placing) "Placing order..."
                else "Place order · ₹$total"
            )
        }
    }
}

@Composable
fun OrderPlacedScreen(
    order: Order,
    onOrderAgain: () -> Unit,
    onViewHistory: () -> Unit
) {

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            "Order placed!",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.height(16.dp))

        Text("Your token")

        Text(
            "#${order.token}",
            style = MaterialTheme.typography.displayMedium
        )

        Spacer(Modifier.height(8.dp))

        Text("Pickup at ${order.slot}")

        if (order.estMinutes > 0) {

            Spacer(Modifier.height(8.dp))

            Text(
                "Estimated preparation time: ${order.estMinutes} minutes"
            )
        }

        Spacer(Modifier.height(24.dp))

        Button(onClick = onOrderAgain) {
            Text("Order again")
        }

        TextButton(onClick = onViewHistory) {
            Text("View order history")
        }
    }
}
