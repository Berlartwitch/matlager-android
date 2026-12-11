package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean

@Composable fun ScannerScreen(model: MatlagerViewModel, takeOut: Boolean) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; requested = true }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { if (!allowed && !requested) { requested = true; permission.launch(Manifest.permission.CAMERA) } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(if (takeOut) Words.SCAN_THE_ITEM_TO_TAKE_OUT() else Words.HOLD_THE_BARCODE_IN_FRONT_OF(), style = MaterialTheme.typography.titleLarge)
        if (allowed) CameraPreview(Modifier.fillMaxWidth().height(310.dp), onCode = { model.acceptBarcode(it, takeOut) })
        else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(Words.ALLOW_CAMERA_ACCESS_TO_SCAN_YOU())
                    Button({ permission.launch(Manifest.permission.CAMERA) }) { Text(Words.ALLOW_CAMERA_ACCESS()) }
                    TextButton({ context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }) { Text(Words.OPEN_PHONE_APP_SETTINGS()) }
                }
            }
        }
        Text(Words.SCAN_PRIVACY(), style = MaterialTheme.typography.bodySmall)
        Text(Words.ENTER_BARCODE(), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(manual, { if (it.length <= 128) manual = it }, Modifier.fillMaxWidth(), label = { Text(Words.BARCODE_ON_PACKAGE()) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), singleLine = true)
        Button({ model.acceptBarcode(manual, takeOut) }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = manual.isNotBlank()) {
            Text(if (takeOut) Words.FIND_PRODUCT_AND_TAKE_OUT() else Words.CONTINUE())
        }
        Text(Words.EAN_13_EAN_8_AND_UPC(), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable internal fun CameraPreview(modifier: Modifier, qr:Boolean=false, onCode: (String) -> Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    val callback by rememberUpdatedState(onCode)
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner, retry, qr) {
        error = null
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val formats=BarcodeScannerOptions.Builder()
        if (qr) formats.setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        else formats.setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128)
        val detector = BarcodeScanning.getClient(formats.build())
        val delivered = AtomicBoolean(false); val disposed = AtomicBoolean(false)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        // ML Kit decodes asynchronously. Serialize frame ownership and teardown on the main executor.
        var processing = false
        analysis.setAnalyzer(mainExecutor, object : ImageAnalysis.Analyzer {
            @androidx.camera.core.ExperimentalGetImage
            override fun analyze(proxy: ImageProxy) {
                val image = proxy.image
                if (image == null || delivered.get() || disposed.get()) { proxy.close(); return }
                try {
                    processing = true
                    detector.process(InputImage.fromMediaImage(image, proxy.imageInfo.rotationDegrees))
                        .addOnSuccessListener(mainExecutor) { barcodes ->
                            val code = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                            if (code != null && !disposed.get() && delivered.compareAndSet(false, true)) {
                                if (!callback(code)) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ delivered.set(false) }, 2000)
                            }
                        }
                        .addOnFailureListener(mainExecutor) { if (!disposed.get()) error = Words.COULD_NOT_READ_CAMERA_TRY_AGAIN() }
                        .addOnCompleteListener(mainExecutor) {
                            proxy.close()
                            processing = false
                            if (disposed.get()) detector.close()
                        }
                } catch (_: Exception) { processing = false; proxy.close() }
            }
        })
        providerFuture.addListener({
            if (!disposed.get()) try {
                provider = providerFuture.get()
                camera = provider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                camera?.cameraControl?.enableTorch(torch)
            } catch (_: Exception) { error = Words.CAMERA_COULD_NOT_START_ENTER_THE() }
        }, mainExecutor)
        onDispose {
            disposed.set(true); analysis.clearAnalyzer(); provider?.unbind(preview, analysis)
            camera = null
            if (!processing) detector.close()
        }
    }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.BottomCenter) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        if (error != null) Surface(Modifier.fillMaxWidth().padding(12.dp), shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(12.dp)) { Text(error.orEmpty()); TextButton({ retry++ }) { Text(Words.RETRY_CAMERA()) } }
        } else if (camera?.cameraInfo?.hasFlashUnit() == true) FilledTonalButton({
            torch = !torch; camera?.cameraControl?.enableTorch(torch)
        }, Modifier.padding(12.dp)) { Icon(Icons.Outlined.FlashlightOn, null); Spacer(Modifier.width(8.dp)); Text(if (torch) Words.LIGHT_OFF() else Words.LIGHT_ON()) }
    }
}
