package life.application

import life.domain.DEFAULT_DECK_SIZE
import life.domain.DeckState
import life.domain.LifeState
import life.domain.RoundState

// コマンドの検証・適用と状態取得。入力経路を知らない。
class LifeEngine(
    private val initialValue: Int = life.domain.INITIAL_VALUE,
    deckSize: Int = DEFAULT_DECK_SIZE,
) {
    private var state = LifeState(initialValue)
    private var round = RoundState()
    private val deck = DeckState(deckSize)

    // 有効な操作として処理したとき true。無効IDや Int の端、山札が変わらない操作では false で状態は不変。
    fun apply(command: LifeCommand): Boolean = when (command.action) {
        LifeAction.Increment -> state.increment(command.playerId)
        LifeAction.Decrement -> state.decrement(command.playerId)
        LifeAction.Reset -> state.reset(command.playerId)
        LifeAction.DeckRemove3, LifeAction.DeckRemove4, LifeAction.DeckRemove5 ->
            deck.remove(command.playerId, command.action.deckRemoval)
        LifeAction.DeckUndo -> deck.undo(command.playerId)
    }

    // ゲーム開始。ライフ・ラウンド・山札・取り消し履歴をすべて初期状態にする。
    fun startGame(deckSize: Int) {
        state = LifeState(initialValue)
        round = RoundState()
        deck.start(deckSize)
    }

    fun valueOf(playerId: Int): Int = state.valueOf(playerId)

    fun snapshot(): List<Int> = state.snapshot()

    fun deckOf(playerId: Int): Int = deck.valueOf(playerId)

    fun deckSnapshot(): List<Int> = deck.snapshot()

    fun canUndoDeck(playerId: Int): Boolean = deck.canUndo(playerId)

    // 値が変わったとき true。ラウンドは 1 未満にならない。
    fun applyRound(action: RoundAction): Boolean = when (action) {
        RoundAction.Increment -> round.increment()
        RoundAction.Decrement -> round.decrement()
    }

    fun round(): Int = round.value
}
