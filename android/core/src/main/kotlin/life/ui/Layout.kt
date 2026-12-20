package life.ui

import life.application.LifeAction
import life.application.LifeCommand
import life.application.RoundAction
import life.domain.LifeState
import life.domain.PLAYER_COUNT

// 2×2の論理レイアウトと操作対象判定。画面寸法は注入する。
// プレイヤー配置: 0=左上(P1) 1=右上(P2) 2=左下(P3) 3=右下(P4)
// 画面中央（4枚の角が集まる所）に卓全体のラウンド表示 [− ROUND n +] を重ねる。

private fun clampInt(value: Int, low: Int, high: Int): Int = when {
    high < low -> low
    value < low -> low
    value > high -> high
    else -> value
}

data class LayoutConfig(
    val screenWidth: Int,
    val screenHeight: Int,
    val buttonStripWidth: Int, // 画面外側に沿う ± 帯の幅
    val headerHeight: Int,     // 画面外周側の帯（ラベルとリセットを並べる）の高さ
    val resetWidth: Int,       // 帯の中でリセットが占める幅
    val resetGap: Int,         // 画面中央側に空ける間隔（隣のプレイヤーのリセットとの誤タップ防止）
    val roundWidth: Int = 0,   // 中央のラウンド表示の幅（0なら表示しない）
    val roundHeight: Int = 0,  // 同・高さ。この分だけ各プレイヤーの数値表示が中央側で縮む
    val deckRowHeight: Int = 0, // 帯の内側に並べる山札の操作の行（−3 −4 −5 戻す）の高さ。0なら置かない
    val settingsSize: Int = 0,  // ラウンド表示の下に置く「設定へ」ボタンの直径。0なら置かない
) {
    companion object {
        // 画面寸法から比率で各寸法を決める。極小画面でも帯が領域を食い潰さないよう制限する。
        fun forScreen(screenWidth: Int, screenHeight: Int): LayoutConfig {
            val panelWidth = screenWidth / 2
            val panelHeight = screenHeight / 2
            val shorterSide = minOf(panelWidth, panelHeight)
            return LayoutConfig(
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                buttonStripWidth = clampInt(panelWidth * 28 / 100, 1, panelWidth - 1),
                headerHeight = clampInt(panelHeight * 26 / 100, 1, panelHeight - 1),
                resetWidth = clampInt(shorterSide * 30 / 100, 1, shorterSide - 1),
                resetGap = clampInt(shorterSide / 30, 0, shorterSide / 4),
                roundWidth = screenWidth * 36 / 100,
                roundHeight = screenHeight * 13 / 100,
                deckRowHeight = panelHeight * 22 / 100,
                settingsSize = screenHeight * 9 / 100,
            )
        }
    }
}

class QuadLayout(val config: LayoutConfig) {
    private fun isRightColumn(id: Int) = id % 2 == 1
    private fun isBottomRow(id: Int) = id / 2 == 1

    // 平置き前提。上行(P1/P2)は対面に座るプレイヤーが読むため180°回転させる。
    fun orientationOf(playerId: Int): Orientation {
        if (!LifeState.isValidPlayer(playerId)) return Orientation.Normal
        return if (isBottomRow(playerId)) Orientation.Normal else Orientation.UpsideDown
    }

    // 以下はすべて有効ID(0〜3)が前提。無効IDでは幅・高さ0の Rect を返す。
    fun panel(playerId: Int): Rect {
        if (!LifeState.isValidPlayer(playerId)) return Rect.EMPTY
        // 奇数解像度でも隙間が出ないよう、右列・下行が余りを受け持つ。
        val leftWidth = config.screenWidth / 2
        val topHeight = config.screenHeight / 2
        val x = if (isRightColumn(playerId)) leftWidth else 0
        val width = if (isRightColumn(playerId)) config.screenWidth - leftWidth else leftWidth
        val y = if (isBottomRow(playerId)) topHeight else 0
        val height = if (isBottomRow(playerId)) config.screenHeight - topHeight else topHeight
        return Rect(x, y, width, height)
    }

    private fun buttonStrip(playerId: Int): Rect {
        val area = panel(playerId)
        if (area.width == 0) return Rect.EMPTY
        val stripWidth = clampInt(config.buttonStripWidth, 1, area.width)
        // 画面外側（左列は左端、右列は右端）に沿わせる。
        val x = if (isRightColumn(playerId)) area.right - stripWidth else area.x
        return Rect(x, area.y, stripWidth, area.height)
    }

    private fun stripUpperHalf(playerId: Int): Rect {
        val s = buttonStrip(playerId)
        return if (s.width == 0) Rect.EMPTY else Rect(s.x, s.y, s.width, s.height / 2)
    }

    private fun stripLowerHalf(playerId: Int): Rect {
        val s = buttonStrip(playerId)
        if (s.width == 0) return Rect.EMPTY
        val upper = s.height / 2
        return Rect(s.x, s.y + upper, s.width, s.height - upper)
    }

    // 本人の視点で上が + になるように置く。180°回転の領域では画面上の下半分が + になる。
    fun incrementButton(playerId: Int): Rect =
        if (orientationOf(playerId) == Orientation.UpsideDown) stripLowerHalf(playerId) else stripUpperHalf(playerId)

    fun decrementButton(playerId: Int): Rect =
        if (orientationOf(playerId) == Orientation.UpsideDown) stripUpperHalf(playerId) else stripLowerHalf(playerId)

    // ± を除いた表示域
    fun valueArea(playerId: Int): Rect {
        val area = panel(playerId)
        if (area.width == 0) return Rect.EMPTY
        val strip = buttonStrip(playerId)
        val x = if (isRightColumn(playerId)) area.x else area.x + strip.width
        return Rect(x, area.y, area.width - strip.width, area.height)
    }

    // 外周側（上行は上端、下行は下端）の帯。ラベルとリセットを並べる。
    fun headerArea(playerId: Int): Rect {
        val value = valueArea(playerId)
        if (value.width == 0) return Rect.EMPTY
        val height = clampInt(config.headerHeight, 1, value.height - 1)
        val y = if (isBottomRow(playerId)) value.bottom - height else value.y
        return Rect(value.x, y, value.width, height)
    }

    // ± とは反対側（画面中央寄り）に置き、増減操作の指の軌道から離す。
    fun resetButton(playerId: Int): Rect {
        val header = headerArea(playerId)
        if (header.width == 0) return Rect.EMPTY
        val width = clampInt(config.resetWidth, 1, header.width - 1)
        val gap = clampInt(config.resetGap, 0, header.width - width)
        val x = if (isRightColumn(playerId)) header.x + gap else header.right - gap - width
        return Rect(x, header.y, width, header.height)
    }

    // 帯のうちリセットより画面外側の部分。
    fun labelArea(playerId: Int): Rect {
        val header = headerArea(playerId)
        if (header.width == 0) return Rect.EMPTY
        val reset = resetButton(playerId)
        val x = if (isRightColumn(playerId)) reset.right else header.x
        val width = if (isRightColumn(playerId)) header.right - reset.right else reset.x - header.x
        return Rect(x, header.y, maxOf(width, 1), header.height)
    }

    // 帯のすぐ内側（画面中央寄り）の山札の操作の行。本人の視点で左から [−3][−4][−5][戻す]。
    // 残枚数はライフの数値表示に「ライフ / 残枚数」で並べる（2026-12-20 人間の指示）。
    // deckRowHeight が 0 なら高さ0（置かない）。数値表示が1px以上残るよう制限する。
    fun deckRow(playerId: Int): Rect {
        val header = headerArea(playerId)
        if (header.width == 0 || config.deckRowHeight <= 0) return Rect(header.x, header.y, header.width, 0)
        val value = valueArea(playerId)
        val height = clampInt(config.deckRowHeight, 0, value.height - header.height - 1)
        val y = if (isBottomRow(playerId)) header.y - height else header.bottom
        return Rect(value.x, y, value.width, height)
    }

    // 行の中の区画。本人の視点で左から等幅で並べ、180°回転の領域では画面上の左右を逆にする。
    // 端数は最後（戻す）が受け持つ。
    private fun deckSlot(playerId: Int, slot: Int): Rect {
        val row = deckRow(playerId)
        if (row.width == 0 || row.height == 0) return Rect.EMPTY
        val unit = row.width / DECK_BUTTONS.size
        val offset = unit * slot
        val width = if (slot == DECK_BUTTONS.size - 1) row.width - offset else unit
        if (width <= 0) return Rect.EMPTY
        val x = if (orientationOf(playerId) == Orientation.UpsideDown) row.right - offset - width else row.x + offset
        return Rect(x, row.y, width, row.height)
    }

    // 山札の操作ボタン（DeckRemove3/4/5・DeckUndo）。それ以外の操作では EMPTY。
    fun deckButton(playerId: Int, action: LifeAction): Rect {
        val index = DECK_BUTTONS.indexOf(action)
        return if (index < 0) Rect.EMPTY else deckSlot(playerId, index)
    }

    // 現在値。他のどの操作領域とも、中央のラウンド表示とも重ならない。
    fun numberArea(playerId: Int): Rect {
        val value = valueArea(playerId)
        if (value.width == 0) return Rect.EMPTY
        val outer = headerArea(playerId).height + deckRow(playerId).height
        val inset = roundHalfHeight()
        val y = if (isBottomRow(playerId)) value.y + inset else value.y + outer
        return Rect(value.x, y, value.width, value.height - outer - inset)
    }

    // ラウンド表示の上下の半分の高さ。上下どちらの数値表示も1px以上残るよう制限する。
    private fun roundHalfHeight(): Int {
        val top = valueArea(0).height - headerArea(0).height - deckRow(0).height
        val bottom = valueArea(2).height - headerArea(2).height - deckRow(2).height
        return clampInt((config.roundHeight + 1) / 2, 0, minOf(top, bottom) - 1)
    }

    // 「設定へ」ボタン。ラウンド表示のすぐ下（下段2人の数値表示の内側の角）に置く。
    // 数値表示は操作対象外なので、ここに置いても他の操作とは重ならない。置けないときは EMPTY。
    fun settingsButton(): Rect {
        if (config.settingsSize <= 0) return Rect.EMPTY
        val round = roundArea()
        val gap = config.settingsSize / 6
        val top = if (round.height == 0) config.screenHeight / 2 + gap else round.bottom + gap
        val center = config.screenWidth / 2
        val maxHeight = numberArea(2).bottom - top
        val maxHalfWidth = minOf(center - valueArea(2).x, valueArea(3).right - center)
        val size = minOf(config.settingsSize, maxHeight, maxHalfWidth * 2)
        if (size <= 0) return Rect.EMPTY
        return Rect(center - size / 2, top, size, size)
    }

    fun settingsHitTest(point: Point): Boolean = settingsButton().contains(point)

    // 横方向の半分の幅。左右の ± 帯に届かないよう制限する。
    private fun roundHalfWidth(): Int {
        val center = config.screenWidth / 2
        val leftLimit = center - valueArea(0).x
        val rightLimit = valueArea(1).right - center
        return clampInt(config.roundWidth / 2, 0, minOf(leftLimit, rightLimit))
    }

    // 画面中央のラウンド表示全体。数値表示（操作対象外）の内側の角だけを占め、± やリセットには掛からない。
    fun roundArea(): Rect {
        val halfW = roundHalfWidth()
        val halfH = roundHalfHeight()
        if (halfW == 0 || halfH == 0) return Rect.EMPTY
        return Rect(config.screenWidth / 2 - halfW, config.screenHeight / 2 - halfH, halfW * 2, halfH * 2)
    }

    // 左端が −、右端が +（下段の視点）。記号は 180° 回しても同じ形なので上段からも読める。
    private fun roundButtonWidth(): Int {
        val r = roundArea()
        return if (r.width == 0) 0 else clampInt(r.height, 1, r.width / 3)
    }

    fun roundDecrementButton(): Rect {
        val r = roundArea()
        return if (r.width == 0) Rect.EMPTY else Rect(r.x, r.y, roundButtonWidth(), r.height)
    }

    fun roundIncrementButton(): Rect {
        val r = roundArea()
        if (r.width == 0) return Rect.EMPTY
        val w = roundButtonWidth()
        return Rect(r.right - w, r.y, w, r.height)
    }

    // ± に挟まれた表示部。タップしても何も起きない。
    fun roundValueArea(): Rect {
        val r = roundArea()
        if (r.width == 0) return Rect.EMPTY
        val w = roundButtonWidth()
        return Rect(r.x + w, r.y, r.width - 2 * w, r.height)
    }

    // ラウンドの ± に当たったときだけ返す。
    fun roundHitTest(point: Point): RoundAction? = when {
        roundDecrementButton().contains(point) -> RoundAction.Decrement
        roundIncrementButton().contains(point) -> RoundAction.Increment
        else -> null
    }

    // 画面内のどの操作にも当たらない場合は null。
    fun hitTest(point: Point): LifeCommand? {
        if (point.x < 0 || point.y < 0 || point.x >= config.screenWidth || point.y >= config.screenHeight) {
            return null
        }
        if (roundArea().contains(point)) return null  // ラウンド表示の上はプレイヤー操作にしない（roundHitTest で扱う）
        if (settingsButton().contains(point)) return null  // 「設定へ」は settingsHitTest で扱う
        for (id in 0 until PLAYER_COUNT) {
            if (!panel(id).contains(point)) continue
            return when {
                resetButton(id).contains(point) -> LifeCommand(id, LifeAction.Reset)
                incrementButton(id).contains(point) -> LifeCommand(id, LifeAction.Increment)
                decrementButton(id).contains(point) -> LifeCommand(id, LifeAction.Decrement)
                else -> DECK_BUTTONS.firstOrNull { deckButton(id, it).contains(point) }?.let { LifeCommand(id, it) }
                // 見つからなければ領域内だが操作対象外（数値表示部・ラベル）
            }
        }
        return null
    }

    companion object {
        // 本人の視点で左から並ぶ順。
        val DECK_BUTTONS = listOf(LifeAction.DeckRemove3, LifeAction.DeckRemove4, LifeAction.DeckRemove5, LifeAction.DeckUndo)
    }
}
