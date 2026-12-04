package life.domain

// 卓全体で1つのラウンド数。プレイヤーの値とは独立していて、プレイヤーのリセットでは変わらない。

const val INITIAL_ROUND: Int = 1
const val MIN_ROUND: Int = 1

class RoundState(initialRound: Int = INITIAL_ROUND) {
    var value: Int = maxOf(initialRound, MIN_ROUND)
        private set

    // 戻り値は「値が変わったか」。上は Int の端、下は MIN_ROUND で止まる。
    fun increment(): Boolean {
        if (value == Int.MAX_VALUE) return false
        value += 1
        return true
    }

    fun decrement(): Boolean {
        if (value <= MIN_ROUND) return false
        value -= 1
        return true
    }
}
