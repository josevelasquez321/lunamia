@file:OptIn(ExperimentalMaterial3Api::class)

package lunamia.gestion

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private fun Context.copy(label: String, text: String) {
    val clipboard = getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(this, "$label copiado", Toast.LENGTH_SHORT).show()
}

private fun Context.launch(intent: Intent) {
    try {
        startActivity(intent)
    } catch (error: ActivityNotFoundException) {
        Toast.makeText(this, "No hay una app instalada para abrir esto", Toast.LENGTH_SHORT).show()
    }
}

private fun Context.sendEmail(order: StoreOrder) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(order.email))
        .putExtra(Intent.EXTRA_SUBJECT, order.emailSubject())
        .putExtra(Intent.EXTRA_TEXT, order.emailBody())
    launch(intent)
}

private fun Context.openWhatsapp(order: StoreOrder) {
    val url = "https://wa.me/${whatsappNumber(order.phone)}?text=${Uri.encode(order.whatsappMessage())}"
    launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

private fun Context.callPhone(order: StoreOrder) {
    launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.phone}")))
}

private fun Context.shareOrder(order: StoreOrder) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, order.summaryText())
    launch(Intent.createChooser(send, "Compartir pedido"))
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
fun MessageScreen(title: String, body: String, actionLabel: String, onAction: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(28.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun NotAuthorizedScreen(deviceId: String, onRetry: () -> Unit) {
    val context = LocalContext.current
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(28.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Este teléfono aún no está autorizado",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Para proteger los datos de tus clientas, solo los teléfonos autorizados pueden ver los pedidos. " +
                    "Copia este código y pégalo en las reglas de Firestore (consola de Firebase → Firestore Database → " +
                    "Reglas). Después toca Reintentar. Solo hay que hacerlo una vez.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                SelectionContainer {
                    Text(
                        deviceId,
                        modifier = Modifier.padding(16.dp),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Button(onClick = { context.copy("Código", deviceId) }, modifier = Modifier.fillMaxWidth()) {
                Text("Copiar código")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Reintentar") }
        }
    }
}

@Composable
fun StatusBadge(status: String, label: String) {
    val color = statusColor(status)
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.14f)) {
        Text(
            label,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun OrdersListScreen(
    orders: List<StoreOrder>?,
    filter: OrderFilter,
    onFilterChange: (OrderFilter) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpen: (StoreOrder) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pedidos Lunamia", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrderFilter.entries.forEach { option ->
                    FilterChip(
                        selected = option == filter,
                        onClick = { onFilterChange(option) },
                        label = { Text(option.label) },
                    )
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Buscar por nombre, número, correo…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
            )
            when {
                orders == null -> LoadingScreen()
                else -> {
                    val visible = orders.filter { it.matches(query) }
                    if (visible.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (orders.isEmpty()) "No hay pedidos en esta lista." else "Ningún pedido coincide con la búsqueda.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item {
                                val total = visible.sumOf { it.totalClp }
                                Text(
                                    "${visible.size} pedido(s) · ${clp(total)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            items(visible, key = { it.id }) { order ->
                                OrderCard(order = order, onClick = { onOpen(order) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderCard(order: StoreOrder, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    order.number,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                StatusBadge(order.status, order.statusLabel)
            }
            Text(
                formatDate(order.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(order.name.ifBlank { order.email }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "${order.itemCount} producto(s) · ${clp(order.totalClp)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                order.destination,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun OrderDetailScreen(order: StoreOrder, onBack: () -> Unit) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(order.number, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { context.shareOrder(order) }) {
                        Icon(Icons.Filled.Share, contentDescription = "Compartir pedido")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(order.status, order.statusLabel)
                Spacer(Modifier.size(10.dp))
                Text(formatDate(order.createdAt), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Button(
                onClick = { context.copy("Datos de envío", order.shippingText()) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Copiar datos de envío") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ActionButton("Correo", Icons.Filled.Email, Modifier.weight(1f), enabled = order.email.isNotBlank()) {
                    context.sendEmail(order)
                }
                ActionButton("WhatsApp", Icons.Filled.Send, Modifier.weight(1f), enabled = order.phone.isNotBlank()) {
                    context.openWhatsapp(order)
                }
                ActionButton("Llamar", Icons.Filled.Call, Modifier.weight(1f), enabled = order.phone.isNotBlank()) {
                    context.callPhone(order)
                }
            }

            Section("Cliente") {
                InfoRow("Nombre", order.name)
                InfoRow("RUT", order.rut)
                InfoRow("Correo", order.email)
                InfoRow("Teléfono", order.phone)
            }

            Section("Envío") {
                InfoRow("Método", order.shippingLabel.ifBlank { if (order.isPickup) "Retiro en tienda" else "Despacho" }, copyable = false)
                if (!order.isPickup) {
                    InfoRow("Dirección", order.streetLine)
                    InfoRow("Comuna", order.comuna)
                    InfoRow("Región", order.regionName)
                    InfoRow("Referencia", order.notes)
                }
                InfoRow("N° de seguimiento", order.trackingNumber)
            }

            Section("Productos") {
                order.lines.forEachIndexed { index, line ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("${line.qty} × ${line.title}", fontWeight = FontWeight.Medium)
                            if (line.description.isNotBlank()) {
                                Text(line.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(clp(line.totalClp))
                    }
                }
            }

            Section("Pago") {
                AmountRow("Subtotal", order.subtotalClp)
                if (order.discountClp > 0) {
                    AmountRow(if (order.couponCode.isNotBlank()) "Descuento (${order.couponCode})" else "Descuento", -order.discountClp)
                }
                AmountRow("Envío", order.shippingClp)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                AmountRow("Total pagado", order.totalClp, bold = true)
                Spacer(Modifier.height(8.dp))
                InfoRow("Medio de pago", order.paymentProvider, copyable = false)
                InfoRow("Referencia de pago", order.paymentReference)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ActionButton(label: String, icon: ImageVector, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, copyable: Boolean = true) {
    if (value.isBlank()) return
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectionContainer { Text(value, style = MaterialTheme.typography.bodyLarge) }
        }
        if (copyable) {
            TextButton(onClick = { context.copy(label, value) }) { Text("Copiar") }
        }
    }
}

@Composable
private fun AmountRow(label: String, amount: Long, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(
            if (amount < 0) "−${clp(-amount)}" else clp(amount),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
