package nz.co.fordwalls.fwclicker

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.view.WindowManager
import android.widget.*
import kotlin.math.roundToInt

class ActionEditor(private val ctx:Context,private val overlay:Boolean=false){
    private val muted=FwTheme.muted
    private fun dp(n:Int)=(n*ctx.resources.displayMetrics.density).roundToInt()
    private fun toast(s:String)=Toast.makeText(ctx,s,Toast.LENGTH_SHORT).show()
    private fun label(s:String,size:Float=14f,color:Int=Color.WHITE)=TextView(ctx).apply{text=s;textSize=size;setTextColor(color);setPadding(0,dp(4),0,dp(4))}
    private fun col()=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL}
    private fun edit(value:String,hint:String="",numeric:Boolean=false)=EditText(ctx).apply{setText(value);this.hint=hint;setSingleLine(true);inputType=if(numeric)InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT;setSelection(text.length);configureEditorInput(this)}
    private fun readSpan(e:EditText,min:Long,max:Long):Span{
        val parts=e.text.toString().trim().split(Regex("\\s*[-–]\\s*"));require(parts.size in 1..2){"Enter a number or min-max range"};val first=parts.first().toLongOrNull()?:error("Invalid number");val last=parts.last().toLongOrNull()?:error("Invalid number");return Span(first,last).also{require(it.valid(min,max)){"Use $min to $max, minimum first"}}
    }
    private fun spanField(box:LinearLayout,title:String,s:Span):EditText{box.addView(label(title,13f,muted));return edit(s.toString(),"Fixed or min-max").also{it.inputType=InputType.TYPE_CLASS_TEXT;box.addView(it)}}
    private fun dialogBody():Pair<ScrollView,LinearLayout>{val b=col().apply{setPadding(dp(20),dp(8),dp(20),dp(16))};return editorScroll(ctx,b) to b}
    fun show(n:Node,position:Int,total:Int,onSave:(Int)->Unit,onDelete:(()->Unit)?=null,onDialog:((AlertDialog)->Unit)?=null){
        val (scroll,b)=dialogBody();b.addView(label("Sequence position (within this group)",13f,muted));val order=edit(position.toString(),numeric=true);b.addView(order);b.addView(label("Choose 1 to $total. Other actions renumber automatically.",12f,muted));b.addView(label("Action name",13f,muted));val name=edit(n.name,n.title());b.addView(name);val repeats=spanField(b,if(n.kind==Kind.SCROLL) "Scroll passes (fixed or random range)" else "Repetitions (fixed or random range)",n.repeats);val infinite=CheckBox(ctx).apply{text="Repeat until stopped (never advances)";isChecked=n.infinite}
        val scrollMode=if(n.kind==Kind.SCROLL) RadioGroup(ctx).apply {
            orientation=RadioGroup.VERTICAL
            listOf("Scroll count (fixed or random)","Scroll time (fixed or random)","Until stopped").forEachIndexed { i, title -> addView(RadioButton(ctx).apply{id=100+i;text=title}) }
            check(if(n.infinite)102 else if(n.scrollSeconds!=null)101 else 100)
            b.addView(this)
        } else null
        val scrollTime=if(scrollMode!=null) spanField(b,"Scroll time (seconds; e.g. 5 or 10-60)",n.scrollSeconds?:Span(5)) else null
        if(scrollMode!=null && scrollTime!=null) {
            fun enableFields(id:Int){repeats.isEnabled=id==100;scrollTime.isEnabled=id==101}
            enableFields(scrollMode.checkedRadioButtonId)
            scrollMode.setOnCheckedChangeListener{_,id->enableFields(id)}
            b.addView(label("Time includes reset gaps, excludes pauses and Android dispatch overhead. A final pass can be shortened. A count is the number of finger passes, not the distance the app scrolls.",12f,muted))
        } else b.addView(infinite)
        val speed=if(n.kind==Kind.SCROLL){b.addView(label("Scroll speed (pixels per second)",13f,muted));edit(n.scrollSpeed.toString(),numeric=true).also{b.addView(it);b.addView(label("Draw a straight track in finger direction. Swipe up to read further down. Reverse the track to change direction. Each pass releases and resets; content speed depends on the target app.",12f,muted))}}else null
        val duration=if(n.kind!=Kind.GROUP && n.kind!=Kind.SCROLL)spanField(b,when(n.kind){Kind.TAP->"Tap contact (ms)";Kind.MULTI_TAP->"Simultaneous contact (1–1000 ms)";Kind.HOLD->"Hold duration (ms)";Kind.WAIT->"Wait duration (ms)";else->"Movement duration (ms)"},n.duration)else null
        if(n.kind==Kind.MULTI_TAP)b.addView(label("All 2–5 fingers press together. Record finger positions to set the number and placement, then drag each marker independently. Contact limited to 1000 ms for responsive stop.",12f,muted))
        if(n.kind==Kind.HOLD)b.addView(label("1000 ms = 1 second of continuous touch. Enter the contact time, not the delay after release.",12f,muted))
        val before=if(n.moving() && n.kind!=Kind.SCROLL)spanField(b,"Hold before moving (ms)",n.before)else null;val after=if(n.kind==Kind.SCROLL)spanField(b,"Post-scroll settling delay (ms)",n.after)else if(n.moving())spanField(b,"Hold before releasing (ms)",n.after)else null
        if(n.kind==Kind.SCROLL)b.addView(label("Allows the content to settle before the next action. Default 500 ms for new scrolls; use zero to disable or enter a range.",12f,muted))
        if(n.moving() && n.kind!=Kind.SCROLL)b.addView(label("Both holds and movement remain one continuous touch. Use zero to skip either hold.",12f,muted))
        val gap=spanField(b,if(n.kind==Kind.SCROLL)"Reset gap between passes (ms)" else "Delay after each repetition (ms)",n.delay);val jitter=if(n.gesture()){b.addView(label("Random position radius (pixels; zero disables)",13f,muted));edit(n.jitter.toString(),numeric=true).also{b.addView(it)}}else null
        val builder=AlertDialog.Builder(ctx).setTitle(n.title()).setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null);if(onDelete!=null)builder.setNeutralButton("Delete"){_,_->onDelete()};val d=builder.create();if(overlay)d.window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);d.setOnShowListener{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            try{val idx=order.text.toString().toIntOrNull()?:error("Enter sequence position");require(idx in 1..total){"Position must be 1 to $total"};val sp=if(speed!=null) speed.text.toString().toIntOrNull()?:error("Enter scroll speed") else n.scrollSpeed;require(sp in 10..2000){"Speed must be 10–2000 px/s"};val rep=if(scrollMode==null || scrollMode.checkedRadioButtonId==100) readSpan(repeats,1,100000) else n.repeats;val limit=if(scrollMode?.checkedRadioButtonId==101) readSpan(requireNotNull(scrollTime),1,86400) else null;val dur=duration?.let{readSpan(it,1,if(n.kind==Kind.MULTI_TAP)1000 else 600000)}?:n.duration;val pre=before?.let{readSpan(it,0,600000)}?:Span(0);val post=after?.let{readSpan(it,0,600000)}?:Span(0);val delay=readSpan(gap,0,600000);val j=jitter?.text?.toString()?.toIntOrNull()?:0;require(j in 0..500){"Offset must be 0–500 pixels"};n.name=name.text.toString().trim().take(100);n.repeats=rep;n.infinite=if(scrollMode!=null) scrollMode.checkedRadioButtonId==102 else infinite.isChecked;n.scrollSeconds=limit;n.duration=dur;n.before=pre;n.after=post;n.delay=delay;n.jitter=j;n.scrollSpeed=sp;onSave(idx);d.dismiss()}catch(e:Exception){toast(e.message?:"Invalid value")}
        }};onDialog?.invoke(d);prepareEditorWindow(d);d.show();finishEditorWindow(d)
    }
}
