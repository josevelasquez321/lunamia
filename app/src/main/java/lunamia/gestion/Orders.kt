package lunamia.gestion

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val chile: Locale = Locale.forLanguageTag("es-CL")

val STATUS_LABELS = mapOf(
    "pendiente_pago" to "Pendiente de pago",
    "pagado" to "Pagado",
    "preparando" to "En preparación",
    "despachado" to "Despachado",
    "entregado" to "Entregado",
    "cancelado" to "Cancelado",
)

val REGIONS = mapOf(
    "AP" to "Arica y Parinacota", "TA" to "Tarapacá", "AN" to "Antofagasta", "AT" to "Atacama",
    "CO" to "Coquimbo", "VS" to "Valparaíso", "RM" to "Metropolitana de Santiago",
    "LI" to "Libertador General Bernardo O'Higgins", "ML" to "Maule", "NB" to "Ñuble", "BI" to "Biobío",
    "AR" to "La Araucanía", "LR" to "Los Ríos", "LL" to "Los Lagos",
    "AI" to "Aysén del General Carlos Ibáñez del Campo", "MA" to "Magallanes y de la Antártica Chilena",
)

data class OrderLine(
    val title: String,
    val color: String,
    val size: String,
    val qty: Long,
    val unitPriceClp: Long,
) {
    val totalClp: Long get() = qty * unitPriceClp
    val description: String
        get() = listOf(color, size.takeIf { it.isNotBlank() }?.let { "talla $it" }.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(", ")
}

data class StoreOrder(
    val id: String,
    val number: String,
    val createdAt: Date?,
    val status: String,
    val name: String,
    val email: String,
    val phone: String,
    val rut: String,
    val street: String,
    val streetNumber: String,
    val apartment: String,
    val comuna: String,
    val regionCode: String,
    val notes: String,
    val shippingMethod: String,
    val shippingLabel: String,
    val trackingNumber: String,
    val lines: List<OrderLine>,
    val subtotalClp: Long,
    val discountClp: Long,
    val shippingClp: Long,
    val totalClp: Long,
    val couponCode: String,
    val paymentProvider: String,
    val paymentStatus: String,
    val paymentReference: String,
) {
    val isPickup: Boolean get() = shippingMethod == "retiro"
    val regionName: String get() = REGIONS[regionCode] ?: regionCode
    val statusLabel: String get() = STATUS_LABELS[status] ?: status
    val itemCount: Long get() = lines.sumOf { it.qty }
    val firstName: String get() = name.trim().substringBefore(" ").ifBlank { "" }
    val streetLine: String
        get() = listOf("$street $streetNumber".trim(), apartment.trim())
            .filter { it.isNotBlank() }
            .joinToString(", ")
    val destination: String
        get() = if (isPickup) "Retiro en tienda" else listOf(comuna, regionName).filter { it.isNotBlank() }.joinToString(", ")

    fun matches(query: String): Boolean {
        if (query.isBlank()) return true
        val needle = query.trim().lowercase(chile)
        return listOf(number, name, email, phone, comuna, rut).any { it.lowercase(chile).contains(needle) }
    }
}

enum class OrderFilter(val label: String) {
    PENDING("Por despachar"),
    SHIPPED("Despachados"),
    ALL("Todos"),
}

private fun DocumentSnapshot.text(field: String): String = (get(field) as? String).orEmpty()

private fun DocumentSnapshot.number(field: String): Long = (get(field) as? Number)?.toLong() ?: 0L

private fun DocumentSnapshot.map(field: String): Map<*, *> = get(field) as? Map<*, *> ?: emptyMap<String, Any>()

private fun Map<*, *>.text(key: String): String = (this[key] as? String).orEmpty()

private fun Map<*, *>.number(key: String): Long = (this[key] as? Number)?.toLong() ?: 0L

fun DocumentSnapshot.toStoreOrder(): StoreOrder {
    val contact = map("contact")
    val address = map("shipping_address")
    val payment = map("payment")
    val lines = (get("items") as? List<*>).orEmpty()
        .filterIsInstance<Map<*, *>>()
        .map { OrderLine(it.text("title"), it.text("color"), it.text("size"), it.number("qty"), it.number("unit_price_clp")) }
    return StoreOrder(
        id = id,
        number = text("order_number").ifBlank { id },
        createdAt = (get("created_at") as? Timestamp)?.toDate(),
        status = text("status"),
        name = contact.text("name"),
        email = contact.text("email").ifBlank { text("guest_email") },
        phone = contact.text("phone"),
        rut = contact.text("rut"),
        street = address.text("street"),
        streetNumber = address.text("number"),
        apartment = address.text("apartment"),
        comuna = address.text("comuna"),
        regionCode = address.text("region"),
        notes = address.text("notes"),
        shippingMethod = text("shipping_method"),
        shippingLabel = text("shipping_label"),
        trackingNumber = text("tracking_number"),
        lines = lines,
        subtotalClp = number("subtotal_clp"),
        discountClp = number("discount_clp"),
        shippingClp = number("shipping_clp"),
        totalClp = number("total_clp"),
        couponCode = text("coupon_code"),
        paymentProvider = payment.text("provider"),
        paymentStatus = payment.text("status"),
        paymentReference = payment.text("reference"),
    )
}

fun listenToOrders(
    filter: OrderFilter,
    onData: (List<StoreOrder>) -> Unit,
    onError: (FirebaseFirestoreException) -> Unit,
): ListenerRegistration {
    val orders = Firebase.firestore.collection("orders")
    val query = when (filter) {
        OrderFilter.PENDING -> orders.whereIn("status", listOf("pagado", "preparando"))
        OrderFilter.SHIPPED -> orders.whereIn("status", listOf("despachado", "entregado"))
        OrderFilter.ALL -> orders
    }.orderBy("created_at", Query.Direction.DESCENDING).limit(150)
    return query.addSnapshotListener { snapshot, error ->
        when {
            error != null -> onError(error)
            snapshot != null -> onData(snapshot.documents.map { it.toStoreOrder() })
        }
    }
}

private val clpFormat: NumberFormat = NumberFormat.getCurrencyInstance(chile).apply { maximumFractionDigits = 0 }

fun clp(amount: Long): String = clpFormat.format(amount)

fun formatDate(date: Date?): String = date?.let { SimpleDateFormat("dd-MM-yyyy HH:mm", chile).format(it) }.orEmpty()

fun whatsappNumber(phone: String): String {
    val digits = phone.filter { it.isDigit() }
    return when {
        digits.length == 9 && digits.startsWith("9") -> "56$digits"
        digits.length == 8 -> "569$digits"
        else -> digits
    }
}

fun StoreOrder.shippingText(): String = buildString {
    appendLine("Pedido $number")
    appendLine(name)
    if (rut.isNotBlank()) appendLine("RUT: $rut")
    if (phone.isNotBlank()) appendLine("Teléfono: $phone")
    if (email.isNotBlank()) appendLine("Correo: $email")
    if (isPickup) {
        appendLine("Retiro en tienda")
    } else {
        if (streetLine.isNotBlank()) appendLine(streetLine)
        appendLine(destination)
        if (notes.isNotBlank()) appendLine("Referencia: $notes")
    }
}.trim()

fun StoreOrder.linesText(): String = lines.joinToString("\n") { line ->
    val detail = line.description.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    "• ${line.qty} × ${line.title}$detail: ${clp(line.totalClp)}"
}

fun StoreOrder.summaryText(): String = buildString {
    appendLine(shippingText())
    appendLine()
    appendLine("Productos:")
    appendLine(linesText())
    appendLine()
    appendLine("Total pagado: ${clp(totalClp)}")
}.trim()

fun StoreOrder.emailSubject(): String = "Tu pedido $number en Lunamia"

fun StoreOrder.emailBody(): String = buildString {
    appendLine(if (firstName.isNotBlank()) "Hola $firstName," else "Hola,")
    appendLine()
    appendLine("¡Gracias por tu compra en Lunamia! Te escribimos por tu pedido $number.")
    appendLine()
    appendLine(linesText())
    appendLine()
    appendLine("Total pagado: ${clp(totalClp)}")
    if (trackingNumber.isNotBlank()) appendLine("Número de seguimiento: $trackingNumber")
    appendLine()
    appendLine("Saludos,")
    appendLine("Lunamia")
}.trim()

fun StoreOrder.whatsappMessage(): String =
    (if (firstName.isNotBlank()) "Hola $firstName" else "Hola") + ", te escribimos de Lunamia por tu pedido $number."
