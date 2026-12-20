package life

import life.application.LifeAction
import life.domain.PLAYER_COUNT
import life.ui.LayoutConfig
import life.ui.Orientation
import life.ui.Point
import life.ui.QuadLayout
import life.ui.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// SPEC.md「UI」/ ACCEPTANCE「UIヒットテスト」に対応。CYD実機(320×240)とタブレット想定の両方で検査する。
class LayoutTest {
    private val sizes = listOf(320 to 240, 1920 to 1200, 2560 to 1600, 1280 to 800, 1024 to 600)

    private fun layoutOf(w: Int, h: Int) = QuadLayout(LayoutConfig.forScreen(w, h))
    private fun forEachSize(block: (QuadLayout, Int, Int) -> Unit) =
        sizes.forEach { (w, h) -> block(layoutOf(w, h), w, h) }

    private fun center(r: Rect) = Point(r.x + r.width / 2, r.y + r.height / 2)

    private fun allButtons(l: QuadLayout, id: Int): List<Rect> =
        listOf(l.incrementButton(id), l.decrementButton(id), l.resetButton(id)) +
            QuadLayout.DECK_BUTTONS.map { l.deckButton(id, it) }

    @Test fun panels_tile_the_screen_without_gap_or_overlap() = forEachSize { l, w, h ->
        var covered = 0
        for (y in 0 until h) for (x in 0 until w) {
            if ((0 until PLAYER_COUNT).count { l.panel(it).contains(Point(x, y)) } == 1) covered++
        }
        assertEquals(w * h, covered)
    }

    @Test fun panel_positions_follow_p1_to_p4_order() = forEachSize { l, w, h ->
        assertTrue(l.panel(0).contains(Point(10, 10)))
        assertTrue(l.panel(1).contains(Point(w - 10, 10)))
        assertTrue(l.panel(2).contains(Point(10, h - 10)))
        assertTrue(l.panel(3).contains(Point(w - 10, h - 10)))
    }

    @Test fun plus_minus_are_vertically_stacked_on_the_outer_edge() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val panel = l.panel(id); val plus = l.incrementButton(id); val minus = l.decrementButton(id)
            assertEquals(plus.x, minus.x)
            assertEquals(plus.width, minus.width)
            assertFalse(plus.overlaps(minus))
            assertEquals(panel.height, plus.height + minus.height)
            if (id % 2 == 1) assertEquals(panel.right, plus.right) else assertEquals(panel.x, plus.x)
        }
    }

    @Test fun plus_is_on_the_player_side_of_the_strip() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val plus = l.incrementButton(id); val minus = l.decrementButton(id); val panel = l.panel(id)
            if (l.orientationOf(id) == Orientation.UpsideDown) {
                assertTrue(minus.y < plus.y)
                assertEquals(panel.y, minus.y)
                assertEquals(panel.bottom, plus.bottom)
            } else {
                assertTrue(plus.y < minus.y)
                assertEquals(panel.y, plus.y)
                assertEquals(panel.bottom, minus.bottom)
            }
        }
    }

    @Test fun top_row_panels_are_upside_down() {
        val l = layoutOf(1920, 1200)
        assertEquals(Orientation.UpsideDown, l.orientationOf(0))
        assertEquals(Orientation.UpsideDown, l.orientationOf(1))
        assertEquals(Orientation.Normal, l.orientationOf(2))
        assertEquals(Orientation.Normal, l.orientationOf(3))
        assertEquals(Orientation.Normal, l.orientationOf(-1))
        assertEquals(Orientation.Normal, l.orientationOf(PLAYER_COUNT))
    }

    @Test fun hit_test_follows_the_swapped_plus_minus_on_the_top_row() = forEachSize { l, _, _ ->
        for (id in 0..1) {
            val hit = l.hitTest(center(l.incrementButton(id)))
            assertEquals(LifeAction.Increment, hit?.action)
            assertTrue(center(l.incrementButton(id)).y > center(l.decrementButton(id)).y)
        }
    }

    @Test fun reset_sits_in_the_header_band_toward_the_screen_center() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val header = l.headerArea(id); val reset = l.resetButton(id); val label = l.labelArea(id)
            assertEquals(header.y, reset.y)
            assertEquals(header.height, reset.height)
            assertTrue(reset.x >= header.x && reset.right <= header.right)
            if (id % 2 == 1) assertTrue(reset.x < label.x) else assertTrue(reset.x > label.x)
            assertFalse(reset.overlaps(l.incrementButton(id)))
            assertFalse(reset.overlaps(l.decrementButton(id)))
        }
    }

    @Test fun neighbouring_reset_buttons_keep_a_gap() = forEachSize { l, _, _ ->
        assertTrue(l.resetButton(0).right < l.resetButton(1).x)
        assertTrue(l.resetButton(2).right < l.resetButton(3).x)
    }

    @Test fun header_splits_into_label_and_reset_and_number_takes_the_rest() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val value = l.valueArea(id); val header = l.headerArea(id); val number = l.numberArea(id)
            assertEquals(value.width, header.width)
            // 数値表示は中央側でラウンド表示の半分だけ縮む
            assertEquals(value.height, header.height + l.deckRow(id).height + number.height + l.roundArea().height / 2)
            assertEquals(value.width, number.width)
            assertFalse(header.overlaps(number))
            assertFalse(l.labelArea(id).overlaps(l.resetButton(id)))
            assertTrue(number.height > header.height) // 数値を最大限大きく
            if (id / 2 == 1) assertEquals(value.bottom, header.bottom) else assertEquals(value.y, header.y)
        }
    }

    @Test fun number_area_never_overlaps_any_button() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) for (other in 0 until PLAYER_COUNT) {
            val n = l.numberArea(id)
            assertFalse(n.overlaps(l.incrementButton(other)))
            assertFalse(n.overlaps(l.decrementButton(other)))
            for (b in allButtons(l, other)) assertFalse(n.overlaps(b))
        }
    }

    // --- 山札の行（2026-12-20） ---

    @Test fun deck_row_sits_just_inside_the_header() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val header = l.headerArea(id); val row = l.deckRow(id); val value = l.valueArea(id)
            assertTrue(row.height > 0)
            assertEquals(value.x, row.x); assertEquals(value.width, row.width)
            if (id / 2 == 1) assertEquals(header.y, row.bottom) else assertEquals(header.bottom, row.y)
        }
    }

    @Test fun deck_row_is_filled_by_four_buttons_in_player_order() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val row = l.deckRow(id)
            val slots = QuadLayout.DECK_BUTTONS.map { l.deckButton(id, it) }
            assertEquals(row.width, slots.sumOf { it.width })
            for (s in slots) { assertEquals(row.y, s.y); assertEquals(row.height, s.height) }
            for (i in slots.indices) for (j in i + 1 until slots.size) assertFalse(slots[i].overlaps(slots[j]))
            // 本人の視点で左から −3, −4, −5, 戻す。180°回転の領域では画面上で右から並ぶ。
            val xs = slots.map { it.x }
            if (l.orientationOf(id) == Orientation.UpsideDown) assertEquals(xs.sortedDescending(), xs)
            else assertEquals(xs.sorted(), xs)
        }
    }

    @Test fun deck_buttons_hit_their_own_action() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            for (action in QuadLayout.DECK_BUTTONS) {
                val hit = assertNotNull(l.hitTest(center(l.deckButton(id, action))))
                assertEquals(id, hit.playerId); assertEquals(action, hit.action)
            }
        }
    }

    @Test fun deck_button_for_non_deck_action_is_empty() {
        val l = layoutOf(1920, 1200)
        assertEquals(0, l.deckButton(0, LifeAction.Increment).width)
        assertEquals(0, l.deckButton(-1, LifeAction.DeckRemove3).width)
    }

    @Test fun settings_button_is_below_the_round_and_inert_for_players() = forEachSize { l, w, _ ->
        val s = l.settingsButton(); val round = l.roundArea()
        assertTrue(s.width > 0 && s.height > 0)
        assertTrue(s.y > round.bottom)
        assertEquals(w / 2, s.x + s.width / 2, "画面の左右中央")
        assertTrue(l.settingsHitTest(center(s)))
        assertNull(l.hitTest(center(s)))
        assertNull(l.roundHitTest(center(s)))
        for (id in 0 until PLAYER_COUNT) {
            for (b in allButtons(l, id)) assertFalse(s.overlaps(b))
        }
    }

    @Test fun hit_test_maps_each_button_to_its_player_and_action() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val cases = listOf(
                l.incrementButton(id) to LifeAction.Increment,
                l.decrementButton(id) to LifeAction.Decrement,
                l.resetButton(id) to LifeAction.Reset,
            )
            for ((rect, action) in cases) {
                val hit = assertNotNull(l.hitTest(center(rect)))
                assertEquals(id, hit.playerId)
                assertEquals(action, hit.action)
            }
        }
    }

    @Test fun hit_test_ignores_points_outside_the_screen() = forEachSize { l, w, h ->
        for (p in listOf(Point(-1, 0), Point(0, -1), Point(w, 0), Point(0, h), Point(-100, -100), Point(w + 50, h + 50))) {
            assertNull(l.hitTest(p))
        }
    }

    @Test fun hit_test_ignores_the_number_area() = forEachSize { l, _, _ ->
        for (id in 0 until PLAYER_COUNT) {
            val n = l.numberArea(id)
            for (p in listOf(center(n), Point(n.x, n.y), Point(n.right - 1, n.y),
                Point(n.x, n.bottom - 1), Point(n.right - 1, n.bottom - 1))) {
                assertNull(l.hitTest(p))
            }
        }
    }

    @Test fun hit_test_result_always_matches_the_rect_containing_the_point() = forEachSize { l, w, h ->
        for (y in 0 until h) for (x in 0 until w) {
            val p = Point(x, y)
            val hit = l.hitTest(p) ?: continue
            assertTrue(l.panel(hit.playerId).contains(p))
            val rect = when (hit.action) {
                LifeAction.Increment -> l.incrementButton(hit.playerId)
                LifeAction.Decrement -> l.decrementButton(hit.playerId)
                LifeAction.Reset -> l.resetButton(hit.playerId)
                else -> l.deckButton(hit.playerId, hit.action)
            }
            assertTrue(rect.contains(p))
        }
    }

    @Test fun buttons_of_different_players_never_overlap() = forEachSize { l, _, _ ->
        val rects = (0 until PLAYER_COUNT).flatMap { allButtons(l, it) } +
            listOf(l.roundIncrementButton(), l.roundDecrementButton(), l.settingsButton())
        for (i in rects.indices) for (j in i + 1 until rects.size) assertFalse(rects[i].overlaps(rects[j]))
    }

    @Test fun layout_stays_valid_on_unusual_screen_sizes() {
        for ((w, h) in listOf(320 to 240, 240 to 320, 480 to 320, 64 to 48, 33 to 25, 1201 to 801)) {
            val l = layoutOf(w, h)
            for (id in 0 until PLAYER_COUNT) {
                val panel = l.panel(id)
                assertTrue(panel.width > 0 && panel.height > 0)
                for (r in allButtons(l, id) + listOf(l.numberArea(id), l.labelArea(id))) {
                    assertTrue(r.width > 0 && r.height > 0)
                    assertTrue(r.x >= panel.x && r.right <= panel.right)
                    assertTrue(r.y >= panel.y && r.bottom <= panel.bottom)
                }
            }
        }
    }

    @Test fun invalid_player_id_returns_empty_rects() {
        val l = layoutOf(1920, 1200)
        for (id in intArrayOf(-1, PLAYER_COUNT, 1000)) {
            for (r in listOf(l.panel(id), l.incrementButton(id), l.decrementButton(id), l.resetButton(id), l.numberArea(id))) {
                assertEquals(0, r.width)
            }
            assertFalse(l.panel(id).contains(Point(0, 0)))
        }
    }
}
