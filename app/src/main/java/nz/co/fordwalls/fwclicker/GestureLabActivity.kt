package nz.co.fordwalls.fwclicker

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.os.Build
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Toast
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** Local test target: no accessibility API used by the canvas itself. */
class GestureLabActivity: Activity(){
    private lateinit var controls: LinearLayout
    private var fullCanvas = false
    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }
    private fun setFullCanvas(value: Boolean) {
        fullCanvas = value
        controls.visibility = if (value) View.GONE else View.VISIBLE
        hideSystemBars()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("fullCanvas", fullCanvas)
        super.onSaveInstanceState(outState)
    }
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (fullCanvas) setFullCanvas(false) else super.onBackPressed()
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(FwTheme.background)}
        controls=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(FwTheme.dp(this@GestureLabActivity,14),FwTheme.dp(this@GestureLabActivity,10),FwTheme.dp(this@GestureLabActivity,14),FwTheme.dp(this@GestureLabActivity,10));background=FwTheme.surface(this@GestureLabActivity,0xFF233D59.toInt(),FwTheme.panel,0)}
        val title=TextView(this).apply{text="Gesture Lab";textSize=24f;setTextColor(FwTheme.gold);typeface=Typeface.create("serif",Typeface.BOLD)}
        val instructions=TextView(this).apply{text="Both Android bars are hidden. Full canvas hides these controls too; swipe inward from an edge to reveal system navigation, then use Back to restore lab controls.";textSize=13f;setTextColor(FwTheme.muted)}
        val status=TextView(this).apply{textSize=14f;setTextColor(FwTheme.ice);typeface=Typeface.MONOSPACE;text="DOWN 0  •  UP 0  •  CANCEL 0\nFingers 0  •  Peak 0  •  MOVE 0\nLast contact 0 ms"}
        val canvas=LabView(this){status.text=it}
        val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        fun button(text:String,action:()->Unit)=Button(this).apply{this.text=text;isAllCaps=false;minWidth=0;minimumWidth=0;setPadding(4,0,4,0);FwTheme.textControl(this,text=="Full canvas");setOnClickListener{action()}}
        fun addButton(text:String,action:()->Unit){bar.addView(button(text,action),LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(2,6,2,2)})}
        addButton("Clear"){canvas.reset()}
        addButton("Toolbar"){ClickService.instance?.showToolbar()}
        addButton("Full canvas"){
            setFullCanvas(true)
            Toast.makeText(this,"Swipe from an edge, then Back to restore lab controls",Toast.LENGTH_SHORT).show()
        }
        addButton("Back"){finish()}
        controls.addView(title);controls.addView(instructions);controls.addView(status);controls.addView(bar)
        root.addView(controls);root.addView(canvas,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
        setFullCanvas(savedInstanceState?.getBoolean("fullCanvas") ?: false)
    }
    private class LabView(context:Context,val report:(String)->Unit):View(context){
        private val path=Path();private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        private var downs=0;private var ups=0;private var cancels=0;private var moves=0;private var start=0L;private var lastDuration=0L;private var peak=0
        private val active=linkedMapOf<Int,Pt>();private val traces=linkedMapOf<Int,Path>()
        fun reset(){downs=0;ups=0;cancels=0;moves=0;lastDuration=0;peak=active.size;path.reset();traces.clear();active.forEach{(id,pt)->traces[id]=Path().apply{moveTo(pt.x,pt.y)}};update();invalidate()}
        private fun update(){report("DOWN $downs  •  UP $ups  •  CANCEL $cancels\nFingers ${active.size}  •  Peak $peak  •  MOVE $moves\nLast contact ${lastDuration} ms")}
        private fun add(e:MotionEvent,i:Int){val id=e.getPointerId(i);val pt=Pt(e.getX(i),e.getY(i));downs++;active[id]=pt;traces[id]=Path().apply{moveTo(pt.x,pt.y)};peak=maxOf(peak,active.size)}
        private fun move(e:MotionEvent,i:Int){val id=e.getPointerId(i);val trace=traces[id]?:return;for(j in 0 until e.historySize)trace.lineTo(e.getHistoricalX(i,j),e.getHistoricalY(i,j));val pt=Pt(e.getX(i),e.getY(i));trace.lineTo(pt.x,pt.y);active[id]=pt}
        private fun remove(e:MotionEvent,i:Int){val id=e.getPointerId(i);move(e,i);traces.remove(id)?.let{path.addPath(it)};active.remove(id);ups++}
        override fun onTouchEvent(e:MotionEvent):Boolean{
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{active.clear();traces.clear();start=e.eventTime;add(e,e.actionIndex)}
                MotionEvent.ACTION_POINTER_DOWN->add(e,e.actionIndex)
                MotionEvent.ACTION_MOVE->{for(i in 0 until e.pointerCount)move(e,i);moves++}
                MotionEvent.ACTION_POINTER_UP->remove(e,e.actionIndex)
                MotionEvent.ACTION_UP->{remove(e,e.actionIndex);lastDuration=e.eventTime-start;performClick()}
                MotionEvent.ACTION_CANCEL->{cancels++;lastDuration=e.eventTime-start;traces.values.forEach{path.addPath(it)};traces.clear();active.clear()}
            };update();invalidate();return true
        }
        override fun performClick():Boolean{super.performClick();return true}
        override fun onDraw(c:Canvas){c.drawColor(FwTheme.background);paint.color=FwTheme.line;paint.strokeWidth=1f;paint.style=Paint.Style.STROKE;val interval=(32*resources.displayMetrics.density).roundToInt().coerceAtLeast(1);for(i in 0..width step interval)c.drawLine(i.toFloat(),0f,i.toFloat(),height.toFloat(),paint);for(i in 0..height step interval)c.drawLine(0f,i.toFloat(),width.toFloat(),i.toFloat(),paint);paint.color=FwTheme.ice;paint.strokeWidth=5f;paint.strokeJoin=Paint.Join.ROUND;paint.strokeCap=Paint.Cap.ROUND;c.drawPath(path,paint);traces.values.forEach{c.drawPath(it,paint)};paint.style=Paint.Style.FILL;active.values.forEach{c.drawCircle(it.x,it.y,12f,paint)}}
    }
}
