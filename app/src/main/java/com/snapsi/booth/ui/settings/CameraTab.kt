package com.snapsi.booth.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.camera.CameraCatalog
import com.snapsi.booth.camera.CameraOption
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch

@Composable
fun cameraLabel(o: CameraOption): String {
    val base = stringResource(
        when (o.facing) {
            com.snapsi.booth.camera.Facing.FRONT -> R.string.camera_front
            com.snapsi.booth.camera.Facing.BACK -> R.string.camera_back
            com.snapsi.booth.camera.Facing.EXTERNAL -> R.string.camera_external
        },
    )
    val focal = o.equivalentFocalMm?.let { " · ${it} mm" } ?: ""
    val lens = o.physicalId?.let { " · " + stringResource(R.string.camera_lens, it) } ?: ""
    return base + focal + lens
}

/** Camera choice (F10 camera selection; per device, D11). */
@Composable
fun CameraTab() {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val device by container.settings.state.collectAsState(initial = null)
    val options by produceState<List<CameraOption>?>(null) {
        value = runCatching { CameraCatalog.list(context) }.getOrDefault(emptyList())
    }
    FormColumn {
        SectionCard(stringResource(R.string.camera_section)) {
            Text(stringResource(R.string.camera_help), style = MaterialTheme.typography.bodySmall)
            val list = options
            when {
                list == null -> Text(stringResource(R.string.loading))
                list.isEmpty() -> Text(stringResource(R.string.camera_none))
                else -> {
                    val selected = CameraCatalog.resolve(list, device?.cameraId)?.id
                    list.forEach { o ->
                        Row(
                            Modifier.fillMaxWidth().clickable { scope.launch { container.settings.setCamera(o.id) } }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = o.id == selected, onClick = { scope.launch { container.settings.setCamera(o.id) } })
                            Text(cameraLabel(o))
                        }
                    }
                }
            }
        }
    }
}
