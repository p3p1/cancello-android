package dev.p3p1.cancello

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Piccoli mattoni grafici condivisi dalle due schermate (tema "Notte"). */
fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

fun Context.color(id: Int): Int = getColor(id)

fun Context.rounded(fill: Int, radiusDp: Int): GradientDrawable = GradientDrawable().apply {
    setColor(color(fill))
    cornerRadius = dp(radiusDp).toFloat()
}

fun Context.ripple(content: Drawable): RippleDrawable =
    RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, null)

fun Context.label(text: String, size: Float, colorId: Int = R.color.casa_text, bold: Boolean = false): TextView =
    TextView(this).also {
        it.text = text
        it.textSize = size
        it.setTextColor(color(colorId))
        if (bold) it.typeface = Typeface.DEFAULT_BOLD
    }

fun Context.pill(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
    Button(this).also {
        it.text = text
        it.isAllCaps = false
        it.textSize = 16f
        it.stateListAnimator = null
        it.minimumHeight = dp(52)
        it.setTextColor(color(if (primary) R.color.casa_on_accent else R.color.casa_text))
        it.background = ripple(rounded(if (primary) R.color.casa_accent else R.color.casa_chip, 26))
        it.setOnClickListener { _ -> onClick() }
    }

fun Context.panel(vararg children: View): LinearLayout = LinearLayout(this).also { panel ->
    panel.orientation = LinearLayout.VERTICAL
    panel.background = rounded(R.color.casa_card, 24)
    panel.setPadding(dp(20), dp(18), dp(20), dp(18))
    children.forEach { panel.addView(it, matchWidth(top = 10)) }
}

fun Context.matchWidth(top: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(top) }

/** Con targetSdk 35 la finestra va sotto le barre di sistema: si aggiunge il loro spazio. */
fun View.padForSystemBars() {
    val left = paddingLeft
    val top = paddingTop
    val right = paddingRight
    val bottom = paddingBottom
    setOnApplyWindowInsetsListener { view, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
        view.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom + bars.bottom)
        insets
    }
}
