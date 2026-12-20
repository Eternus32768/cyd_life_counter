package life.application

// 入力装置に依存しない共通コマンド。タッチ・将来の通信はすべてこの形に正規化する。

// deckRemoval: 山札を減らす枚数（山札の減少操作のみ 0 以外）。
enum class LifeAction(val deckRemoval: Int = 0) {
    Increment,
    Decrement,
    Reset,
    DeckRemove3(3),
    DeckRemove4(4),
    DeckRemove5(5),
    DeckUndo,          // 山札の直前の操作を取り消す
}

data class LifeCommand(val playerId: Int, val action: LifeAction)

// 卓全体のラウンド操作。プレイヤーに属さないため LifeCommand とは別にする。
enum class RoundAction { Increment, Decrement }
