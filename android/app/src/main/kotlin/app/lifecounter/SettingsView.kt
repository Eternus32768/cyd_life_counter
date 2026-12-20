package app.lifecounter

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import life.domain.MAX_DECK_SIZE
import life.domain.MIN_DECK_SIZE
import life.domain.isValidDeckSize
import life.ui.Palette

// 設定画面。山札の初期枚数を入力して「ゲーム開始」を押す。
// 「戻る」はゲーム中に開いたときだけ出し、ゲームをそのまま続ける（入力した枚数は使わない・保存しない）。
// 値の保存と画面の切り替えは Activity が行う（onStart に正しい枚数を渡す）。
class SettingsView(
    context: Context,
    private val onStart: (deckSize: Int) -> Unit,
    private val onBack: () -> Unit,
) : LinearLayout(context) {
    private val palette = Palette.DEFAULT
    private val dp = resources.displayMetrics.density

    private val deckInput = EditText(context)
    private val error = TextView(context)
    private val back = Button(context)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(rgb(palette.background))

        addView(text("設定", 40f, bold = true), wrap().apply { bottomMargin = px(28) })

        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(text("デッキ初期枚数", 26f), wrap().apply { rightMargin = px(20) })
        deckInput.apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(MAX_DECK_SIZE.toString().length))
            // 横画面でキーボードが全画面の入力欄にならないようにする
            imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
            setSingleLine()
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minWidth = px(140)
            background = rounded(0xFFFFFF, 0.12f)
            setPadding(px(16), px(8), px(16), px(8))
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) { hideKeyboard(); true } else false
            }
        }
        row.addView(deckInput, wrap())
        row.addView(text("枚", 26f), wrap().apply { leftMargin = px(12) })
        addView(row, wrap())

        error.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTextColor(rgb(palette.roundHighlight))
            gravity = Gravity.CENTER
        }
        addView(error, wrap().apply { topMargin = px(12) })

        val buttons = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }
        back.apply {
            styleButton(this, "戻る", rounded(0xFFFFFF, 0.16f))
            setOnClickListener { hideKeyboard(); onBack() }
        }
        buttons.addView(back, wrap().apply { rightMargin = px(32) })
        val start = Button(context).apply {
            styleButton(this, "ゲーム開始", rounded(palette.panelDark[0], 1f))
            setOnClickListener { submit() }
        }
        buttons.addView(start, wrap())
        addView(buttons, wrap().apply { topMargin = px(24) })
    }

    private fun styleButton(b: Button, label: String, bg: GradientDrawable) = b.apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
        setTextColor(Color.WHITE)
        typeface = Typeface.create(Typeface.DEFAULT, 700, false)
        background = bg
        stateListAnimator = null
        setPadding(px(48), px(18), px(48), px(18))
    }

    // 画面を開くたびに、前回のゲーム開始で使った枚数を入れ直す。canGoBack はゲーム中かどうか（「戻る」を出すか）。
    fun show(deckSize: Int, canGoBack: Boolean) {
        deckInput.setText(deckSize.toString())
        deckInput.setSelection(deckInput.text.length)
        error.text = ""
        back.visibility = if (canGoBack) VISIBLE else GONE
    }

    private fun submit() {
        val size = deckInput.text.toString().trim().toIntOrNull()
        if (size == null || !isValidDeckSize(size)) {
            error.text = "${MIN_DECK_SIZE}〜${MAX_DECK_SIZE} の数字を入れてください"
            return
        }
        error.text = ""
        hideKeyboard()
        onStart(size)
    }

    fun hideKeyboard() {
        deckInput.clearFocus()
        context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(windowToken, 0)
    }

    private fun text(s: String, sp: Float, bold: Boolean = false) = TextView(context).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(Color.WHITE)
        if (bold) typeface = Typeface.create(Typeface.DEFAULT, 700, false)
    }

    private fun wrap() = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
    private fun px(v: Int) = (v * dp).toInt()
    private fun rgb(c: Int) = 0xFF000000.toInt() or (c and 0xFFFFFF)
    private fun rounded(c: Int, alpha: Float) = GradientDrawable().apply {
        cornerRadius = 16 * dp
        setColor(((alpha * 255f).toInt() shl 24) or (c and 0xFFFFFF))
    }
}
