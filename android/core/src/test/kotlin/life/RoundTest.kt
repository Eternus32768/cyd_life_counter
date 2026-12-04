package life

import life.application.LifeAction
import life.application.LifeCommand
import life.application.LifeEngine
import life.application.RoundAction
import life.domain.INITIAL_ROUND
import life.domain.PLAYER_COUNT
import life.domain.RoundState
import life.domain.isHighlightedRound
import life.ui.LayoutConfig
import life.ui.Point
import life.ui.QuadLayout
import life.ui.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Android版: 画面中央のラウンド表示（android/DECISIONS.md「ラウンド表示」）。
class RoundTest {
    private val sizes = listOf(320 to 240, 1920 to 1200, 2560 to 1600, 1280 to 800, 1024 to 600, 1201 to 801)

    private fun layoutOf(w: Int, h: Int) = QuadLayout(LayoutConfig.forScreen(w, h))
    private fun forEachSize(block: (QuadLayout, Int, Int) -> Unit) =
        sizes.forEach { (w, h) -> block(layoutOf(w, h), w, h) }

    private fun center(r: Rect) = Point(r.x + r.width / 2, r.y + r.height / 2)

    @Test fun round_starts_at_one_and_never_goes_below() {
        val e = LifeEngine()
        assertEquals(INITIAL_ROUND, e.round())
        assertEquals(1, e.round())
        assertFalse(e.applyRound(RoundAction.Decrement))
        assertEquals(1, e.round())
        assertTrue(e.applyRound(RoundAction.Increment)); assertTrue(e.applyRound(RoundAction.Increment))
        assertEquals(3, e.round())
        assertTrue(e.applyRound(RoundAction.Decrement))
        assertEquals(2, e.round())
    }

    @Test fun round_is_highlighted_from_six() {
        for (r in 1..5) assertFalse(isHighlightedRound(r))
        for (r in listOf(6, 7, 99, Int.MAX_VALUE)) assertTrue(isHighlightedRound(r))
    }

    @Test fun round_saturates_at_int_max() {
        val r = RoundState(Int.MAX_VALUE)
        assertFalse(r.increment())
        assertEquals(Int.MAX_VALUE, r.value)
        assertEquals(1, RoundState(-5).value)  // 1 未満の初期値は 1 にする
    }

    @Test fun round_is_independent_of_player_values_and_resets() {
        val e = LifeEngine()
        e.applyRound(RoundAction.Increment)
        for (id in 0 until PLAYER_COUNT) {
            e.apply(LifeCommand(id, LifeAction.Increment))
            e.apply(LifeCommand(id, LifeAction.Reset))
        }
        assertEquals(2, e.round())
        assertEquals(listOf(0, 0, 0, 0), e.snapshot())
    }

    @Test fun round_area_is_centered_on_the_screen() = forEachSize { l, w, h ->
        val r = l.roundArea()
        assertTrue(r.width > 0 && r.height > 0)
        assertEquals(w / 2, r.x + r.width / 2)
        assertEquals(h / 2, r.y + r.height / 2)
        assertTrue(r.width > r.height)  // 横長のピル
    }

    @Test fun round_area_never_overlaps_player_controls_or_numbers() = forEachSize { l, _, _ ->
        val r = l.roundArea()
        for (id in 0 until PLAYER_COUNT) {
            for (other in listOf(l.incrementButton(id), l.decrementButton(id), l.resetButton(id),
                l.labelArea(id), l.numberArea(id))) {
                assertFalse(r.overlaps(other))
            }
        }
    }

    @Test fun round_splits_into_minus_value_plus() = forEachSize { l, _, _ ->
        val r = l.roundArea(); val dec = l.roundDecrementButton(); val v = l.roundValueArea(); val inc = l.roundIncrementButton()
        assertEquals(r.x, dec.x); assertEquals(dec.right, v.x); assertEquals(v.right, inc.x); assertEquals(r.right, inc.right)
        assertEquals(dec.width, inc.width)
        assertTrue(v.width > 0)
        for (part in listOf(dec, v, inc)) { assertEquals(r.y, part.y); assertEquals(r.height, part.height) }
    }

    @Test fun round_hit_test_maps_minus_and_plus_only() = forEachSize { l, _, _ ->
        assertEquals(RoundAction.Decrement, l.roundHitTest(center(l.roundDecrementButton())))
        assertEquals(RoundAction.Increment, l.roundHitTest(center(l.roundIncrementButton())))
        assertNull(l.roundHitTest(center(l.roundValueArea())))
        for (id in 0 until PLAYER_COUNT) assertNull(l.roundHitTest(center(l.incrementButton(id))))
    }

    @Test fun player_hit_test_ignores_the_round_area() = forEachSize { l, _, _ ->
        val r = l.roundArea()
        for (y in r.y until r.bottom) for (x in r.x until r.right) assertNull(l.hitTest(Point(x, y)))
    }

    @Test fun tiny_screens_keep_number_areas_and_stay_on_screen() {
        for ((w, h) in listOf(64 to 48, 33 to 25, 240 to 320)) {
            val l = layoutOf(w, h)
            val r = l.roundArea()
            assertTrue(r.x >= 0 && r.y >= 0 && r.right <= w && r.bottom <= h)
            for (id in 0 until PLAYER_COUNT) assertTrue(l.numberArea(id).height > 0)
        }
    }
}
