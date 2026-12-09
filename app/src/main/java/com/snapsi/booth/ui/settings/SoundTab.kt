package com.snapsi.booth.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.snapsi.booth.R
import com.snapsi.booth.core.event.EventConfig
import com.snapsi.booth.core.event.SoundConfig
import com.snapsi.booth.core.event.VoiceLanguage
import com.snapsi.booth.data.repo.EventFileStore
import com.snapsi.booth.sound.LoopingMusic
import com.snapsi.booth.ui.components.FormColumn
import com.snapsi.booth.ui.components.SectionCard
import com.snapsi.booth.ui.components.SwitchRow
import com.snapsi.booth.ui.components.appContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AUDIO_TYPES = arrayOf("audio/mpeg", "audio/mp4", "audio/aac", "audio/x-m4a", "audio/ogg", "audio/wav", "audio/x-wav")

/** Settings → Sounds (Round D3): countdown voice, shutter, idle music, volumes. Per event. */
@Composable
fun SoundTab(activeId: String) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val event by remember(activeId) { container.events.observe(activeId) }.collectAsState(initial = null)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var testingMusic by remember { mutableStateOf(false) }
    var pickKind by remember { mutableStateOf(EventFileStore.Kind.IDLE_MUSIC) }
    val e = event ?: return
    val s = e.config.sound
    fun update(change: (SoundConfig) -> SoundConfig) = scope.launch { container.events.updateConfig(e.id) { it.copy(sound = change(it.sound)) } }
    fun updateConfig(change: (EventConfig) -> EventConfig) = scope.launch { container.events.updateConfig(e.id, change) }
    val voiceFile = container.eventFiles.file(e.id, s.voiceFile)
    val musicFile = container.eventFiles.file(e.id, s.musicFile)
    val sounds = container.sounds

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        error = null
        val kind = pickKind
        scope.launch {
            container.eventFiles.import(e.id, uri, kind)
                .onSuccess { name ->
                    val old = if (kind == EventFileStore.Kind.COUNTDOWN_VOICE) s.voiceFile else s.musicFile
                    container.events.updateConfig(e.id) {
                        it.copy(sound = if (kind == EventFileStore.Kind.COUNTDOWN_VOICE) it.sound.copy(voiceFile = name) else it.sound.copy(musicFile = name))
                    }
                    if (old != name) container.eventFiles.delete(e.id, old)
                }
                .onFailure { error = it.message }
            busy = false
        }
    }

    // Stop the test music and any voice when leaving the tab.
    DisposableEffect(Unit) { onDispose { sounds.stopVoice() } }
    if (testingMusic) LoopingMusic(musicFile, s.musicVolume)

    FormColumn {
        SectionCard(stringResource(R.string.sound_section)) {
            SwitchRow(stringResource(R.string.sound_enabled), s.enabled, { v -> update { it.copy(enabled = v) } }, help = stringResource(R.string.sound_enabled_help))
            VolumeSlider(stringResource(R.string.sound_volume), s.volume) { v -> update { it.copy(volume = v) } }
        }

        SectionCard(stringResource(R.string.sound_voice_section)) {
            SwitchRow(stringResource(R.string.sound_voice), s.countdownVoice, { v -> update { it.copy(countdownVoice = v) } }, help = stringResource(R.string.sound_voice_help))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(s.voiceLanguage == VoiceLanguage.ID, { update { it.copy(voiceLanguage = VoiceLanguage.ID) } }, label = { Text(stringResource(R.string.sound_lang_id)) })
                FilterChip(s.voiceLanguage == VoiceLanguage.EN, { update { it.copy(voiceLanguage = VoiceLanguage.EN) } }, label = { Text(stringResource(R.string.sound_lang_en)) })
            }
            if (voiceFile == null && s.voiceLanguage == VoiceLanguage.ID && sounds.textToSpeechReady && !sounds.indonesianAvailable) {
                Text(stringResource(R.string.sound_no_indonesian), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                if (voiceFile != null) stringResource(R.string.sound_voice_file_set, voiceFile.name) else stringResource(R.string.sound_voice_tts),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickKind = EventFileStore.Kind.COUNTDOWN_VOICE; picker.launch(AUDIO_TYPES) }, enabled = !busy) {
                    Text(stringResource(if (voiceFile == null) R.string.sound_voice_pick else R.string.sound_voice_change))
                }
                if (voiceFile != null) OutlinedButton(onClick = {
                    scope.launch {
                        container.events.updateConfig(e.id) { it.copy(sound = it.sound.copy(voiceFile = null)) }
                        container.eventFiles.delete(e.id, s.voiceFile)
                    }
                }, enabled = !busy) { Text(stringResource(R.string.sound_voice_remove)) }
            }
            Text(stringResource(R.string.sound_voice_file_help), style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                // Plays a 4-second countdown exactly as the camera screen would.
                scope.launch {
                    val test = s.copy(enabled = true, countdownVoice = true)
                    for (left in 4 downTo 1) {
                        sounds.countdownTick(test, voiceFile, left, 4)
                        delay(1000)
                    }
                    sounds.shutter(test, e.config.capture.shutterSound)
                }
            }) { Text(stringResource(R.string.sound_test_countdown)) }
        }

        SectionCard(stringResource(R.string.sound_shutter_section)) {
            SwitchRow(stringResource(R.string.capture_shutter_sound), e.config.capture.shutterSound, { v -> updateConfig { it.copy(capture = it.capture.copy(shutterSound = v)) } })
            OutlinedButton(onClick = { sounds.shutter(s.copy(enabled = true), true) }) { Text(stringResource(R.string.sound_test_shutter)) }
        }

        SectionCard(stringResource(R.string.sound_music_section)) {
            SwitchRow(stringResource(R.string.sound_music), s.idleMusic, { v -> update { it.copy(idleMusic = v) } }, help = stringResource(R.string.sound_music_help))
            Text(
                if (musicFile != null) stringResource(R.string.sound_music_set, musicFile.name, musicFile.length() / (1024 * 1024)) else stringResource(R.string.sound_music_none),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickKind = EventFileStore.Kind.IDLE_MUSIC; picker.launch(AUDIO_TYPES) }, enabled = !busy) {
                    Text(stringResource(if (busy) R.string.loading else if (musicFile == null) R.string.sound_music_pick else R.string.sound_music_change))
                }
                if (musicFile != null) OutlinedButton(onClick = {
                    testingMusic = false
                    scope.launch {
                        container.events.updateConfig(e.id) { it.copy(sound = it.sound.copy(musicFile = null)) }
                        container.eventFiles.delete(e.id, s.musicFile)
                    }
                }, enabled = !busy) { Text(stringResource(R.string.sound_music_remove)) }
            }
            VolumeSlider(stringResource(R.string.sound_music_volume), s.musicVolume) { v -> update { it.copy(musicVolume = v) } }
            if (musicFile != null) OutlinedButton(onClick = { testingMusic = !testingMusic }) {
                Text(stringResource(if (testingMusic) R.string.sound_music_stop else R.string.sound_music_test))
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun VolumeSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Text("$label: ${v.toInt()} %", style = MaterialTheme.typography.bodyMedium)
    Slider(v, { v = it }, valueRange = 0f..100f, steps = 19, onValueChangeFinished = { onChange(v.toInt()) })
}
