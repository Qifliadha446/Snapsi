package com.snapsi.booth.ui.kiosk

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import com.snapsi.booth.R
import com.snapsi.booth.kiosk.Kiosk
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard

/**
 * Explicit confirm screen before Snapsi may become the home app (Round A): what it does, how to undo it,
 * and an "I understand" tick before the enable button works. Undo is offered on the same screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeAppScreen(nav: NavHostController) {
    val context = LocalContext.current
    var understood by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val enabled = remember(tick) { Kiosk.isHomeAliasEnabled(context) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_app_title)) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { pad ->
        FormColumn(Modifier.padding(pad)) {
            SectionCard(stringResource(R.string.home_app_what_title)) {
                Text(stringResource(R.string.home_app_what_body))
            }
            SectionCard(stringResource(R.string.home_app_undo_title)) {
                Text(stringResource(R.string.home_app_undo_body))
            }
            if (!enabled) {
                Row(Modifier.fillMaxWidth().clickable { understood = !understood }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(understood, { understood = it })
                    Text(stringResource(R.string.home_app_understand), style = MaterialTheme.typography.bodyLarge)
                }
                Button(
                    onClick = { Kiosk.setHomeAlias(context, true); Kiosk.openHomeSettings(context); tick++ },
                    enabled = understood, modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.home_app_enable)) }
            } else {
                Text(stringResource(R.string.home_app_state_on), style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = { Kiosk.openHomeSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.home_app_choose))
                }
                Button(onClick = { Kiosk.setHomeAlias(context, false); Kiosk.openHomeSettings(context); tick++ }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.home_app_disable))
                }
            }
        }
    }
}
