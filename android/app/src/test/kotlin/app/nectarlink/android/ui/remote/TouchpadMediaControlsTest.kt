// SPDX-License-Identifier: GPL-3.0-or-later
package app.nectarlink.android.ui.remote

import app.nectarlink.android.media.PcMedia
import app.nectarlink.core.MediaAction
import app.nectarlink.core.MediaPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TouchpadMediaControlsTest {
    private fun player(id: String, playing: Boolean = false, pc: String = "pc") = PcMedia.Player(
        pc, pc,
        MediaPlayer(
            id = id,
            app = "Player",
            title = null,
            artist = null,
            album = null,
            playing = playing,
            duration = null,
            position = null,
            actions = listOf(MediaAction.PLAY, MediaAction.PAUSE),
            artKey = null,
            art = null,
        ),
        artwork = null,
        atElapsedMs = 0,
    )

    @Test
    fun onlyTheCurrentPcCanBeSelected() {
        val otherPc = player("shared", playing = true, pc = "other")
        val local = player("shared")
        assertEquals(local, touchpadMediaPlayer(listOf(otherPc, local), "pc", "shared"))
        assertNull(touchpadMediaPlayer(listOf(otherPc), "pc", "shared"))
    }

    @Test
    fun aPlayingSessionTakesPrecedenceOverAPausedSelection() {
        val paused = player("old")
        val playing = player("new", playing = true)
        assertEquals(playing, touchpadMediaPlayer(listOf(paused, playing), "pc", "old"))
    }

    @Test
    fun selectionStaysStableAcrossPlaybackTiesAndPause() {
        val first = player("first")
        val selected = player("selected")
        assertEquals(selected, touchpadMediaPlayer(listOf(first, selected), "pc", "selected"))
        val firstPlaying = player("first", playing = true)
        val selectedPlaying = player("selected", playing = true)
        assertEquals(selectedPlaying, touchpadMediaPlayer(listOf(firstPlaying, selectedPlaying), "pc", "selected"))
        assertEquals(first, touchpadMediaPlayer(listOf(first, selected), "pc", "removed"))
    }
}
