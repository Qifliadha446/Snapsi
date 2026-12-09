package com.snapsi.booth.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snapsi.booth.camera.CameraCatalog
import com.snapsi.booth.camera.cameraProvider
import com.snapsi.booth.data.files.AppLog

/**
 * Live camera preview used as a background (F06 live camera, Round A attract screen). Binds a Preview use
 * case only and releases just that use case, so it never disturbs the capture screen's binding. Shows
 * nothing when the camera permission is missing (guests are never prompted here).
 */
@Composable
fun LiveCameraBackground(cameraId: String?, fill: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
    val owner = LocalLifecycleOwner.current
    val view = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    view.scaleType = if (fill) PreviewView.ScaleType.FILL_CENTER else PreviewView.ScaleType.FIT_CENTER
    val preview = remember { Preview.Builder().build() }
    AndroidView({ view }, modifier)
    LaunchedEffect(cameraId) {
        runCatching {
            val provider = cameraProvider(context)
            val opt = CameraCatalog.resolve(CameraCatalog.list(context), cameraId) ?: return@runCatching
            preview.surfaceProvider = view.surfaceProvider
            provider.unbind(preview)
            provider.bindToLifecycle(owner, CameraCatalog.selectorFor(opt), preview)
        }.onFailure { AppLog.w("Welcome", "Live camera unavailable", it) }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbind(preview) }
        }
    }
}
