package com.example.registroincidencias

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.registroincidencias.data.Incidencia
import com.example.registroincidencias.domain.CalculadoraTotales
import com.example.registroincidencias.domain.Totales
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executor
import java.util.Locale

private const val TAG = "RegistroIncidencias"
private const val PREFS_NAME = "permisos"
private const val CAMERA_ASKED = "camara_solicitada"
private const val LOCATION_ASKED = "ubicacion_solicitada"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "Aplicación iniciada")
        setContent { RegistroIncidenciasApp() }
    }
}

@Composable
private fun RegistroIncidenciasApp() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val preferences = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val cameraGranted = remember {
        mutableStateOf(hasPermission(context, Manifest.permission.CAMERA))
    }
    val locationGranted = remember {
        mutableStateOf(hasLocationPermission(context))
    }
    var cameraRejected by remember { mutableStateOf(false) }
    var locationRejected by remember { mutableStateOf(false) }
    var permissionDialog by remember { mutableStateOf<PermissionDialog?>(null) }
    var articulo by remember { mutableStateOf("Artículo de prueba") }
    var cantidad by remember { mutableStateOf("2") }
    var precio by remember { mutableStateOf("100") }
    var descuento by remember { mutableStateOf("10") }
    var totals by remember {
        mutableStateOf(CalculadoraTotales.calcular(2, 100.0, 10.0))
    }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var jsonDialog by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        imageUri = if (success) pendingCameraUri else null
        Log.d(TAG, "Resultado captura cámara: éxito=$success")
    }

    val openCamera = {
        val uri = prepareCameraUri(context)
        if (uri != null) {
            pendingCameraUri = uri
            Log.d(TAG, "Abriendo cámara")
            takePictureLauncher.launch(uri)
        }
    }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (hasPermission(context, Manifest.permission.CAMERA)) {
                    cameraGranted.value = true
                    cameraRejected = false
                }
                if (hasLocationPermission(context)) {
                    locationGranted.value = true
                    locationRejected = false
                }
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted.value = granted
        cameraRejected = !granted
        preferences.edit().putBoolean(CAMERA_ASKED, true).apply()
        Log.d(TAG, "Resultado permiso cámara: concedido=$granted")
        if (granted) openCamera()
        else permissionDialog = PermissionDialog(
            title = "Permiso de cámara rechazado",
            message = "Para tomar una foto, permite el acceso a la cámara en los ajustes de la aplicación."
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationGranted.value = granted
        locationRejected = !granted
        preferences.edit().putBoolean(LOCATION_ASKED, true).apply()
        Log.d(TAG, "Resultado permiso ubicación: concedido=$granted")
        if (granted) requestLocation(context, onLocation = { latitude = it.first; longitude = it.second }) {
            permissionDialog = it
        } else permissionDialog = PermissionDialog(
            title = "Permiso de ubicación rechazado",
            message = "Para obtener las coordenadas, permite el acceso a la ubicación en los ajustes de la aplicación."
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageUri = uri
            Log.d(TAG, "Imagen seleccionada con Photo Picker")
        }
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                modifier = Modifier.fillMaxSize().imePadding()
            ) { insets ->
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(insets)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val wide = maxWidth >= 600.dp
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 960.dp)
                            .padding(horizontal = if (wide) 32.dp else 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Registro de incidencia", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("Captura los datos del artículo y calcula el importe.", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (wide) {
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                FormCard(
                                    modifier = Modifier.weight(1f),
                                    articulo = articulo,
                                    onArticulo = { articulo = it },
                                    cantidad = cantidad,
                                    onCantidad = { cantidad = it },
                                    precio = precio,
                                    onPrecio = { precio = it },
                                    descuento = descuento,
                                    onDescuento = { descuento = it },
                                    error = validationError,
                                    onCalculate = {
                                        val calculated = calculateForm(articulo, cantidad, precio, descuento)
                                        if (calculated.first != null) {
                                            totals = calculated.first!!
                                            validationError = null
                                            Log.d(TAG, "Cálculo realizado: total=${totals.total}")
                                        } else validationError = calculated.second
                                    }
                                )
                                ActionsCard(
                                    modifier = Modifier.weight(1f),
                                    cameraEnabled = !cameraRejected,
                                    locationEnabled = !locationRejected,
                                    imageUri = imageUri,
                                    latitude = latitude,
                                    longitude = longitude,
                                    totals = totals,
                                    onCamera = {
                                        if (cameraGranted.value) openCamera()
                                        else if (cameraRejected) permissionDialog = PermissionDialog(
                                            "Permiso de cámara rechazado",
                                            "Activa el permiso de cámara desde los ajustes para volver a usar esta función."
                                        ) else cameraLauncher.launch(Manifest.permission.CAMERA)
                                        if (!cameraGranted.value && !cameraRejected) {
                                            preferences.edit().putBoolean(CAMERA_ASKED, true).apply()
                                            Log.d(TAG, "Solicitando permiso de cámara")
                                        }
                                    },
                                    onPickImage = {
                                        Log.d(TAG, "Abriendo Photo Picker")
                                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    onLocation = {
                                        if (locationGranted.value) requestLocation(context, onLocation = {
                                            latitude = it.first; longitude = it.second
                                        }) { permissionDialog = it }
                                        else if (locationRejected) permissionDialog = PermissionDialog(
                                            "Permiso de ubicación rechazado",
                                            "Activa el permiso de ubicación desde los ajustes para volver a usar esta función."
                                        ) else {
                                            preferences.edit().putBoolean(LOCATION_ASKED, true).apply()
                                            Log.d(TAG, "Solicitando permiso de ubicación")
                                            locationLauncher.launch(arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            ))
                                        }
                                    },
                                    onJson = {
                                        val form = calculateForm(articulo, cantidad, precio, descuento)
                                        val result = form.first
                                        if (result == null) validationError = form.second
                                        else {
                                            val record = Incidencia(
                                                articulo = articulo.trim(),
                                                cantidad = cantidad.toInt(),
                                                precioUnitario = precio.toDouble(),
                                                descuentoPorcentaje = descuento.toDouble(),
                                                subtotal = result.subtotal.toDouble(),
                                                descuento = result.descuento.toDouble(),
                                                iva = result.iva.toDouble(),
                                                total = result.total.toDouble(),
                                                imagenUri = imageUri?.toString(),
                                                latitud = latitude,
                                                longitud = longitude
                                            )
                                            jsonDialog = Json { prettyPrint = true }.encodeToString(record)
                                            Log.d(TAG, "JSON de incidencia preparado")
                                        }
                                    }
                                )
                            }
                        } else {
                            FormCard(
                                modifier = Modifier.fillMaxWidth(),
                                articulo = articulo,
                                onArticulo = { articulo = it },
                                cantidad = cantidad,
                                onCantidad = { cantidad = it },
                                precio = precio,
                                onPrecio = { precio = it },
                                descuento = descuento,
                                onDescuento = { descuento = it },
                                error = validationError,
                                onCalculate = {
                                    val calculated = calculateForm(articulo, cantidad, precio, descuento)
                                    if (calculated.first != null) {
                                        totals = calculated.first!!
                                        validationError = null
                                        Log.d(TAG, "Cálculo realizado: total=${totals.total}")
                                    } else validationError = calculated.second
                                }
                            )
                            ActionsCard(
                                modifier = Modifier.fillMaxWidth(),
                                cameraEnabled = !cameraRejected,
                                locationEnabled = !locationRejected,
                                imageUri = imageUri,
                                latitude = latitude,
                                longitude = longitude,
                                totals = totals,
                                onCamera = {
                                if (cameraGranted.value) openCamera()
                                    else if (cameraRejected) permissionDialog = PermissionDialog(
                                        "Permiso de cámara rechazado",
                                        "Activa el permiso de cámara desde los ajustes para volver a usar esta función."
                                    ) else {
                                        preferences.edit().putBoolean(CAMERA_ASKED, true).apply()
                                        Log.d(TAG, "Solicitando permiso de cámara")
                                        cameraLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                onPickImage = {
                                    Log.d(TAG, "Abriendo Photo Picker")
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                onLocation = {
                                    if (locationGranted.value) requestLocation(context, onLocation = {
                                        latitude = it.first; longitude = it.second
                                    }) { permissionDialog = it }
                                    else if (locationRejected) permissionDialog = PermissionDialog(
                                        "Permiso de ubicación rechazado",
                                        "Activa el permiso de ubicación desde los ajustes para volver a usar esta función."
                                    ) else {
                                        preferences.edit().putBoolean(LOCATION_ASKED, true).apply()
                                        Log.d(TAG, "Solicitando permiso de ubicación")
                                        locationLauncher.launch(arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        ))
                                    }
                                },
                                onJson = {
                                    val form = calculateForm(articulo, cantidad, precio, descuento)
                                    val result = form.first
                                    if (result == null) validationError = form.second
                                    else {
                                        val record = Incidencia(
                                            articulo = articulo.trim(),
                                            cantidad = cantidad.toInt(),
                                            precioUnitario = precio.toDouble(),
                                            descuentoPorcentaje = descuento.toDouble(),
                                            subtotal = result.subtotal.toDouble(),
                                            descuento = result.descuento.toDouble(),
                                            iva = result.iva.toDouble(),
                                            total = result.total.toDouble(),
                                            imagenUri = imageUri?.toString(),
                                            latitud = latitude,
                                            longitud = longitude
                                        )
                                        jsonDialog = Json { prettyPrint = true }.encodeToString(record)
                                        Log.d(TAG, "JSON de incidencia preparado")
                                    }
                                }
                            )
                        }
                        Text(
                            "Los permisos se solicitan únicamente al usar cada función.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }

    permissionDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { permissionDialog = null },
            title = { Text(dialog.title) },
            text = { Text(dialog.message) },
            confirmButton = {
                TextButton(onClick = {
                    permissionDialog = null
                    val intent = if (dialog.locationSettings) {
                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    } else Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                }) { Text("Ir a ajustes") }
            },
            dismissButton = {
                TextButton(onClick = { permissionDialog = null }) { Text("Cerrar") }
            }
        )
    }
    jsonDialog?.let { json ->
        AlertDialog(
            onDismissRequest = { jsonDialog = null },
            title = { Text("Incidencia en JSON") },
            text = {
                Text(
                    json,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = { TextButton(onClick = { jsonDialog = null }) { Text("Cerrar") } }
        )
    }
}

private data class PermissionDialog(
    val title: String,
    val message: String,
    val locationSettings: Boolean = false
)

@Composable
private fun FormCard(
    modifier: Modifier,
    articulo: String,
    onArticulo: (String) -> Unit,
    cantidad: String,
    onCantidad: (String) -> Unit,
    precio: String,
    onPrecio: (String) -> Unit,
    descuento: String,
    onDescuento: (String) -> Unit,
    error: String?,
    onCalculate: () -> Unit
) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Datos del artículo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = articulo,
                onValueChange = onArticulo,
                label = { Text("Nombre del artículo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = cantidad,
                    onValueChange = onCantidad,
                    label = { Text("Cantidad") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = precio,
                    onValueChange = onPrecio,
                    label = { Text("Precio unitario") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = descuento,
                onValueChange = onDescuento,
                label = { Text("Descuento (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Button(onClick = onCalculate, modifier = Modifier.fillMaxWidth()) { Text("Calcular total") }
        }
    }
}

@Composable
private fun ActionsCard(
    modifier: Modifier,
    cameraEnabled: Boolean,
    locationEnabled: Boolean,
    imageUri: Uri?,
    latitude: Double?,
    longitude: Double?,
    totals: Totales,
    onCamera: () -> Unit,
    onPickImage: () -> Unit,
    onLocation: () -> Unit,
    onJson: () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Resumen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            TotalRow("Subtotal", totals.subtotal.toPlainString())
            TotalRow("Descuento", "-${totals.descuento.toPlainString()}")
            TotalRow("IVA (16%)", totals.iva.toPlainString())
            TotalRow("Total", totals.total.toPlainString(), emphasize = true)
            Spacer(Modifier.size(2.dp))
            Button(onClick = onCamera, enabled = cameraEnabled, modifier = Modifier.fillMaxWidth()) {
                Text("Tomar foto")
            }
            OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
                Text("Elegir imagen")
            }
            OutlinedButton(onClick = onLocation, enabled = locationEnabled, modifier = Modifier.fillMaxWidth()) {
                Text("Obtener ubicación")
            }
            Button(onClick = onJson, modifier = Modifier.fillMaxWidth()) { Text("Ver JSON") }
            if (imageUri != null) Text("Imagen adjunta", style = MaterialTheme.typography.bodySmall)
            if (latitude != null && longitude != null) {
                Text(
                    "Lat: ${String.format(Locale.US, "%.6f", latitude)} · Lng: ${String.format(Locale.US, "%.6f", longitude)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun TotalRow(label: String, value: String, emphasize: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal)
        Text(
            "${'$'}$value",
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun hasPermission(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun hasLocationPermission(context: Context) =
    hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
        hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)

private fun prepareCameraUri(context: Context): Uri? {
    val pictures = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
    if (pictures == null) {
        Log.e(TAG, "No se pudo acceder al directorio de imágenes")
        return null
    }
    val directory = File(pictures, "incidencias").apply { mkdirs() }
    val photo = File(directory, "incidencia_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photo)
}

private fun requestLocation(
    context: Context,
    onLocation: (Pair<Double, Double>) -> Unit,
    onDialog: (PermissionDialog) -> Unit
) {
    if (!hasLocationPermission(context)) {
        onDialog(PermissionDialog(
            "Permiso de ubicación requerido",
            "Activa el permiso de ubicación en los ajustes de la aplicación."
        ))
        return
    }
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val provider = when {
        manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
        manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
        else -> null
    }
    if (provider == null) {
        Log.d(TAG, "Servicios de ubicación apagados")
        onDialog(PermissionDialog(
            "Ubicación desactivada",
            "Activa el GPS o los servicios de ubicación para obtener las coordenadas.",
            locationSettings = true
        ))
        return
    }
    try {
        Log.d(TAG, "Solicitando ubicación actual")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.getCurrentLocation(
                provider,
                CancellationSignal(),
                Executor { command -> Handler(Looper.getMainLooper()).post(command) }
            ) { location ->
                if (location != null) deliverLocation(location, onLocation)
                else Log.w(TAG, "No se obtuvo una ubicación disponible")
            }
        } else {
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, object : LocationListener {
                override fun onLocationChanged(location: Location) = deliverLocation(location, onLocation)
            }, context.mainLooper)
        }
    } catch (exception: SecurityException) {
        Log.e(TAG, "El permiso de ubicación dejó de estar disponible", exception)
        onDialog(PermissionDialog(
            "Permiso de ubicación requerido",
            "Vuelve a habilitar el permiso de ubicación en los ajustes de la aplicación."
        ))
    }
}

private fun deliverLocation(location: Location, onLocation: (Pair<Double, Double>) -> Unit) {
    Log.d(TAG, "Ubicación obtenida")
    onLocation(location.latitude to location.longitude)
}

private fun calculateForm(
    articulo: String,
    cantidad: String,
    precio: String,
    descuento: String
): Pair<Totales?, String?> {
    if (articulo.isBlank()) return null to "Escribe el nombre del artículo."
    val parsedQuantity = cantidad.toIntOrNull() ?: return null to "La cantidad debe ser un número entero."
    val parsedPrice = precio.toDoubleOrNull() ?: return null to "El precio debe ser numérico."
    val parsedDiscount = descuento.toDoubleOrNull() ?: return null to "El descuento debe ser numérico."
    return try {
        CalculadoraTotales.calcular(parsedQuantity, parsedPrice, parsedDiscount) to null
    } catch (exception: IllegalArgumentException) {
        null to (exception.message ?: "Revisa los datos ingresados.")
    }
}
