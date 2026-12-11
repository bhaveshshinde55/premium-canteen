
package com.yourname.smartcanteen

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CanteenRepo {
    private val db = FirebaseFirestore.getInstance()
    private val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())

    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }

    // MENU
    fun listenMenu(onChange: (List<MenuItem>) -> Unit): ListenerRegistration =
        db.collection("menu").addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            onChange(
                snap.documents.mapNotNull { d ->
                    val id = d.getLong("id")?.toInt()
                        ?: return@mapNotNull null
                    MenuItem(
                        id = id,
                        name = d.getString("name") ?: "",
                        price = (d.getLong("price") ?: 0).toInt(),
                        emoji = d.getString("emoji") ?: "🍽️",
                        available = d.getBoolean("available") ?: true
                    )
                }.sortedBy { it.id }
            )
        }

    fun setAvailable(itemId: Int, available: Boolean) {
        db.collection("menu")
            .document(itemId.toString())
            .update("available", available)
    }

    // QUEUE
    fun listenQueue(onChange: (Int) -> Unit): ListenerRegistration =
        db.collection("stats").document("queue")
            .addSnapshotListener { snap, _ ->
                onChange((snap?.getLong("items") ?: 0L).toInt())
            }

    // CUSTOMER ORDERS
    @Suppress("UNCHECKED_CAST")
    fun listenOrders(
        uid: String,
        onChange: (List<Order>) -> Unit
    ): ListenerRegistration =
        db.collection("orders")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener

                val list = snap.documents.map { d ->
                    val items = d.get("items")
                        as? List<Map<String, Any>> ?: emptyList()
                    val time = d.getTimestamp("createdAt")?.toDate()
                    val est = (d.getLong("estMinutes") ?: 0).toInt()

                    Order(
                        token = (d.getLong("token") ?: 0).toInt(),
                        lines = items.map {
                            "${it["name"]} × ${it["qty"]}"
                        },
                        total = (d.getLong("total") ?: 0).toInt(),
                        slot = d.getString("slot") ?: "",
                        placedAt = time?.let { fmt.format(it) } ?: "Just now",
                        status = d.getString("status") ?: "placed",
                        estMinutes = est,
                        readyBy = if (time != null && est > 0)
                            timeFmt.format(
                                Date(time.time + est * 60_000L)
                            ) else ""
                    ) to (time?.time ?: Long.MAX_VALUE)
                }

                onChange(
                    list.sortedByDescending { it.second }.map { it.first }
                )
            }

    // PLACE ORDER
    fun placeOrder(
        uid: String,
        phone: String,
        items: List<Pair<MenuItem, Int>>,
        slot: String,
        estMinutes: Int,
        onDone: (Order) -> Unit,
        onError: (String) -> Unit
    ) {
        val total = items.sumOf { (m, q) -> m.price * q }
        val day = dayFmt.format(Date())
        val counterRef = db.collection("counters").document(day)
        val orderRef = db.collection("orders").document()

        db.runTransaction { tx ->

            for ((m, _) in items) {
                val doc = tx.get(
                    db.collection("menu").document(m.id.toString())
                )

                if (doc.getBoolean("available") == false) {
                    throw FirebaseFirestoreException(
                        "${m.name} ata sold out ahe. Te cart madhun kadha.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION
                    )
                }
            }

            val last = (tx.get(counterRef).getLong("last") ?: 0L).toInt()
            val token = last + 1

            tx.set(counterRef, mapOf("last" to token))

            tx.set(
                orderRef,
                hashMapOf(
                    "userId" to uid,
                    "phone" to phone,
                    "token" to token,
                    "day" to day,
                    "items" to items.map { (m, q) ->
                        mapOf(
                            "id" to m.id,
                            "name" to m.name,
                            "price" to m.price,
                            "qty" to q
                        )
                    },
                    "total" to total,
                    "slot" to slot,
                    "estMinutes" to estMinutes,
                    "status" to "placed",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            token
        }.addOnSuccessListener { token ->
            onDone(
                Order(
                    token = token,
                    lines = items.map { (m, q) -> "${m.name} × $q" },
                    total = total,
                    slot = slot,
                    placedAt = fmt.format(Date()),
                    status = "placed",
                    estMinutes = estMinutes,
                    readyBy = timeFmt.format(
                        Date(System.currentTimeMillis() + estMinutes * 60_000L)
                    )
                )
            )
        }.addOnFailureListener {
            onError(
                it.localizedMessage
                    ?: "Order place zali nahi. Internet check kara."
            )
        }
    }

    // OWNER
    fun checkOwner(uid: String, onResult: (Boolean) -> Unit) {
        db.collection("owners").document(uid).get()
            .addOnSuccessListener { onResult(it.exists()) }
            .addOnFailureListener { onResult(false) }
    }

    @Suppress("UNCHECKED_CAST")
    fun listenActiveOrders(
        onChange: (List<OwnerOrder>) -> Unit
    ): ListenerRegistration =
        db.collection("orders")
            .whereIn("status", listOf("placed", "preparing", "ready"))
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener

                val list = snap.documents.map { d ->
                    val items = d.get("items")
                        as? List<Map<String, Any>> ?: emptyList()

                    OwnerOrder(
                        docId = d.id,
                        token = (d.getLong("token") ?: 0).toInt(),
                        phone = d.getString("phone") ?: "",
                        lines = items.map {
                            "${it["name"]} × ${it["qty"]}"
                        },
                        total = (d.getLong("total") ?: 0).toInt(),
                        slot = d.getString("slot") ?: "",
                        status = d.getString("status") ?: "placed",
                        createdMs = d.getTimestamp("createdAt")
                            ?.toDate()?.time ?: Long.MAX_VALUE
                    )
                }

                onChange(list.sortedBy { it.createdMs })
            }

    fun updateStatus(docId: String, status: String) {
        db.collection("orders")
            .document(docId)
            .update("status", status)
    }

    // REPORT
    fun dayString(offsetDays: Int): String {
        val cal = Calendar.getInstance(
            TimeZone.getTimeZone("Asia/Kolkata")
        )
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return dayFmt.format(cal.time)
    }

    @Suppress("UNCHECKED_CAST")
    fun listenReport(
        day: String,
        onChange: (DayReport) -> Unit
    ): ListenerRegistration =
        db.collection("orders")
            .whereEqualTo("day", day)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener

                var sales = 0
                var done = 0
                var pending = 0

                val qty = mutableMapOf<String, Int>()
                val rev = mutableMapOf<String, Int>()
                val slots = mutableMapOf<String, Int>()

                for (d in snap.documents) {
                    if (d.getString("status") != "collected") {
                        pending++
                        continue
                    }

                    done++
                    sales += (d.getLong("total") ?: 0).toInt()

                    val slot = d.getString("slot") ?: "?"
                    slots[slot] = (slots[slot] ?: 0) + 1

                    val lines = d.get("items")
                        as? List<Map<String, Any>> ?: emptyList()

                    for (line in lines) {
                        val name = line["name"] as? String ?: continue
                        val q = (line["qty"] as? Number)?.toInt() ?: 0
                        val p = (line["price"] as? Number)?.toInt() ?: 0

                        qty[name] = (qty[name] ?: 0) + q
                        rev[name] = (rev[name] ?: 0) + q * p
                    }
                }

                onChange(
                    DayReport(
                        day = day,
                        sales = sales,
                        orders = done,
                        pending = pending,
                        items = qty.map {
                            ReportItem(
                                it.key,
                                it.value,
                                rev[it.key] ?: 0
                            )
                        }.sortedByDescending { it.qty },
                        slots = slots.toList()
                            .sortedByDescending { it.second }
                    )
                )
            }

    // PUSH NOTIFICATIONS
    fun saveToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        db.collection("users").document(uid)
            .set(
                mapOf("fcmToken" to token),
                SetOptions.merge()
            )
    }

    fun registerForPush() {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { saveToken(it) }
    }

    fun clearToken(onDone: () -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            onDone()
            return
        }

        db.collection("users").document(uid)
            .update("fcmToken", FieldValue.delete())
            .addOnCompleteListener { onDone() }
    }
}
