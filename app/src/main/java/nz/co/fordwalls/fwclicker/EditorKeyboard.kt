package nz.co.fordwalls.fwclicker

import android.app.AlertDialog
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView

private fun hideEditorKeyboard(view:View){
    (view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.hideSoftInputFromWindow(view.windowToken,0)
}
fun configureEditorInput(field:EditText){
    field.setSingleLine(true)
    field.imeOptions=EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
    field.setOnEditorActionListener{v,id,event->
        if(id==EditorInfo.IME_ACTION_DONE || (event!=null && event.keyCode==android.view.KeyEvent.KEYCODE_ENTER && event.action==android.view.KeyEvent.ACTION_UP)){
            hideEditorKeyboard(v);v.clearFocus();true
        }else false
    }
}
/** Tapping the form outside a text field dismisses the IME without eating the tap. */
class EditorScroll(ctx:Context):ScrollView(ctx){
    init{isFillViewport=true;isFocusableInTouchMode=true;descendantFocusability=ViewGroup.FOCUS_BEFORE_DESCENDANTS}
    override fun dispatchTouchEvent(event:MotionEvent):Boolean{
        if(event.actionMasked==MotionEvent.ACTION_DOWN){
            val focused=findFocus()
            if(focused is EditText){
                val loc=IntArray(2);focused.getLocationOnScreen(loc)
                val inside=event.rawX>=loc[0]&&event.rawX<loc[0]+focused.width&&event.rawY>=loc[1]&&event.rawY<loc[1]+focused.height
                if(!inside){hideEditorKeyboard(focused);focused.clearFocus();requestFocus()}
            }
        }
        return super.dispatchTouchEvent(event)
    }
}
fun editorScroll(ctx:Context,body:LinearLayout):ScrollView=EditorScroll(ctx).apply{addView(body);requestFocus()}
fun prepareEditorWindow(dialog:AlertDialog){
    dialog.window?.apply{
        clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        @Suppress("DEPRECATION")
        setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    }
    dialog.setCanceledOnTouchOutside(true)
}
fun finishEditorWindow(dialog:AlertDialog){
    val decor=dialog.window?.decorView?:return
    decor.findFocus()?.let{if(it is EditText){hideEditorKeyboard(it);it.clearFocus()}}
    decor.isFocusableInTouchMode=true;decor.requestFocus()
}
