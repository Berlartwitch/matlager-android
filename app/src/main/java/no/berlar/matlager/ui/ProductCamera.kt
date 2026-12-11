package no.berlar.matlager.ui

import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import no.berlar.matlager.data.PhotoStore
import no.berlar.matlager.language.Words
import java.io.File

@Composable
internal fun ProductCamera(photos: PhotoStore, onDismiss: () -> Unit, onPhoto: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val scope = rememberCoroutineScope()
    val previewView = remember(context) {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    val capture = remember {
        val resolution = ResolutionStrategy(android.util.Size(1600, 1200),
            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(resolution).build()).build()
    }
    val latestPhoto by rememberUpdatedState(onPhoto)
    var ready by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var active by remember { mutableStateOf(false) }
    DisposableEffect(owner, capture) {
        active = true
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener({
            if (!disposed) {
                try {
                    val cameras = future.get()
                    provider = cameras
                    val lens = if (cameras.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else CameraSelector.DEFAULT_FRONT_CAMERA
                    cameras.bindToLifecycle(owner, lens, preview, capture)
                    ready = true
                } catch (_: Exception) {
                    error = Words.COULD_NOT_OPEN_CAMERA_CHOOSE_A()
                }
            }
        }, executor)
        onDispose {
            disposed = true
            active = false
            ready = false
            provider?.unbind(preview, capture)
        }
    }

    fun takePhoto() {
        if (!ready || busy) return
        busy = true
        error = null
        var pending: File? = null
        try {
            val file = photos.newCapture()
            pending = file
            previewView.display?.let { capture.targetRotation = it.rotation }
            capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), executor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                        if (!active) { file.delete(); return }
                        scope.launch {
                            try {
                                val name = withContext(Dispatchers.IO) {
                                    try { photos.import(Uri.fromFile(file)) } finally { file.delete() }
                                }
                                latestPhoto(name)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                error = Words.COULD_NOT_SAVE_PHOTO()
                            } finally { busy = false; file.delete() }
                        }
                    }
                    override fun onError(exception: ImageCaptureException) {
                        file.delete()
                        if (active) { busy = false; error = Words.COULD_NOT_SAVE_PHOTO() }
                    }
                })
        } catch (_: Exception) {
            pending?.delete()
            busy = false
            error = Words.COULD_NOT_SAVE_PHOTO()
        }
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().weight(1f))
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onDismiss, enabled = !busy) { Text(Words.CANCEL()) }
                    Button(::takePhoto, enabled = ready && !busy, modifier = Modifier.testTag("photoShutter")) {
                        if (busy) CircularProgressIndicator(Modifier.size(24.dp)) else Text(Words.TAKE_PHOTO())
                    }
                }
            }
        }
    }
}
