package com.example.pinning

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.pinning.network.NetworkModule
import com.example.pinning.network.NetworkResult
import com.example.pinning.repository.PostRepository
import com.example.pinning.viewmodel.MainViewModel
import com.example.pinning.viewmodel.MainViewModelFactory
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.CertificatePinner
import okhttp3.OkHttpClient

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
fun MainScreen() {
    val scope = rememberCoroutineScope()
    var pinningMode by remember { mutableStateOf<PinningMode?>(null) }
    var currentRepository by remember { mutableStateOf<PostRepository?>(null) }
    var configVersion by remember { mutableIntStateOf(0) }
    var discoveredPins by remember { mutableStateOf<List<String>>(emptyList()) }
    var isDiscovering by remember { mutableStateOf(false) }
    var discoveryError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pinningMode, configVersion) {
        if (pinningMode == null) return@LaunchedEffect

        Log.d("MainScreen", " Configurando modo: $pinningMode")

        // Limpiar estado anterior
        currentRepository = null

        // ✅ Esperar más tiempo para asegurar limpieza completa
        kotlinx.coroutines.delay(200)

        // Resetear NetworkModule
        NetworkModule.reset()
        NetworkModule.usePinning = true

        when (pinningMode) {
            PinningMode.FAKE_PINS -> {
                Log.d("MainScreen", " Configurando con PINS FALSOS")
                Log.d("MainScreen", "   Pin falso: sha256/AAAA...")
                NetworkModule.discoveredPins = listOf(
                    "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
                )
            }
            PinningMode.REAL_PINS -> {
                Log.d("MainScreen", " Configurando con PINS REALES")
                if (discoveredPins.isNotEmpty()) {
                    NetworkModule.discoveredPins = discoveredPins
                    Log.d("MainScreen", "   Usando ${discoveredPins.size} pins descubiertos:")
                    discoveredPins.forEachIndexed { index, pin ->
                        Log.d("MainScreen", "   [$index] $pin")
                    }
                } else {
                    Log.e("MainScreen", "    ERROR: No hay pins descubiertos!")
                }
            }
            null -> {}
        }

        Log.d("MainScreen", "Estado configurado en NetworkModule:")
        Log.d("MainScreen", "   - usePinning: ${NetworkModule.usePinning}")
        Log.d("MainScreen", "   - discoveredPins: ${NetworkModule.discoveredPins}")

        // ✅ Crear nuevo cliente y repository
        Log.d("MainScreen", " Creando NUEVO cliente HTTP...")
        val apiService = NetworkModule.recreateClient()
        Log.d("MainScreen", " Creando NUEVO repository...")
        currentRepository = PostRepository(apiService)

        Log.d("MainScreen", "✅ Repository creado para modo: $pinningMode")
        Log.d("MainScreen", "=".repeat(50))
    }

    val repository = currentRepository

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = "Certificate Pinning",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Card de descubrimiento
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (discoveredPins.isEmpty())
                    MaterialTheme.colorScheme.tertiaryContainer
                else
                    MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (discoveredPins.isEmpty()) " PASO 1: Descubrir Pins" else " Pins Descubiertos",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (discoveredPins.isEmpty()) {
                    Text(
                        text = "Primero debes descubrir los pins reales del servidor",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            isDiscovering = true
                            discoveryError = null
                            scope.launch {
                                try {
                                    val result = discoverPinsFromServer()
                                    discoveredPins = result.pins
                                    discoveryError = if (result.pins.isEmpty()) result.message else null
                                    Log.d("MainScreen", " Pins descubiertos: ${result.pins}")
                                } catch (e: Exception) {
                                    discoveryError = "Error: ${e.message}"
                                    Log.e("MainScreen", " Error descubriendo pins", e)
                                } finally {
                                    isDiscovering = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isDiscovering
                    ) {
                        if (isDiscovering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (isDiscovering) "Descubriendo..." else "Descubrir Pins del Servidor")
                    }

                    discoveryError?.let { error ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = " $error",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Text(
                        text = " Pins encontrados (${discoveredPins.size}):",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    discoveredPins.forEachIndexed { index, pin ->
                        Text(
                            text = "${index + 1}. $pin",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Indicador de modo actual
        pinningMode?.let { mode ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = when (mode) {
                        PinningMode.FAKE_PINS -> MaterialTheme.colorScheme.errorContainer
                        PinningMode.REAL_PINS -> MaterialTheme.colorScheme.primaryContainer
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when (mode) {
                            PinningMode.FAKE_PINS -> "MODO: PINS FALSOS"
                            PinningMode.REAL_PINS -> "MODO: PINS CORRECTOS"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = when (mode) {
                            PinningMode.FAKE_PINS -> "Esta petición FALLARÁ"
                            PinningMode.REAL_PINS -> "Esta petición FUNCIONARÁ"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Botones para cambiar de modo
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    configVersion++
                    pinningMode = PinningMode.FAKE_PINS
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                enabled = discoveredPins.isNotEmpty()
            ) {
                Text(" Usar Pins FALSOS (Fallará)")
            }

            Button(
                onClick = {
                    configVersion++
                    pinningMode = PinningMode.REAL_PINS
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                enabled = discoveredPins.isNotEmpty()
            ) {
                Text(" Usar Pins CORRECTOS (Funcionará)")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(24.dp))

        // Mostrar resultado de la petición
        repository?.let { repo ->
            pinningMode?.let { mode ->
                val timestamp = remember(mode, configVersion) { System.currentTimeMillis() }
                val viewModelKey = "${mode.name}_${configVersion}_$timestamp"

                val viewModel: MainViewModel = viewModel(
                    factory = MainViewModelFactory(repo),
                    key = viewModelKey
                )

                val postState by viewModel.postState.collectAsState()

                when (postState) {
                    is NetworkResult.Loading -> {
                        CircularProgressIndicator()
                        Text(
                            text = "Realizando petición...",
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    }

                    is NetworkResult.Success -> {
                        val post = (postState as NetworkResult.Success).data
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "¡Conexión Exitosa!",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Título: ${post.title}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Body: ${post.body.take(100)}...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "UserID: ${post.userId} | PostID: ${post.id}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    is NetworkResult.Error -> {
                        val error = (postState as NetworkResult.Error).message
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = " Pinning Falló",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = " Esto es esperado cuando usas pins falsos. El certificado del servidor no coincide con el pin configurado.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { viewModel.fetchPost() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(" Hacer Petición")
                }

                LaunchedEffect(viewModel, configVersion, mode) {
                    kotlinx.coroutines.delay(50)
                    viewModel.fetchPost()
                }
            }
        }

        if (repository == null && discoveredPins.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = " Selecciona un modo arriba",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

data class DiscoveryResult(
    val message: String,
    val pins: List<String>
)

suspend fun discoverPinsFromServer(): DiscoveryResult = withContext(Dispatchers.IO) {
    try {
        Log.d("DiscoverPins", " Iniciando descubrimiento...")
        val client = OkHttpClient.Builder()
            .certificatePinner(
                CertificatePinner.Builder()
                    .add("jsonplaceholder.typicode.com", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
                    .build()
            )
            .build()

        val request = okhttp3.Request.Builder()
            .url("https://jsonplaceholder.typicode.com/posts/1")
            .build()

        client.newCall(request).execute()
        DiscoveryResult("No se capturó la excepción esperada", emptyList())
    } catch (e: javax.net.ssl.SSLPeerUnverifiedException) {
        val message = e.message ?: "Error desconocido"
        Log.d("DiscoverPins", " Excepción capturada")
        Log.d("DiscoverPins", "Mensaje completo: $message")

        // Extraer pins usando regex
        val regex = "sha256/([A-Za-z0-9+/=]+)".toRegex()
        val pins = regex.findAll(message).map { it.value }.toList()

        Log.d("DiscoverPins", " Pins extraídos: $pins")
        Log.d("DiscoverPins", "Cantidad: ${pins.size}")

        pins.forEachIndexed { index, pin ->
            Log.d("DiscoverPins", "   Pin $index: $pin")
        }

        DiscoveryResult(message, pins)
    } catch (e: Exception) {
        Log.e("DiscoverPins", " Error inesperado: ${e.message}", e)
        DiscoveryResult("Error inesperado: ${e.localizedMessage}", emptyList())
    }
}

enum class PinningMode {
    FAKE_PINS,
    REAL_PINS
}