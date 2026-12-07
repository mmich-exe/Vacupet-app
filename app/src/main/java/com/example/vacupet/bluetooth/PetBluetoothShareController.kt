package com.example.vacupet.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PetBluetoothShareState(
    val adapterAvailable: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val pairedDevices: List<BluetoothDevice> = emptyList(),
    val listening: Boolean = false,
    val connecting: Boolean = false,
    val connectedDeviceName: String? = null,
    val receivedPet: PetSharePayload? = null,
    val errorMessage: String? = null
) {
    val connected: Boolean get() = connectedDeviceName != null
}

class PetBluetoothShareController(context: Context) {
    private val appContext = context.applicationContext
    private val adapter: BluetoothAdapter? =
        appContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutableState = MutableStateFlow(
        PetBluetoothShareState(adapterAvailable = adapter != null)
    )
    val state: StateFlow<PetBluetoothShareState> = mutableState.asStateFlow()

    @Volatile
    private var serverSocket: BluetoothServerSocket? = null

    @Volatile
    private var activeSocket: BluetoothSocket? = null

    @Volatile
    private var outputWriter: BufferedWriter? = null

    @Volatile
    private var stopping = false

    private var serverJob: Job? = null
    private var connectJob: Job? = null
    private val writeLock = Any()

    fun refreshPairedDevices() {
        scope.launch {
            try {
                requireConnectPermission()
                val currentAdapter = adapter
                    ?: throw IllegalStateException("Este teléfono no tiene Bluetooth.")
                val enabled = currentAdapter.isEnabled
                val devices = if (enabled) {
                    currentAdapter.bondedDevices.sortedBy { it.name ?: it.address }
                } else {
                    emptyList()
                }
                mutableState.update {
                    it.copy(
                        bluetoothEnabled = enabled,
                        pairedDevices = devices,
                        errorMessage = if (enabled) null else "Activa Bluetooth para ver los equipos vinculados."
                    )
                }
            } catch (_: SecurityException) {
                mutableState.update {
                    it.copy(errorMessage = "Falta el permiso Bluetooth para ver los equipos vinculados.")
                }
            } catch (exception: IllegalStateException) {
                mutableState.update { it.copy(errorMessage = exception.message) }
            }
        }
    }

    fun startReceiving() {
        if (serverJob?.isActive == true || state.value.connected) return
        stopping = false
        serverJob = scope.launch {
            var listener: BluetoothServerSocket? = null
            try {
                requireConnectPermission()
                val currentAdapter = requireEnabledAdapter()
                val server = currentAdapter.listenUsingRfcommWithServiceRecord(
                    SERVICE_NAME,
                    SERVICE_UUID
                )
                listener = server
                serverSocket = server
                mutableState.update { it.copy(listening = true, connecting = false, errorMessage = null) }
                val socket = server.accept()
                serverSocket = null
                server.close()
                listener = null
                attachAndRead(socket)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SecurityException) {
                showConnectionError("Falta el permiso Bluetooth para recibir fichas.")
            } catch (exception: IOException) {
                if (!stopping) showConnectionError("No se pudo recibir la conexión: ${exception.localizedMessage}")
            } catch (exception: IllegalStateException) {
                showConnectionError(exception.message ?: "No se pudo iniciar la recepción Bluetooth.")
            } finally {
                runCatching { listener?.close() }
                serverSocket = null
                if (!state.value.connected) {
                    mutableState.update { it.copy(listening = false, connecting = false) }
                }
            }
        }
    }

    fun connectTo(device: BluetoothDevice) {
        if (connectJob?.isActive == true || state.value.connected) return
        stopping = false
        connectJob = scope.launch {
            var socket: BluetoothSocket? = null
            try {
                requireConnectPermission()
                requireEnabledAdapter()
                socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                activeSocket = socket
                mutableState.update { it.copy(connecting = true, errorMessage = null) }
                socket.connect()
                attachAndRead(socket)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SecurityException) {
                showConnectionError("Falta el permiso Bluetooth para conectar.")
            } catch (exception: IOException) {
                if (!stopping) showConnectionError("No se pudo conectar: ${exception.localizedMessage}")
            } catch (exception: IllegalStateException) {
                showConnectionError(exception.message ?: "No se pudo iniciar la conexión Bluetooth.")
            } finally {
                if (socket != null && activeSocket === socket) closeActiveSocket(socket)
                mutableState.update { it.copy(connecting = false) }
            }
        }
    }

    fun sendPet(mascota: com.example.vacupet.data.Mascota) {
        scope.launch {
            try {
                val writer = outputWriter
                    ?: throw IllegalStateException("Conecta primero con el otro teléfono.")
                synchronized(writeLock) {
                    writer.write(PetSharePayload.fromMascota(mascota).toJsonLine())
                    writer.newLine()
                    writer.flush()
                }
                mutableState.update { it.copy(errorMessage = null) }
            } catch (exception: IOException) {
                mutableState.update { it.copy(errorMessage = "No se pudo enviar la ficha: ${exception.localizedMessage}") }
            } catch (exception: IllegalStateException) {
                mutableState.update { it.copy(errorMessage = exception.message) }
            }
        }
    }

    fun clearReceivedPet() {
        mutableState.update { it.copy(receivedPet = null) }
    }

    fun disconnect() {
        stopping = true
        runCatching { serverSocket?.close() }
        runCatching { activeSocket?.close() }
        serverJob?.cancel()
        connectJob?.cancel()
        serverSocket = null
        activeSocket = null
        outputWriter = null
        mutableState.update {
            it.copy(
                listening = false,
                connecting = false,
                connectedDeviceName = null,
                receivedPet = null,
                errorMessage = null
            )
        }
    }

    fun close() {
        disconnect()
        scope.cancel()
    }

    private fun attachAndRead(socket: BluetoothSocket) {
        activeSocket = socket
        try {
            requireConnectPermission()
            outputWriter = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
            val device = socket.remoteDevice
            val name = device.name ?: device.address
            mutableState.update {
                it.copy(
                    listening = false,
                    connecting = false,
                    connectedDeviceName = name,
                    errorMessage = null
                )
            }
            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            while (!stopping) {
                val line = reader.readLine() ?: break
                val payload = PetSharePayload.fromJsonLine(line)
                if (payload == null) {
                    mutableState.update { it.copy(errorMessage = "Se recibió una ficha de mascota no válida.") }
                } else {
                    mutableState.update { it.copy(receivedPet = payload, errorMessage = null) }
                }
            }
        } finally {
            closeActiveSocket(socket)
            if (!stopping) {
                mutableState.update { it.copy(errorMessage = "La conexión Bluetooth se cerró.") }
            }
        }
    }

    private fun closeActiveSocket(socket: BluetoothSocket) {
        runCatching { socket.close() }
        if (activeSocket === socket) {
            activeSocket = null
            outputWriter = null
            mutableState.update {
                it.copy(connectedDeviceName = null, connecting = false, listening = false)
            }
        }
    }

    private fun showConnectionError(message: String) {
        mutableState.update {
            it.copy(
                listening = false,
                connecting = false,
                connectedDeviceName = null,
                errorMessage = message
            )
        }
    }

    private fun requireEnabledAdapter(): BluetoothAdapter {
        val currentAdapter = adapter
            ?: throw IllegalStateException("Este teléfono no tiene Bluetooth.")
        if (!currentAdapter.isEnabled) {
            throw IllegalStateException("Activa Bluetooth antes de conectar.")
        }
        return currentAdapter
    }

    private fun requireConnectPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("BLUETOOTH_CONNECT no está concedido.")
        }
    }

    companion object {
        const val SERVICE_NAME = "VacuPet Ficha de mascota"
        val SERVICE_UUID: UUID = UUID.fromString("6b8f4b52-43ea-4f58-9ed1-87f0d7c09312")
    }
}
