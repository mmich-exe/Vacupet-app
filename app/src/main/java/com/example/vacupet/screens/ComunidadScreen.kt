package com.example.vacupet.screens

import android.content.Intent
import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.vacupet.data.model.LostPetPost
import com.example.vacupet.viewmodel.CommunityViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComunidadScreen(
    viewModel: CommunityViewModel,
    onNavigateToCreate: () -> Unit,
    onBack: () -> Unit
) {
    val posts by viewModel.posts.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHost = remember { SnackbarHostState() }
    var mostrarConfiguracionFcm by rememberSaveable { mutableStateOf(false) }
    var fcmToken by remember { mutableStateOf<String?>(null) }
    var fcmError by remember { mutableStateOf<String?>(null) }
    var fcmCargando by remember { mutableStateOf(false) }
    var permisoNotificacionesConcedido by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cargarTokenFcm: () -> Unit = {
        scope.launch {
            fcmCargando = true
            fcmError = null
            try {
                fcmToken = FirebaseMessaging.getInstance().token.await()
            } catch (exception: Exception) {
                fcmError = "No se pudo obtener el token FCM: ${exception.localizedMessage ?: "verifica Firebase y la conexión"}"
            } finally {
                fcmCargando = false
            }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permisoNotificacionesConcedido = granted
        if (!granted) {
            scope.launch {
                snackbarHost.showSnackbar("Permite las notificaciones de VacuPet en Ajustes para ver los avisos.")
            }
        }
    }

    LaunchedEffect(Unit) { cargarTokenFcm() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            TopAppBar(
                title = { Text("Comunidad Vacupet") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { mostrarConfiguracionFcm = true }) {
                        Icon(Icons.Default.Key, contentDescription = "Configurar notificaciones FCM")
                    }
                    IconButton(onClick = { viewModel.loadPosts() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar publicaciones")
                    }

                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNavigateToCreate) {
                Icon(Icons.Default.Add, contentDescription = "Crear Aviso")
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isLoading && posts.isEmpty()) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (posts.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No hay avisos de mascotas perdidas publicados.", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onNavigateToCreate) {
                        Text("Publicar el primero")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(posts) { post ->
                        LostPetCard(
                            post = post,
                            currentUserId = currentUserId,
                            onDelete = {
                                viewModel.deletePost(post.id) { success ->
                                    // Handle delete feedback if needed
                                }
                            },
                            onOpenMap = { lat, lng ->
                                val gmmIntentUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(Mascota Perdida)")
                                val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                                context.startActivity(mapIntent)
                            }
                        )
                    }
                }
            }
        }
    }

    if (mostrarConfiguracionFcm) {
        AlertDialog(
            onDismissRequest = { mostrarConfiguracionFcm = false },
            title = { Text("Notificaciones de VacuPet") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Usa el token para enviarte un mensaje de prueba desde Firebase Console.")
                    if (fcmToken != null) {
                        SelectionContainer {
                            Text(
                                fcmToken.orEmpty(),
                                modifier = Modifier.heightIn(max = 100.dp).verticalScroll(rememberScrollState()),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(fcmToken.orEmpty()))
                                scope.launch { snackbarHost.showSnackbar("Token FCM copiado.") }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                            Text("Copiar token FCM")
                        }
                    } else {
                        Text(
                            if (fcmCargando) "Obteniendo token…" else fcmError.orEmpty(),
                            color = if (fcmError == null) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedButton(
                        onClick = cargarTokenFcm,
                        enabled = !fcmCargando,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Actualizar token") }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Text(
                            if (permisoNotificacionesConcedido) {
                                "Permiso de notificaciones concedido."
                            } else {
                                "Debes permitir notificaciones para ver los avisos."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!permisoNotificacionesConcedido) {
                            Button(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Permitir notificaciones") }
                        }
                    }
                    Text(
                        "En Firebase Console envía el mensaje de prueba “Laboratorio: revisar estación” a este token.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarConfiguracionFcm = false }) { Text("Listo") }
            }
        )
    }
}

@Composable
fun LostPetCard(
    post: LostPetPost,
    currentUserId: String,
    onDelete: () -> Unit,
    onOpenMap: (Double, Double) -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val dateStr = dateFormatter.format(Date(post.timestamp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (post.localPhotoUri.isNotBlank()) {
                AsyncImage(
                    model = post.localPhotoUri,
                    contentDescription = "Foto Mascota Perdida",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(MaterialTheme.shapes.medium),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            Text(text = post.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "Raza/Tipo: ${post.breedName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = post.description, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onOpenMap(post.latitude, post.longitude) }
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = "Ubicación", tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Ver ubicación GPS",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (post.userId == currentUserId) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar aviso", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Publicado por: ${post.userEmail} el $dateStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
