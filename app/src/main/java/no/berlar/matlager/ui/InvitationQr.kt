package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import no.berlar.matlager.sync.GroupAccess
import no.berlar.matlager.sync.LocalLink

internal fun invitationBitmap(code:String,address:String):Bitmap {
    val text=if (address.isEmpty()) code else "$code|$address"
    val matrix=QRCodeWriter().encode(text,BarcodeFormat.QR_CODE,720,720)
    val pixels=IntArray(720*720) { if (matrix[it%720,it/720]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(pixels,720,720,Bitmap.Config.ARGB_8888)
}

internal fun parseInvitation(raw:String):Pair<String,String> {
    val code=GroupAccess.validate(raw.substringBefore('|'))
    val address=raw.substringAfter('|',"")
    if (address.isNotBlank()) LocalLink.address(address)
    return code to address
}

@Composable internal fun ShowInvitation(code:String,address:String) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton({ show=!show }) { Text(if (show) Words.HIDE_QR_CODE() else Words.SHOW_QR_CODE()) }
    if (show) {
        val image=remember(code,address) { invitationBitmap(code,address).asImageBitmap() }
        Image(image,Words.PRIVATE_INVENTORY_INVITATION(),Modifier.fillMaxWidth().aspectRatio(1f))
        Text(Words.QR_HELP())
    }
}

@Composable internal fun ScanInvitation(accept:(String,String)->Unit) {
    val context=LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        scanning=ok
        if (!ok) error=Words.ALLOW_CAMERA_ACCESS_OR_PASTE_THE()
    }
    OutlinedButton({
        error=""
        if (scanning) scanning=false
        else if (ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) scanning=true
        else permission.launch(Manifest.permission.CAMERA)
    }) { Text(if (scanning) Words.CLOSE_CAMERA() else Words.SCAN_QR_CODE()) }
    Text(Words.SCAN_PRIVACY(), style = MaterialTheme.typography.bodySmall)
    if (scanning) CameraPreview(Modifier.fillMaxWidth().height(280.dp),qr=true) { value ->
        val invitation=runCatching { parseInvitation(value) }.getOrNull()
        if (invitation==null) { error=Words.USE_THE_QR_CODE_ON_THE(); false }
        else { error=""; scanning=false; accept(invitation.first,invitation.second); true }
    }
    if (error.isNotBlank()) Text(error)
}
