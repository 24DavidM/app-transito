package com.example.transitoapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.transitoapp.ui.theme.TransitoappTheme
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.android.gms.location.LocationServices
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TransitoappTheme {
                AccidentReportScreen()
            }
        }
    }
}

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun AccidentReportScreen() {
    val context = LocalContext.current

    // Permisos
    val cameraPermissionState = rememberMultiplePermissionsState(listOf(Manifest.permission.CAMERA))
    val locationPermissionsState = rememberMultiplePermissionsState(listOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    ))

    // Ubicación
    val fusedLocationProviderClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var locationText by remember { mutableStateOf<String?>(null) }

    // Imagen
    var hasImage by remember { mutableStateOf(false) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        hasImage = success
    }

    // Datos del formulario
    val accidentTypes = listOf(
        stringResource(id = R.string.choque),
        stringResource(id = R.string.colision),
        stringResource(id = R.string.atropello)
    )
    var expanded by remember { mutableStateOf(false) }
    var accidentType by remember { mutableStateOf(accidentTypes[0]) }
    var accidentDate by remember { mutableStateOf("") }
    var licensePlate by remember { mutableStateOf("") }
    var driverName by remember { mutableStateOf("") }
    var driverId by remember { mutableStateOf("") }
    var observations by remember { mutableStateOf("") }

    // Lanzar permisos al iniciar
    LaunchedEffect(locationPermissionsState, cameraPermissionState) {
        if (!locationPermissionsState.allPermissionsGranted) locationPermissionsState.launchMultiplePermissionRequest()
        if (!cameraPermissionState.allPermissionsGranted) cameraPermissionState.launchMultiplePermissionRequest()
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(id = R.string.accident_report_title)) }) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            // Dropdown de tipo de accidente
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = accidentType,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(id = R.string.accident_type)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor()
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    accidentTypes.forEach { type ->
                        DropdownMenuItem(
                            text = { Text(type) },
                            onClick = { accidentType = type; expanded = false }
                        )
                    }
                }
            }

            // Campos de texto
            OutlinedTextField(value = accidentDate, onValueChange = { accidentDate = it }, label = { Text(stringResource(id = R.string.accident_date)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = licensePlate, onValueChange = { licensePlate = it }, label = { Text(stringResource(id = R.string.license_plate)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = driverName, onValueChange = { driverName = it }, label = { Text(stringResource(id = R.string.driver_name)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = driverId, onValueChange = { driverId = it }, label = { Text(stringResource(id = R.string.driver_id)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = observations, onValueChange = { observations = it }, label = { Text(stringResource(id = R.string.observations)) }, modifier = Modifier.fillMaxWidth(), minLines = 3)

            // Ubicación
            Text(text = locationText ?: stringResource(id = R.string.location))
            Button(onClick = {
                if (locationPermissionsState.allPermissionsGranted) {
                    fusedLocationProviderClient.lastLocation.addOnSuccessListener { location ->
                        locationText = location?.let { "Lat: ${it.latitude}, Lon: ${it.longitude}" } ?: "No se pudo obtener la ubicación"
                    }
                }
            }) { Text("Obtener Ubicación GPS") }

            // Foto
            if (hasImage && imageUri != null) {
                val bitmap = imageUri?.let {
                    if (Build.VERSION.SDK_INT < 28) {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, it)
                    } else {
                        val source = ImageDecoder.createSource(context.contentResolver, it)
                        ImageDecoder.decodeBitmap(source)
                    }
                }
                bitmap?.let {
                    Image(bitmap = it.asImageBitmap(), contentDescription = "Foto capturada", modifier = Modifier.fillMaxWidth())
                }
            }
            Button(onClick = {
                if (cameraPermissionState.allPermissionsGranted) {
                    val file = File(context.externalCacheDir, "photo.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                    imageUri = uri
                    cameraLauncher.launch(uri)
                } else {
                    cameraPermissionState.launchMultiplePermissionRequest()
                }
            }) { Text(stringResource(id = R.string.photos)) }

            // Botón Guardar + vibración
            Button(
                onClick = {
                    vibrarTelefono(context) //
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) { Text(stringResource(id = R.string.save)) }
        }
    }
}

// Función para vibrar
fun vibrarTelefono(context: Context) {
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(5000, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(5000)
    }
}
