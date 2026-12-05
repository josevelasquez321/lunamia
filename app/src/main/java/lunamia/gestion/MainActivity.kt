package lunamia.gestion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LunamiaTheme {
                GestionApp()
            }
        }
    }
}

@Composable
fun GestionApp() {
    var deviceId by remember { mutableStateOf(Firebase.auth.currentUser?.uid) }
    var connectionError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(attempt) {
        if (deviceId == null) {
            connectionError = null
            Firebase.auth.signInAnonymously()
                .addOnSuccessListener { deviceId = it.user?.uid }
                .addOnFailureListener { connectionError = it.message ?: "Error desconocido" }
        }
    }

    val id = deviceId
    when {
        connectionError != null -> MessageScreen(
            title = "No se pudo conectar",
            body = "Revisa que el teléfono tenga internet y que en Firebase esté activado el acceso " +
                "Anónimo (Authentication → Método de acceso → Anónimo).\n\nDetalle: $connectionError",
            actionLabel = "Reintentar",
            onAction = { attempt++ },
        )
        id == null -> LoadingScreen()
        else -> OrdersFlow(id)
    }
}

@Composable
fun OrdersFlow(deviceId: String) {
    var filter by rememberSaveable { mutableStateOf(OrderFilter.PENDING) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var orders by remember { mutableStateOf<List<StoreOrder>?>(null) }
    var notAuthorized by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(filter, attempt) {
        orders = null
        notAuthorized = false
        loadError = null
        val registration = listenToOrders(
            filter = filter,
            onData = {
                orders = it
                notAuthorized = false
                loadError = null
            },
            onError = { error ->
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    notAuthorized = true
                } else {
                    loadError = error.message ?: "Error desconocido"
                }
            },
        )
        onDispose { registration.remove() }
    }

    val selected = orders?.firstOrNull { it.id == selectedId }
    when {
        notAuthorized -> NotAuthorizedScreen(deviceId = deviceId, onRetry = { attempt++ })
        loadError != null -> MessageScreen(
            title = "No se pudieron cargar los pedidos",
            body = loadError.orEmpty(),
            actionLabel = "Reintentar",
            onAction = { attempt++ },
        )
        selected != null -> {
            BackHandler { selectedId = null }
            OrderDetailScreen(order = selected, onBack = { selectedId = null })
        }
        else -> OrdersListScreen(
            orders = orders,
            filter = filter,
            onFilterChange = { filter = it },
            query = query,
            onQueryChange = { query = it },
            onOpen = { selectedId = it.id },
        )
    }
}
