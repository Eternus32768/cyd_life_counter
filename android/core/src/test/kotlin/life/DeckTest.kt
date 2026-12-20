package life

import life.application.LifeAction
import life.application.LifeCommand
import life.application.LifeEngine
import life.application.RoundAction
import life.domain.DEFAULT_DECK_SIZE
import life.domain.DeckLevel
import life.domain.deckLevel
import life.domain.DeckState
import life.domain.MAX_DECK_SIZE
import life.domain.PLAYER_COUNT
import life.domain.isValidDeckSize
import life.ui.ResetConfirmation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// 山札の残枚数（android/DECISIONS.md「山札・設定画面」）。
class DeckTest {
    private fun cmd(id: Int, action: LifeAction) = LifeCommand(id, action)

    @Test fun all_players_start_with_the_given_size() {
        assertEquals(List(PLAYER_COUNT) { DEFAULT_DECK_SIZE }, DeckState().snapshot())
        assertEquals(List(PLAYER_COUNT) { 30 }, DeckState(30).snapshot())
    }

    @Test fun remove_3_4_5_affects_only_the_target_player() {
        val e = LifeEngine(deckSize = 40)
        assertTrue(e.apply(cmd(0, LifeAction.DeckRemove3)))
        assertTrue(e.apply(cmd(1, LifeAction.DeckRemove4)))
        assertTrue(e.apply(cmd(2, LifeAction.DeckRemove5)))
        assertEquals(listOf(37, 36, 35, 40), e.deckSnapshot())
        assertEquals(listOf(0, 0, 0, 0), e.snapshot(), "ライフは変わらない")
    }

    @Test fun deck_stops_at_zero_and_does_nothing_when_empty() {
        val d = DeckState(4)
        assertTrue(d.remove(0, 5)); assertEquals(0, d.valueOf(0))
        assertFalse(d.remove(0, 3)); assertEquals(0, d.valueOf(0))
        assertTrue(d.undo(0)); assertEquals(4, d.valueOf(0), "0で止めた操作も元の枚数に戻せる")
        assertFalse(d.undo(0), "0のときの空振りは履歴に積まない")
    }

    @Test fun undo_steps_back_one_operation_at_a_time() {
        val d = DeckState(40)
        assertFalse(d.canUndo(0)); assertFalse(d.undo(0))
        d.remove(0, 3); d.remove(0, 5); d.remove(0, 4)
        assertEquals(28, d.valueOf(0))
        assertTrue(d.undo(0)); assertEquals(32, d.valueOf(0))
        assertTrue(d.undo(0)); assertEquals(37, d.valueOf(0))
        assertTrue(d.undo(0)); assertEquals(40, d.valueOf(0))
        assertFalse(d.undo(0)); assertEquals(40, d.valueOf(0))
    }

    @Test fun undo_history_is_per_player() {
        val d = DeckState(40)
        d.remove(0, 3); d.remove(1, 5)
        assertTrue(d.undo(1))
        assertEquals(listOf(37, 40, 40, 40), d.snapshot())
        assertFalse(d.canUndo(1)); assertTrue(d.canUndo(0))
    }

    @Test fun life_reset_does_not_touch_the_deck() {
        val e = LifeEngine(deckSize = 40)
        e.apply(cmd(0, LifeAction.DeckRemove5)); e.apply(cmd(0, LifeAction.Increment))
        e.apply(cmd(0, LifeAction.Reset))
        assertEquals(0, e.valueOf(0)); assertEquals(35, e.deckOf(0)); assertTrue(e.canUndoDeck(0))
    }

    @Test fun start_game_resets_life_round_deck_and_history() {
        val e = LifeEngine(deckSize = 40)
        e.apply(cmd(0, LifeAction.Increment)); e.apply(cmd(1, LifeAction.DeckRemove3)); e.applyRound(RoundAction.Increment)
        e.startGame(25)
        assertEquals(listOf(0, 0, 0, 0), e.snapshot())
        assertEquals(List(PLAYER_COUNT) { 25 }, e.deckSnapshot())
        assertEquals(1, e.round())
        assertFalse(e.canUndoDeck(1))
    }

    @Test fun invalid_ids_and_out_of_range_sizes() {
        val d = DeckState(40)
        assertFalse(d.remove(-1, 3)); assertFalse(d.remove(PLAYER_COUNT, 3)); assertFalse(d.undo(-1))
        assertFalse(d.remove(0, 0))
        assertEquals(0, d.valueOf(-1))
        assertEquals(MAX_DECK_SIZE, DeckState(MAX_DECK_SIZE + 5).valueOf(0))
        assertEquals(0, DeckState(-3).valueOf(0))
        assertTrue(isValidDeckSize(0)); assertTrue(isValidDeckSize(MAX_DECK_SIZE))
        assertFalse(isValidDeckSize(-1)); assertFalse(isValidDeckSize(MAX_DECK_SIZE + 1))
    }

    @Test fun deck_level_is_warning_from_6_down_to_1_and_empty_at_0() {
        assertEquals(DeckLevel.Empty, deckLevel(0))
        for (n in 1..6) assertEquals(DeckLevel.Warning, deckLevel(n), "$n 枚")
        assertEquals(DeckLevel.Normal, deckLevel(7))
        assertEquals(DeckLevel.Normal, deckLevel(40))
    }

    // 山札の操作は「本人の他操作」として、本人のリセット待機を解除する（± と同じ扱い）。
    @Test fun deck_operation_cancels_own_reset_pending() {
        val c = ResetConfirmation()
        assertNull(c.accept(cmd(0, LifeAction.Reset), 0))
        assertTrue(c.isPending(0))
        assertNotNull(c.accept(cmd(0, LifeAction.DeckRemove3), 100))
        assertFalse(c.isPending(0))
        assertNull(c.accept(cmd(0, LifeAction.Reset), 200), "解除後のリセットは1回目からやり直し")
    }
}
