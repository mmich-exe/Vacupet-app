package com.example.vacupet.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vacupet.bluetooth.PetBluetoothShareController
import com.example.vacupet.bluetooth.PetSharePayload
import com.example.vacupet.components.FondoDegradado
import com.example.vacupet.components.VacuTopBar
import com.example.vacupet.data.Mascota
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompartirMascotaScreen(
    mascotas: List<Mascota>,
    mascotaInicialId: Int?,
    onImportar: (PetSharePayload, (Boolean, String?) -> Unit) -> Unit,
    onCrearMascota: () -> Unit,
    onVolver: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val controller = remember { PetBluetoothShareController(context.applicationContext) }
    val bluetooth by controller.state.collectAsStateWithLifecycle()
    val hasBluetoothPermission = tienePermisoBluetooth()
    var selectedPetId by rememberSaveable { mutableStateOf(mascotaInicialId ?: -1) }
    var petMenuExpanded by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) controller.refreshPairedDevices()
        else scope.launch {
            snackbarHost.showSnackbar("Concede Dispositivos cercanos para compartir fichas por Bluetooth.")
        }
    }
    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        controller.refreshPairedDevices()
    }

    LaunchedEffect(Unit) {
        if (hasBluetoothPermission) controller.refreshPairedDevices()
    }
    LaunchedEffect(mascotas, mascotaInicialId) {
        if (mascotaInicialId != null && mascotas.any { it.id == mascotaInicialId }) {
            selectedPetId = mascotaInicialId
        } else if (mascotas.none { it.id == selectedPetId }) {
            selectedPetId = mascotas.firstOrNull()?.id ?: -1
        }
    }
    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    val selectedPet = mascotas.firstOrNull { it.id == selectedPetId }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = { VacuTopBar(titulo = "Compartir ficha de mascota", onVolver = onVolver) }
    ) { padding ->
        FondoDegradado(Modifier.padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Envía una ficha a otro teléfono cercano o recibe una ficha de una persona de confianza. La conexión es directa y no utiliza Internet.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Conectar teléfono", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        when {
                            !bluetooth.adapterAvailable -> Text(
                                "Este teléfono no cuenta con Bluetooth clásico.",
                                color = MaterialTheme.colorScheme.error
                            )
                            !hasBluetoothPermission -> Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                    } else {
                                        controller.refreshPairedDevices()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Conceder permiso Bluetooth") }
                            !bluetooth.bluetoothEnabled -> Button(
                                onClick = {
                                    enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Activar Bluetooth") }
                            else -> {
                                Text(
                                    when {
                                        bluetooth.connected -> "Conectado a ${bluetooth.connectedDeviceName}"
                                        bluetooth.connecting -> "Conectando…"
                                        bluetooth.listening -> "Esperando conexión de otro teléfono…"
                                        else -> "Vincula los teléfonos desde Ajustes antes de conectarlos."
                                    },
                                    color = if (bluetooth.connected) Color(0xFF1B5E20) else Color.Gray,
                                    fontWeight = if (bluetooth.connected) FontWeight.Bold else FontWeight.Normal
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = controller::startReceiving,
                                        enabled = !bluetooth.connected && !bluetooth.listening && !bluetooth.connecting,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Esperar ficha") }
                                    OutlinedButton(
                                        onClick = controller::disconnect,
                                        enabled = bluetooth.connected || bluetooth.listening || bluetooth.connecting,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Desconectar") }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Teléfonos vinculados", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = controller::refreshPairedDevices) {
                                        androidx.compose.material3.Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Actualizar teléfonos"
                                        )
                                        Text("Actualizar")
                                    }
                                }
                                if (bluetooth.pairedDevices.isEmpty()) {
                                    Text("No hay teléfonos vinculados. Abre Ajustes → Bluetooth para vincularlos.")
                                } else {
                                    bluetooth.pairedDevices.forEach { device ->
                                        val name = try {
                                            device.name ?: "Teléfono sin nombre"
                                        } catch (_: SecurityException) {
                                            "Teléfono vinculado"
                                        }
                                        OutlinedButton(
                                            onClick = { controller.connectTo(device) },
                                            enabled = !bluetooth.connected && !bluetooth.connecting,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Conectar a $name (${device.address})") }
                                    }
                                }
                            }
                        }
                        bluetooth.errorMessage?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Enviar una ficha", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (mascotas.isEmpty()) {
                            Text("Primero registra una mascota para compartir su ficha.")
                            OutlinedButton(onClick = onCrearMascota, modifier = Modifier.fillMaxWidth()) {
                                Text("Registrar mascota")
                            }
                        } else {
                            ExposedDropdownMenuBox(
                                expanded = petMenuExpanded,
                                onExpandedChange = { petMenuExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = selectedPet?.nombre ?: "Selecciona una mascota",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Mascota") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(petMenuExpanded) },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = petMenuExpanded,
                                    onDismissRequest = { petMenuExpanded = false }
                                ) {
                                    mascotas.forEach { mascota ->
                                        DropdownMenuItem(
                                            text = { Text("${mascota.nombre} · ${mascota.especie}") },
                                            onClick = {
                                                selectedPetId = mascota.id
                                                petMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    selectedPet?.let(controller::sendPet)
                                },
                                enabled = bluetooth.connected && selectedPet != null,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Enviar ficha por Bluetooth") }
                            Text(
                                "Se comparten nombre, especie, cumpleaños, vacunas e información adicional. La foto no se transfiere.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                    }
                }

                bluetooth.receivedPet?.let { received ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Ficha recibida", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${received.nombre} · ${received.especie}")
                            Text("Cumpleaños: ${received.cumpleanos.ifBlank { "No registrado" }}")
                            Text("Vacunas: ${received.vacunas.ifBlank { "No registradas" }}")
                            Text("Información: ${received.infoExtra.ifBlank { "Sin información adicional" }}")
                            Button(
                                onClick = {
                                    onImportar(received) { success, message ->
                                        scope.launch {
                                            snackbarHost.showSnackbar(
                                                message ?: if (success) {
                                                    "Ficha agregada a tus mascotas."
                                                } else {
                                                    "No se pudo guardar la ficha."
                                                }
                                            )
                                            if (success) controller.clearReceivedPet()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Agregar a mis mascotas") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun tienePermisoBluetooth(): Boolean {
    val context = LocalContext.current
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
}
