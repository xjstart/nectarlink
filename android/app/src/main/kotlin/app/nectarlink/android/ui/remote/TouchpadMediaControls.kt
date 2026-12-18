// SPDX-License-Identifier: GPL-3.0-or-later
package app.nectarlink.android.ui.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nectarlink.android.R
import app.nectarlink.android.core.Core
import app.nectarlink.android.media.PcMedia
import app.nectarlink.android.ui.icons.NectarIcons
import app.nectarlink.core.MediaAction

/** Keep the selected session when possible, but prefer one that's actually playing. */
internal fun touchpadMediaPlayer(
    players: List<PcMedia.Player>,
    pcId: String,
    previousId: String?,
): PcMedia.Player? {
    val local = players.filter { it.pc == pcId }
    val previous = local.firstOrNull { it.player.id == previousId }
    return previous?.takeIf { it.player.playing }
        ?: local.firstOrNull { it.player.playing }
        ?: previous
        ?: local.firstOrNull()
}

private const val VOLUME_STEP = 2

@Composable
internal fun TouchpadMediaControls(pcId: String, core: Core, onStatus: (Core.RemoteAccess) -> Unit) {
    val state by core.state.collectAsStateWithLifecycle()
    val players by core.pcMedia.all.collectAsStateWithLifecycle()
    val device = state.device(pcId)
    val online = device?.online == true
    var previousId by rememberSaveable(pcId) { mutableStateOf<String?>(null) }
    val player = if (device != null && online && device.has("media.pc_control")) {
        touchpadMediaPlayer(players, pcId, previousId)?.player
    } else {
        null
    }
    SideEffect { previousId = player?.id }

    val playing = player?.playing == true
    val playAction = if (playing) MediaAction.PAUSE else MediaAction.PLAY
    val deck = device?.takeIf { online && it.has("media.pc_audio") }?.deckState

    fun command(action: MediaAction) {
        val currentDevice = core.state.value.device(pcId) ?: return
        val shown = player ?: return
        if (!currentDevice.online || !currentDevice.has("media.pc_control")) return
        // Recheck the visible session; don't redirect a tap to another player
        // if the visible one disappeared while a snapshot was being delivered.
        val current = core.pcMedia.all.value.firstOrNull { it.pc == pcId && it.player.id == shown.id }?.player ?: return
        val currentAction = if (action == MediaAction.PLAY || action == MediaAction.PAUSE) {
            if (current.playing) MediaAction.PAUSE else MediaAction.PLAY
        } else {
            action
        }
        if (currentAction in current.actions) core.pcMedia.command(pcId, current.id, currentAction)
    }

    fun volume(delta: Int? = null) {
        val currentDevice = core.state.value.device(pcId) ?: return
        val current = currentDevice.deckState ?: return
        if (!currentDevice.online || !currentDevice.has("media.pc_audio")) return
        if (delta == null) {
            core.setPcAudio(pcId, muted = !current.muted)
        } else {
            val level = (current.volume.toInt() + delta).coerceIn(0, 100)
            if (level != current.volume.toInt()) core.setPcAudio(pcId, volume = level)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TouchpadAction(Modifier.weight(1f), stringResource(R.string.media_previous), NectarIcons.SkipPrevious,
                enabled = player?.actions?.contains(MediaAction.PREVIOUS) == true) { command(MediaAction.PREVIOUS) }
            TouchpadAction(Modifier.weight(1f), stringResource(if (playing) R.string.media_pause else R.string.media_play),
                if (playing) NectarIcons.Pause else NectarIcons.Play,
                enabled = player?.actions?.contains(playAction) == true) { command(playAction) }
            TouchpadAction(Modifier.weight(1f), stringResource(R.string.media_next), NectarIcons.SkipNext,
                enabled = player?.actions?.contains(MediaAction.NEXT) == true) { command(MediaAction.NEXT) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TouchpadAction(Modifier.weight(1f), stringResource(R.string.deck_default_volume_down), NectarIcons.VolumeDown,
                enabled = deck != null && deck.volume.toInt() > 0) { volume(-VOLUME_STEP) }
            TouchpadAction(Modifier.weight(1f),
                stringResource(if (deck?.muted == true) R.string.pc_audio_unmute else R.string.pc_audio_mute),
                if (deck?.muted == true) NectarIcons.SoundOffFilled else NectarIcons.SoundOff,
                enabled = deck != null) { volume() }
            TouchpadAction(Modifier.weight(1f), stringResource(R.string.deck_default_volume_up), NectarIcons.Speaker,
                enabled = deck != null && deck.volume.toInt() < 100) { volume(VOLUME_STEP) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TouchpadAction(Modifier.weight(1f), stringResource(R.string.deck_default_show_desktop),
                label = "Win+D", enabled = online) { core.remoteKey(pcId, "d", listOf("win"), onStatus) }
            TouchpadAction(Modifier.weight(1f), stringResource(R.string.pc_mirror_task_view),
                label = "Win+Tab", enabled = online) { core.remoteKey(pcId, "task_view", onStatus = onStatus) }
            TouchpadAction(Modifier.weight(1f), stringResource(R.string.remote_key_esc_desc),
                label = stringResource(R.string.remote_key_esc), enabled = online) {
                core.remoteKey(pcId, "escape", onStatus = onStatus)
            }
        }
    }
}

@Composable
private fun TouchpadAction(
    modifier: Modifier,
    description: String,
    icon: Int? = null,
    label: String? = null,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = description)
        } else {
            Text(label ?: description, Modifier.clearAndSetSemantics { contentDescription = description }, maxLines = 1)
        }
    }
}
