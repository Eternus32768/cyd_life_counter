package app.lifecounter

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Surface
import android.view.View
import android.view.ViewGroup

// 中身を常に「端末に対して同じ向きの横画面」で表示する入れ物。
//
// 背景（2026-12-20 実機 T60Mini, Android 17）: 大画面の端末はアプリの screenOrientation を無視し、
// 縦向きの画面に横長の窓を小さく表示する（レターボックス）。そこでアプリは向きを要求せず全画面を受け取り、
// 画面の回転（Display.rotation）を打ち消す角度で中身を回す。端末の自動回転で画面が回っても、
// 卓上の中身は端末に対して動かない（平置きの座席と P1〜P4 の対応が保たれる）。
//
// 子 View は1つ。回転は View.rotation で行うため、タッチ座標の変換は ViewGroup が行う。
class LandscapeContainer(context: Context) : ViewGroup(context) {
    private val displayManager = context.getSystemService(DisplayManager::class.java)

    // 180° 回転は画面サイズが変わらないため構成変更が来ない。回転の変化を直接受けて置き直す。
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == display?.displayId) requestLayout()
        }
    }

    var content: View? = null
        set(value) {
            if (field === value) return
            removeAllViews()
            field = value
            if (value != null) addView(value)
        }

    // 中身の回転角（時計回り、度）。端末の自然な向き（T60Mini は縦）を 90° 回した横向きを基準にする。
    private fun contentRotation(): Int {
        val displayDeg = when (display?.rotation ?: Surface.ROTATION_90) {
            Surface.ROTATION_0 -> 0
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            else -> 270
        }
        return Math.floorMod(displayDeg - TARGET_DEG, 360)
    }

    private fun isQuarterTurn(deg: Int) = deg == 90 || deg == 270

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        val child = content ?: return
        val (cw, ch) = if (isQuarterTurn(contentRotation())) h to w else w to h
        child.measure(
            MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY),
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val child = content ?: return
        val w = r - l
        val h = b - t
        val cw = child.measuredWidth
        val ch = child.measuredHeight
        // 中心を合わせて置き、中心まわりに回す。
        val left = (w - cw) / 2
        val top = (h - ch) / 2
        child.layout(left, top, left + cw, top + ch)
        child.pivotX = cw / 2f
        child.pivotY = ch / 2f
        child.rotation = contentRotation().toFloat()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        displayManager?.registerDisplayListener(displayListener, handler)
    }

    override fun onDetachedFromWindow() {
        displayManager?.unregisterDisplayListener(displayListener)
        super.onDetachedFromWindow()
    }

    private companion object {
        // 基準の横向き = 画面回転 ROTATION_90 のときの向き（そのとき中身は回さない）。
        const val TARGET_DEG = 90
    }
}
