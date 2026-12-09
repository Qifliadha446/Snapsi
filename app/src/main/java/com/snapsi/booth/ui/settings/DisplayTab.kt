package com.snapsi.booth.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.display.DisplayRules
import com.snapsi.booth.core.event.DisplayConfig
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.launch

/** Display settings (F30) and slideshow mode (F34 local part; Cast is not built). */
@Composable
fun DisplayTab(activeId: String, onSlideshow: () -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val event by remember(activeId) { container.events.observe(activeId) }.collectAsState(initial = null)
    val e = event ?: return
    val d = e.config.display
    var warn by remember { mutableStateOf(false) }
    fun set(f: (DisplayConfig) -> DisplayConfig) = scope.launch { container.events.updateConfig(activeId) { it.copy(display = f(it.display)) } }
    @Composable
    fun Flag(label: Int, value: (DisplayConfig) -> Boolean, change: DisplayConfig.(Boolean) -> DisplayConfig) {
        SwitchRow(stringResource(label), value(d), { v ->
            if (!v && !DisplayRules.canTurnOff(d, value)) warn = true else set { it.change(v) }
        })
    }

    FormColumn {
        SectionCard(stringResource(R.string.display_types_section)) {
            Text(stringResource(R.string.display_types_help))
            SwitchRow(stringResource(R.string.display_all), d.allSelected, { v ->
                if (v) set { it.copy(prints = true, singles = true, gifs = true, clips = true, videos = true) }
                else set { it.copy(prints = true, singles = false, gifs = false, clips = false, videos = false) }
            })
            Flag(R.string.display_prints, { it.prints }) { copy(prints = it) }
            Flag(R.string.display_singles, { it.singles }) { copy(singles = it) }
            Flag(R.string.display_gifs, { it.gifs }) { copy(gifs = it) }
            Flag(R.string.display_clips, { it.clips }) { copy(clips = it) }
            Flag(R.string.display_videos, { it.videos }) { copy(videos = it) }
        }
        SectionCard(stringResource(R.string.display_window_section)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DisplayConfig.HOUR_OPTIONS.forEach { h ->
                    FilterChip(d.lastHours == h, { set { it.copy(lastHours = h) } }, label = {
                        Text(if (h == 0) stringResource(R.string.display_window_all) else stringResource(R.string.display_window_hours, h))
                    })
                }
            }
        }
        SectionCard(stringResource(R.string.display_slideshow_section)) {
            Text(stringResource(R.string.display_slideshow_help))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 5, 8, 12).forEach { s ->
                    FilterChip(d.slideSec == s, { set { it.copy(slideSec = s) } }, label = { Text(stringResource(R.string.display_slide_sec, s)) })
                }
            }
            SwitchRow(stringResource(R.string.welcome_gallery_button), e.config.welcome.showGalleryButton, { v ->
                scope.launch { container.events.updateConfig(activeId) { it.copy(welcome = it.welcome.copy(showGalleryButton = v)) } }
            }, help = stringResource(R.string.welcome_gallery_button_help))
            Button(onClick = onSlideshow) { Text(stringResource(R.string.display_start_slideshow)) }
            Text(stringResource(R.string.display_cast_gap))
        }
    }
    if (warn) {
        AlertDialog(
            onDismissRequest = { warn = false }, text = { Text(stringResource(R.string.display_one_type)) },
            confirmButton = { TextButton(onClick = { warn = false }) { Text(stringResource(R.string.ok)) } },
        )
    }
}
