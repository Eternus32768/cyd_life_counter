package app.lifecounter

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import life.domain.DEFAULT_DECK_SIZE
import life.domain.isValidDeckSize

// 起動すると設定画面。「ゲーム開始」でメイン画面へ、メイン画面の「設定へ」で設定画面へ戻る。
// 1つの Activity で2つの View を差し替える（ゲームの状態はメイン画面の View が持ち続ける）。
// 設定画面で「ゲーム開始」を押さずに戻る（戻る操作）と、ゲームはそのまま続く。
class MainActivity : Activity() {
    private lateinit var game: LifeCounterView
    private lateinit var settings: SettingsView
    private lateinit var container: LandscapeContainer
    private var current: View? = null
    private var gameStarted = false

    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }

    // Android 13 以降の「戻る」。設定画面をゲーム中に開いたときだけ登録し、ゲームへ戻す。
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 平置きで卓上に置いたまま使うため、画面を消さない。
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        game = LifeCounterView(this) { showSettings() }
        settings = SettingsView(this, onStart = { size -> startGame(size) }, onBack = { showGame() })
        // 端末の向きに関係なく横画面で描く（LandscapeContainer）。
        container = LandscapeContainer(this)
        setContentView(container)
        showSettings()
    }

    // 前回ゲーム開始に使った枚数。初回や壊れた値なら既定値。
    private fun savedDeckSize(): Int {
        val v = prefs.getInt(KEY_DECK_SIZE, DEFAULT_DECK_SIZE)
        return if (isValidDeckSize(v)) v else DEFAULT_DECK_SIZE
    }

    private fun showSettings() {
        settings.show(savedDeckSize(), canGoBack = gameStarted)
        show(settings)
        setBackToGame(gameStarted)
    }

    private fun startGame(deckSize: Int) {
        prefs.edit().putInt(KEY_DECK_SIZE, deckSize).apply()
        game.startGame(deckSize)
        gameStarted = true
        showGame()
    }

    private fun showGame() {
        settings.hideKeyboard()
        show(game)
        setBackToGame(false)
    }

    private fun show(view: View) {
        if (current === view) return
        container.content = view
        current = view
        hideSystemBars()
    }

    private fun setBackToGame(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val dispatcher = onBackInvokedDispatcher
        backCallback?.let { dispatcher.unregisterOnBackInvokedCallback(it) }
        backCallback = null
        if (enabled) {
            val cb = OnBackInvokedCallback { showGame() }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb)
            backCallback = cb
        }
    }

    // Android 12 以前の「戻る」。
    @Deprecated("Android 13 以降は OnBackInvokedCallback で処理する")
    override fun onBackPressed() {
        if (current === settings && gameStarted) showGame() else @Suppress("DEPRECATION") super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    // ナビゲーションバー等を隠し、画面全体を4領域に使う。端のスワイプで一時的に出る。
    private fun hideSystemBars() {
        window.insetsController?.apply {
            hide(WindowInsets.Type.systemBars())
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private companion object {
        const val PREFS = "settings"
        const val KEY_DECK_SIZE = "deck_initial_size"
    }
}
