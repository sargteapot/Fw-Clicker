package nz.co.fordwalls.fwclicker

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.widget.TextView
import kotlin.math.roundToInt

/** Shared Falcon Blue styling, matching the FW software collection. No gesture logic. */
object FwTheme {
    val background=0xFF101923.toInt()
    val panel=0xFF172431.toInt()
    val line=0xFF324253.toInt()
    val text=0xFFF3F5F8.toInt()
    val muted=0xFFA9B8C9.toInt()
    val blue=0xFF1557A6.toInt()
    val ice=0xFF80BAFF.toInt()
    val gold=0xFFD3B67D.toInt()
    val purple=0xFFE8A0FF.toInt()
    val green=0xFF65D99A.toInt()
    val red=0xFFFF777B.toInt()
    val orange=0xFFFFB45D.toInt()
    fun dp(ctx:Context,n:Int)=(n*ctx.resources.displayMetrics.density).roundToInt()
    fun surface(ctx:Context,top:Int=0xFF213448.toInt(),bottom:Int=panel,radius:Int=14,stroke:Int=line):GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(top,bottom)).apply {
            cornerRadius=dp(ctx,radius).toFloat();setStroke(dp(ctx,1),stroke)
        }
    fun control(ctx:Context,primary:Boolean=false,radius:Int=10):Drawable {
        val normal=if(primary)surface(ctx,0xFF286FC4.toInt(),blue,radius,0xFF578AC5.toInt()) else surface(ctx,0xFF26394C.toInt(),panel,radius)
        val ripple=RippleDrawable(ColorStateList.valueOf(0x3380BAFF),normal,null)
        return StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled),surface(ctx,0xFF18232E.toInt(),background,radius,0xFF293542.toInt()))
            addState(intArrayOf(),ripple)
        }
    }
    fun textControl(view:TextView,primary:Boolean=false,radius:Int=10){
        view.backgroundTintList=null;view.background=control(view.context,primary,radius)
        view.setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(0xFF758392.toInt(),Color.WHITE)))
    }
    fun iconFeedback(ctx:Context):Drawable=RippleDrawable(ColorStateList.valueOf(0x3380BAFF),null,GradientDrawable().apply{setColor(Color.WHITE);cornerRadius=dp(ctx,8).toFloat()})
}
