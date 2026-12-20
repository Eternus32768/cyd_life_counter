package life.domain

// 各プレイヤーの山札の残り枚数。ライフの値とは独立していて、ライフのリセットでは変わらない。
// 2026-12-20 人間の依頼「デッキ残枚数」。仕様の判断は android/DECISIONS.md。

// 設定画面で未入力（初回起動）のときの山札の初期枚数。
const val DEFAULT_DECK_SIZE: Int = 40
const val MIN_DECK_SIZE: Int = 0
const val MAX_DECK_SIZE: Int = 999

fun isValidDeckSize(size: Int): Boolean = size in MIN_DECK_SIZE..MAX_DECK_SIZE

// 残枚数の表示の段階。0枚は赤系、1〜DECK_WARNING_AT 枚は黄色（注意色）。2026-12-20 人間の指示。
const val DECK_WARNING_AT: Int = 6

enum class DeckLevel { Normal, Warning, Empty }

fun deckLevel(count: Int): DeckLevel = when {
    count <= 0 -> DeckLevel.Empty
    count <= DECK_WARNING_AT -> DeckLevel.Warning
    else -> DeckLevel.Normal
}

class DeckState(initialSize: Int = DEFAULT_DECK_SIZE) {
    private val values = IntArray(PLAYER_COUNT)

    // 取り消し用に、操作前の枚数を積む。ゲーム開始で空にする。
    private val history = Array(PLAYER_COUNT) { ArrayDeque<Int>() }

    init {
        start(initialSize)
    }

    // 全員を同じ枚数にし、取り消し履歴を消す（ゲーム開始）。範囲外は端に寄せる。
    fun start(initialSize: Int) {
        values.fill(initialSize.coerceIn(MIN_DECK_SIZE, MAX_DECK_SIZE))
        history.forEach { it.clear() }
    }

    // 無効IDでは 0。
    fun valueOf(playerId: Int): Int = if (LifeState.isValidPlayer(playerId)) values[playerId] else 0

    // 戻り値は「値が変わったか」。0 より下にはならない（足りない分は 0 で止める）。
    // 既に 0 なら何もしない（取り消し履歴も積まない）。
    fun remove(playerId: Int, count: Int): Boolean {
        if (!LifeState.isValidPlayer(playerId) || count <= 0 || values[playerId] == 0) return false
        history[playerId].addLast(values[playerId])
        values[playerId] = maxOf(values[playerId] - count, 0)
        return true
    }

    // 直前の減少操作を取り消す。続けて押すとさらに前へ戻る。履歴が無ければ false。
    fun undo(playerId: Int): Boolean {
        if (!LifeState.isValidPlayer(playerId)) return false
        val previous = history[playerId].removeLastOrNull() ?: return false
        values[playerId] = previous
        return true
    }

    fun canUndo(playerId: Int): Boolean = LifeState.isValidPlayer(playerId) && history[playerId].isNotEmpty()

    fun snapshot(): List<Int> = values.toList()
}
