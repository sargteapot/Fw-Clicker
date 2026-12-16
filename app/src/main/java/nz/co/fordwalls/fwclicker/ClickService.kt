package nz.co.fordwalls.fwclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.app.AlertDialog
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.content.IntentFilter
import android.content.BroadcastReceiver
import android.content.Context
import android.os.Build
import android.content.res.Configuration
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.DisplayMetrics
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.*
import kotlin.math.*

class ClickService : AccessibilityService() {
    companion object { var instance: ClickService? = null; private set }
    private val handler=Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private lateinit var store: Store
    private var toolbar: LinearLayout?=null
    private var toolbarParams: WindowManager.LayoutParams?=null
    private var capture: FrameLayout?=null
    private var status: TextView?=null
    private var play: TextView?=null
    private var pause: TextView?=null
    private var runner: Runner?=null
    private var compact=false
    private var hiddenForRun=false
    private var temporarilyHidden=false
    private var revealPending=false
    private var controls: List<View> = emptyList()
    private var compactButton: TextView?=null
    private var savedX:Int?=null
    private var savedY:Int?=null
    private var displayGeometry:Triple<Pair<Int,Int>,Int,Int>?=null
    private fun currentGeometry()=Triple(screen(),resources.configuration.orientation,resources.displayMetrics.densityDpi)
    fun isRunning()=runner!=null
    fun refreshToolbarSettings(){toolbar?.alpha=store.toolbarOpacity/100f}
    private fun setCompact(value:Boolean){
        compact=value
        controls.forEach{it.visibility=if(value)View.GONE else View.VISIBLE}
        toolbar?.setPadding(if(value)0 else dp(2),if(value)0 else dp(3),if(value)0 else dp(2),if(value)0 else dp(3))
        play?.apply{layoutParams=LinearLayout.LayoutParams(dp(if(value)36 else 44),dp(if(value)36 else 44));textSize=if(value)20f else 25f}
        closePalette();if(value)clearMarkers() else refreshMarkers()
        updatePlayDescription();toolbar?.post{clampToolbar()}
    }
    private fun updatePlayDescription(){play?.contentDescription=(if(runner==null) "Play" else if(runner?.paused==true) "Resume" else "Pause")+(if(compact) ". Hold to expand; drag to move" else "")}

    private fun clampToolbar(){val v=toolbar?:return;val p=toolbarParams?:return;val(w,h)=screen();p.x=p.x.coerceIn(0,max(0,w-v.width));p.y=p.y.coerceIn(0,max(0,h-v.height));runCatching{wm.updateViewLayout(v,p)}}
    private fun revealToolbar(){hiddenForRun=false;if(runner?.busy()==true){revealPending=true;return};showToolbar();setCompact(false);toolbar?.visibility=View.VISIBLE}
    private fun afterGesture(){temporarilyHidden=false;if(revealPending){revealPending=false;revealToolbar()}else if(!hiddenForRun){toolbar?.visibility=View.VISIBLE}}
    private var releaseShield: View?=null
    private fun clearReleaseShield(){releaseShield?.let{runCatching{wm.removeViewImmediate(it)}};releaseShield=null}
    private var generation=0
    private var receiverRegistered=false
    private val emergencyKeys=EmergencyKeys()
    private val screenReceiver=object: BroadcastReceiver(){override fun onReceive(context: Context?, intent: Intent?){if(intent?.action==Intent.ACTION_SCREEN_OFF){stop("Screen off — stopped");removeCapture();removeToolbar()}}}
    override fun onServiceConnected() { super.onServiceConnected(); instance=this; wm=getSystemService(WINDOW_SERVICE) as WindowManager; store=Store(this);displayGeometry=currentGeometry()
        refreshVolumeShortcut()
        if(!receiverRegistered){if(Build.VERSION.SDK_INT>=33)registerReceiver(screenReceiver,IntentFilter(Intent.ACTION_SCREEN_OFF),Context.RECEIVER_NOT_EXPORTED)else registerReceiver(screenReceiver,IntentFilter(Intent.ACTION_SCREEN_OFF));receiverRegistered=true}
    }
    fun refreshVolumeShortcut() {
        if(!::store.isInitialized) return
        val info=serviceInfo ?: return
        val flag=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        val wanted=(store.accessibilityConsent && runner!=null && store.volumeStop!=VolumeStop.OFF) || emergencyKeys.pendingRelease
        val next=if(wanted) info.flags or flag else info.flags and flag.inv()
        if(next!=info.flags){info.flags=next;setServiceInfo(info)}
    }
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if(!::store.isInitialized || !store.accessibilityConsent) return false
        val key=when(event.keyCode){KeyEvent.KEYCODE_VOLUME_DOWN->VolumeKey.DOWN;KeyEvent.KEYCODE_VOLUME_UP->VolumeKey.UP;else->return false}
        val decision=when(event.action){
            KeyEvent.ACTION_DOWN->emergencyKeys.down(key,event.repeatCount>0,store.volumeStop,runner!=null,store.doublePressStop,event.eventTime)
            KeyEvent.ACTION_UP->emergencyKeys.up(key)
            else->return false
        }
        if(decision.reveal) revealToolbar()
        if(decision.stop) stop("Emergency stop — volume button")
        if(event.action==KeyEvent.ACTION_UP) refreshVolumeShortcut()
        return decision.consume
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { }
    override fun onInterrupt() { stop("Interrupted") }
    override fun onDestroy() { if(receiverRegistered){unregisterReceiver(screenReceiver);receiverRegistered=false}; stop("Disconnected"); handler.removeCallbacksAndMessages(null); clearReleaseShield(); removeCapture(); removeToolbar(); if(instance===this) instance=null; super.onDestroy() }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if(!::wm.isInitialized)return
        val next=currentGeometry();val previous=displayGeometry;displayGeometry=next
        // Keyboard and unrelated configuration changes must not destroy the overlay or dialog.
        if(previous!=null&&previous!=next){stop("Screen changed — check paths");removeCapture();removeToolbar()}
    }
    @Suppress("DEPRECATION") private fun screen(): Pair<Int,Int> { val m=DisplayMetrics(); wm.defaultDisplay.getRealMetrics(m); return m.widthPixels to m.heightPixels }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).roundToInt()
    private fun button(label:String, action:()->Unit)=Button(this).apply { text=label; isAllCaps=false; minWidth=0; minimumWidth=0; setPadding(dp(8),0,dp(8),0); FwTheme.textControl(this,label=="Save"); setOnClickListener { action() } }
    private fun say(s:String) { status?.text=s; Toast.makeText(this,s,Toast.LENGTH_SHORT).show() }
    private fun refresh(s:String) { status?.text=s; play?.text=if(runner==null || runner?.paused==true) "▶" else "Ⅱ"; updatePlayDescription(); play?.isEnabled=runner?.stopping!=true; pause?.isEnabled=runner!=null && runner?.stopping!=true }
    private fun openEditor() { if(runner!=null) { say("Stop before editing"); return }; startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
    private val blue=FwTheme.ice;private val green=FwTheme.green;private val orange=FwTheme.orange;private val red=FwTheme.red;private val grey=FwTheme.muted
    private val themed by lazy { ContextThemeWrapper(this,R.style.AppTheme) }
    private var palette:LinearLayout?=null
    private var pathLayer:View?=null
    private val markers=mutableListOf<View>()
    private var activeDialog:AlertDialog?=null
    private var removing=false
    private fun rounded(color:Int,radius:Int=12)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat()}
    private fun icon(glyph:String,description:String,color:Int,action:()->Unit)=TextView(themed).apply{
        text=glyph; textSize=25f; gravity=Gravity.CENTER;setTextColor(color);contentDescription=description;isClickable=true;isFocusable=true
        layoutParams=LinearLayout.LayoutParams(dp(44),dp(44));background=FwTheme.iconFeedback(themed);setOnClickListener{action()}
    }
    private fun overlayParams(w:Int,h:Int,touchable:Boolean=true)=WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or (if(touchable)0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.LEFT}
    fun closeForSensitiveScreen(){if(runner==null){removeCapture();removeToolbar()}}
    fun showToolbar(){
        if(!store.accessibilityConsent){say("Open FW Clicker and review accessibility consent first");return}
        if(toolbar!=null){if(!temporarilyHidden&&!hiddenForRun)toolbar?.visibility=View.VISIBLE;refreshMarkers();return}
        val box=LinearLayout(themed).apply{orientation=LinearLayout.VERTICAL;background=FwTheme.surface(themed,0xF0253C55.toInt(),0xF0101923.toInt(),12,0xFF59718D.toInt());setPadding(dp(2),dp(3),dp(2),dp(3))}
        play=icon("▶","Play",blue){if(runner==null)start(false)else runner?.togglePause()};box.addView(play)
        val add=icon("+","Add action",green){if(runner==null)togglePalette()else say("Stop before editing")};box.addView(add)
        val del=icon("−","Remove action",red){if(runner==null)sequenceDialog(true)else say("Stop before editing")};box.addView(del)
        val settings=icon("⚙","Routine settings",grey){if(runner==null)routineMenu()else say("Stop before editing")};box.addView(settings)
        val close=icon("×","Close overlay",red){stop("Stopped");removeToolbar()};box.addView(close)
        pause=icon("■","Stop",red){stop("Stopped")};box.addView(pause)
        compactButton=icon("«","Collapse or expand",grey){setCompact(!compact)};box.addView(compactButton)
        val grip=icon("✥","Move toolbar",grey){};box.addView(grip);controls=listOfNotNull(add,del,settings,close,pause,compactButton,grip)
        box.alpha=store.toolbarOpacity/100f
        val p=overlayParams(-2,-2).apply{x=savedX?:dp(8);y=savedY?:dp(90)};toolbar=box;toolbarParams=p
        var x=0f;var y=0f;var bx=0;var by=0
        grip.setOnTouchListener{_,e->when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{closePalette();x=e.rawX;y=e.rawY;bx=p.x;by=p.y;true}
            MotionEvent.ACTION_MOVE->{val(w,h)=screen();p.x=(bx+e.rawX-x).toInt().coerceIn(0,max(0,w-box.width));p.y=(by+e.rawY-y).toInt().coerceIn(0,max(0,h-box.height));wm.updateViewLayout(box,p);savedX=p.x;savedY=p.y;true}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->true
            else->false}}
        // In compact mode the play square is the only view. Tap plays/pauses,
        // holding expands, and moving past touch slop drags without triggering playback.
        var miniX=0f;var miniY=0f;var miniBX=0;var miniBY=0
        val press=CompactPress();val slop=ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        val hold=Runnable{if(toolbar===box&&compact&&press.hold()){setCompact(false)}}
        play?.setOnTouchListener{v,e->
            if(!compact&&e.actionMasked==MotionEvent.ACTION_DOWN){press.cancel();return@setOnTouchListener false}
            if(!compact&&!press.active)return@setOnTouchListener false
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{miniX=e.rawX;miniY=e.rawY;miniBX=p.x;miniBY=p.y;press.down();v.postDelayed(hold,ViewConfiguration.getLongPressTimeout().toLong());true}
                MotionEvent.ACTION_MOVE->{val dx=e.rawX-miniX;val dy=e.rawY-miniY;if(press.move(hypot(dx,dy)>slop)){v.removeCallbacks(hold);val(w,h)=screen();p.x=(miniBX+dx).roundToInt().coerceIn(0,max(0,w-box.width));p.y=(miniBY+dy).roundToInt().coerceIn(0,max(0,h-box.height));runCatching{wm.updateViewLayout(box,p)};savedX=p.x;savedY=p.y};true}
                MotionEvent.ACTION_UP->{v.removeCallbacks(hold);if(press.up())v.performClick();true}
                MotionEvent.ACTION_CANCEL->{v.removeCallbacks(hold);press.cancel();true}
                else->true
            }
        }
        try{wm.addView(box,p);setCompact(compact);refresh(if(runner==null)"Ready" else "Running")}catch(e:Exception){removeToolbar();say("Cannot show toolbar: ${e.message}")}
    }
    private fun removeToolbar(){removing=true;activeDialog?.dismiss();activeDialog=null;closePalette();clearMarkers();toolbar?.let{runCatching{wm.removeView(it)}};toolbar=null;toolbarParams=null;status=null;play=null;pause=null;controls=emptyList();compactButton=null;removing=false}
    private fun closePalette(){palette?.let{runCatching{wm.removeView(it)}};palette=null}
    private fun kindIcon(k:Kind)=when(k){Kind.TAP->"●";Kind.MULTI_TAP->"••";Kind.HOLD->"◉";Kind.SWIPE->"↗";Kind.DRAG->"〰";Kind.SCROLL->"↕";Kind.WAIT->"◷";Kind.GROUP->"↻"}
    private fun kindLabel(k:Kind)=when(k){Kind.TAP->"Tap";Kind.MULTI_TAP->"Multi-tap";Kind.HOLD->"Hold";Kind.SWIPE->"Swipe";Kind.DRAG->"Drag";Kind.SCROLL->"Scroll";Kind.WAIT->"Wait";Kind.GROUP->"Loop"}
    private fun togglePalette(){if(palette!=null){closePalette();return};val p=toolbarParams?:return;val box=LinearLayout(themed).apply{orientation=LinearLayout.VERTICAL;background=FwTheme.surface(themed,0xF0253C55.toInt(),0xF0101923.toInt(),12,0xFF59718D.toInt());setPadding(dp(4),dp(4),dp(4),dp(4))}
        val kinds=listOf(Kind.TAP,Kind.MULTI_TAP,Kind.HOLD,Kind.SWIPE,Kind.DRAG,Kind.SCROLL,Kind.WAIT,Kind.GROUP)
        kinds.chunked(3).forEach{group->val row=LinearLayout(themed);group.forEach{k->val b=TextView(themed).apply{text="${kindIcon(k)}\n${kindLabel(k)}";textSize=16f;gravity=Gravity.CENTER;setTextColor(if(k in listOf(Kind.SWIPE,Kind.DRAG,Kind.SCROLL))orange else blue);layoutParams=LinearLayout.LayoutParams(dp(67),dp(58));background=FwTheme.iconFeedback(themed);contentDescription=kindLabel(k);setOnClickListener{closePalette();addAction(k,false)};setOnLongClickListener{closePalette();addAction(k,true);true}};row.addView(b)};box.addView(row)}
        val(w,h)=screen();val width=dp(209);val height=dp(182);val x=if(p.x+dp(48)+width<=w)p.x+dp(48)else(p.x-width).coerceAtLeast(0);val lp=overlayParams(width,-2).apply{this.x=x; y=(p.y+dp(44)).coerceIn(0,max(0,h-height))};palette=box;try{wm.addView(box,lp)}catch(e:Exception){palette=null;say("Cannot show action menu")}
    }
    private fun persist(p:Profile){store.saveActive(p);refreshMarkers()}
    private fun addAction(k:Kind,settings:Boolean,parentId:String?=null){if(runner!=null)return;val p=store.active();val list=if(parentId==null)p.nodes else findNode(p.nodes,parentId)?.children?:return;val n=defaultAction(k);val(w,h)=screen();if(n.gesture()){val x=(w*.5f);val y=(h*.5f);val offset=minOf(h*.12f,dp(100).toFloat());n.points=if(n.kind==Kind.MULTI_TAP)listOf(Pt(w*.35f,y),Pt(w*.65f,y))else if(n.moving())listOf(Pt(x,y+offset),Pt(x,y-offset))else listOf(Pt(x,y));n.width=w;n.height=h}
        val commit:(Int)->Unit={i->placeInOrder(list,n,i);store.selected=n.id;persist(p);if(n.kind==Kind.GROUP)handler.post{if(toolbar!=null)groupMenu(n.id)};if(n.kind==Kind.DRAG)say("Drag the start to move the path; use Draw path for a custom curve");if(n.kind==Kind.MULTI_TAP)say("Drag each finger; tap a marker to record 2–5 positions")}
        if(settings){ActionEditor(themed,true).show(n,list.size+1,list.size+1,commit,onDialog={trackDialog(it)})}else commit(list.size+1)
    }
    private fun editAction(id:String){if(runner!=null)return;val p=store.active();val entry=actionEntries(p.nodes).firstOrNull{it.node.id==id}?:return;val n=entry.node;val list=entry.siblings;store.selected=id
        ActionEditor(themed,true).show(n,list.indexOf(n)+1,list.size,{i->placeInOrder(list,n,i);persist(p)},{list.remove(n);persist(p)},onDialog={trackDialog(it)})
    }
    private fun trackDialog(d:AlertDialog){
        val previous=activeDialog;activeDialog=d;previous?.dismiss();closePalette();clearMarkers()
        d.setOnDismissListener{if(activeDialog===d){activeDialog=null;handler.post{if(!removing&&activeDialog==null&&capture==null&&toolbar!=null){if(!hiddenForRun&&!temporarilyHidden)toolbar?.visibility=View.VISIBLE;refreshMarkers();clampToolbar()}}}}
    }
    private fun dialog(builder:AlertDialog.Builder){val d=builder.create();d.window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);trackDialog(d);prepareEditorWindow(d);d.show();finishEditorWindow(d)}
    private fun sequenceDialog(delete:Boolean=false){val p=store.active();val entries=actionEntries(p.nodes);if(entries.isEmpty()){say("Add an action first");return};dialog(AlertDialog.Builder(themed).setTitle(if(delete)"Remove action" else "Sequence").setItems(entries.map{"${it.number}. ${it.node.title()} · ${it.node.summary()}"}.toTypedArray()){_,i->val e=entries[i];if(delete){dialog(AlertDialog.Builder(themed).setMessage("Remove ${e.node.title()}?").setNegativeButton("Cancel",null).setPositiveButton("Remove"){_,_->e.siblings.remove(e.node);persist(p)})}else if(e.node.kind==Kind.GROUP)groupMenu(e.node.id)else actionMenu(e.node.id)}.setNegativeButton("Close",null))}
    private fun groupMenu(id:String){dialog(AlertDialog.Builder(themed).setTitle("Repeat group").setItems(arrayOf("Edit group settings","Add child action","View sequence")){_,i->when(i){0->editAction(id);1->dialog(AlertDialog.Builder(themed).setTitle("Add child").setItems(Kind.values().map{kindLabel(it)}.toTypedArray()){_,k->addAction(Kind.values()[k],true,id)});else->sequenceDialog()}}.setNegativeButton("Close",null))}
    private fun actionMenu(id:String){val n=findNode(store.active().nodes,id)?:return;val choices=if(n.gesture())arrayOf("Edit settings",if(n.kind==Kind.MULTI_TAP)"Record finger positions" else "Draw / record path","Duplicate")else arrayOf("Edit settings","Duplicate");dialog(AlertDialog.Builder(themed).setTitle(n.title()).setItems(choices){_,i->if(i==0)editAction(id)else if(n.gesture()&&i==1){store.selected=id;recordSelected()}else{val p=store.active();val e=actionEntries(p.nodes).firstOrNull{it.node.id==id}?:return@setItems;e.siblings.add(e.siblings.indexOf(e.node)+1,Codec.duplicate(e.node));persist(p)}}.setNegativeButton("Close",null))}
    private fun routineMenu(){dialog(AlertDialog.Builder(themed).setTitle("Routine controls").setItems(arrayOf("Routine settings / repeat limit","Sequence (all actions)","Draw selected path","Save named routine","Load saved routine","Open main menu","Test selected gesture")){_,i->when(i){0->routineSettings();1->sequenceDialog();2->recordSelected();3->saveRoutine();4->loadRoutine();5->openEditor();6->start(true)}}.setNegativeButton("Close",null))}
    private fun routineSettings(){val p=store.active();val b=LinearLayout(themed).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),dp(8))};val name=EditText(themed).apply{setText(p.name);hint="Routine name";configureEditorInput(this)};val rep=EditText(themed).apply{setText(p.repeats.toString());hint="Repeats or min-max";configureEditorInput(this)};val forever=CheckBox(themed).apply{text="Run indefinitely";isChecked=p.infinite};b.addView(name);b.addView(rep);b.addView(forever);dialog(AlertDialog.Builder(themed).setTitle("Routine settings").setView(editorScroll(themed,b)).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->runCatching{val a=rep.text.toString().trim().split(Regex("\\s*[-–]\\s*"));require(a.size in 1..2);val span=Span(a.first().toLong(),a.last().toLong());require(span.valid(1,100000));p.repeats=span;p.name=name.text.toString().take(100).ifBlank{"Untitled"};p.infinite=forever.isChecked;persist(p)}.onFailure{say("Invalid repeat range")}})}
    private fun saveRoutine(){val p=store.active();val name=EditText(themed).apply{setText(p.name);configureEditorInput(this)};val body=LinearLayout(themed).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),dp(8));addView(name)};dialog(AlertDialog.Builder(themed).setTitle("Save named routine").setView(editorScroll(themed,body)).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->val key=name.text.toString().trim().take(100);if(key.isBlank()){say("Enter a name");return@setPositiveButton};p.name=key;val write={store.saveNamed(p);persist(p);say("Routine saved")};if(key in store.names())dialog(AlertDialog.Builder(themed).setMessage("Replace $key?").setNegativeButton("Cancel",null).setPositiveButton("Replace"){_,_->write()})else write()})}
    private fun loadRoutine(){val names=store.names();if(names.isEmpty()){say("No saved routines");return};dialog(AlertDialog.Builder(themed).setTitle("Load saved routine").setItems(names.toTypedArray()){_,i->dialog(AlertDialog.Builder(themed).setMessage("Replace current draft with ${names[i]}?").setNegativeButton("Cancel",null).setPositiveButton("Load"){_,_->store.loadNamed(names[i])?.let{store.selected=null;persist(it)}})}.setNegativeButton("Cancel",null))}
    private fun clearMarkers(){markers.forEach{runCatching{wm.removeView(it)}};markers.clear();pathLayer?.let{runCatching{wm.removeView(it)}};pathLayer=null}
    fun refreshMarkers(){clearMarkers();if(removing||toolbar==null||compact||runner!=null||capture!=null||activeDialog!=null)return;val p=store.active();val(w,h)=screen();val entries=actionEntries(p.nodes).filter{it.node.gesture()&&it.node.points.isNotEmpty()&&it.node.width==w&&it.node.height==h}.take(100)
        if(entries.isEmpty())return
        val layer=object:View(themed){val paint=Paint(Paint.ANTI_ALIAS_FLAG);override fun onDraw(c:Canvas){val loc=IntArray(2);getLocationOnScreen(loc);paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(4).toFloat();paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND;paint.color=0xAA479AFF.toInt();entries.forEach{val n=it.node;if(n.moving()&&n.points.size>1){val path=Path();path.moveTo(n.points.first().x-loc[0],n.points.first().y-loc[1]);(if(n.kind==Kind.DRAG)n.points.drop(1)else listOf(n.points.last())).forEach{pt->path.lineTo(pt.x-loc[0],pt.y-loc[1])};c.drawPath(path,paint)}}}}
        try{wm.addView(layer,overlayParams(-1,-1,false));pathLayer=layer}catch(e:Exception){return}
        entries.forEach{entry->val n=entry.node;if(n.kind==Kind.MULTI_TAP)n.points.indices.forEach{addMarker(p,entry,it,layer)}else{addMarker(p,entry,0,layer);if(n.moving()&&n.points.size>1)addMarker(p,entry,n.points.lastIndex,layer)}}
        // Keep the controller above markers, so its stop button is always accessible.
        val box=toolbar;val lp=toolbarParams;if(box!=null&&lp!=null){runCatching{wm.removeViewImmediate(box);wm.addView(box,lp)}}
    }
    private fun addMarker(p:Profile,e:ActionEntry,index:Int,layer:View){val n=e.node;val(w,h)=screen();val size=dp(38);val marker=TextView(themed).apply{text=if(n.kind==Kind.MULTI_TAP)"${e.number}.${index+1}" else if(index==0)e.number else "➜";textSize=if(text.length>3)10f else if(n.kind==Kind.MULTI_TAP)12f else 16f;gravity=Gravity.CENTER;setTextColor(Color.WHITE);background=FwTheme.surface(themed,if(index==0)0xEE286FC4.toInt()else 0xDD306F85.toInt(),if(index==0)0xDD1557A6.toInt()else 0xCC204D64.toInt(),30,FwTheme.ice);contentDescription="${e.number} ${n.title()} ${if(n.kind==Kind.MULTI_TAP)"finger ${index+1}" else if(index==0)"start" else "end"}";isClickable=true}
        fun position(lp:WindowManager.LayoutParams){lp.x=(n.points[index].x-size/2).roundToInt().coerceIn(0,max(0,w-size));lp.y=(n.points[index].y-size/2).roundToInt().coerceIn(0,max(0,h-size))}
        val lp=overlayParams(size,size);position(lp);var sx=0f;var sy=0f;var original=n.points;var dragged=false;var held=false;val longPress=Runnable{held=true;editAction(n.id)}
        marker.setOnTouchListener{_,event->when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{sx=event.rawX;sy=event.rawY;original=n.points.toList();dragged=false;held=false;handler.postDelayed(longPress,ViewConfiguration.getLongPressTimeout().toLong());true}
            MotionEvent.ACTION_MOVE->{val dx=event.rawX-sx;val dy=event.rawY-sy;if(!held&&(dragged||hypot(dx,dy)>dp(6))){dragged=true;handler.removeCallbacks(longPress);n.points=if(index==0 && n.kind!=Kind.MULTI_TAP)translatePath(original,dx,dy,w,h)else original.toMutableList().apply{this[index]=Pt((original[index].x+dx).coerceIn(0f,w-1f),(original[index].y+dy).coerceIn(0f,h-1f))};position(lp);runCatching{wm.updateViewLayout(marker,lp)};layer.invalidate()};true}
            MotionEvent.ACTION_UP->{handler.removeCallbacks(longPress);if(dragged){try{persist(p)}catch(ex:Exception){say(ex.message?:"Invalid path");refreshMarkers()}}else if(!held){store.selected=n.id;marker.performClick();actionMenu(n.id)};true}
            MotionEvent.ACTION_CANCEL->{handler.removeCallbacks(longPress);if(dragged){n.points=original;refreshMarkers()};true}
            else->true}}
        try{wm.addView(marker,lp);markers.add(marker)}catch(e:Exception){say("Unable to place marker")}
    }
    private fun removeCapture() { capture?.let { runCatching { wm.removeView(it) } }; capture=null }
    private fun recordSelected() {
        if(runner!=null) { say("Stop before recording"); return }
        val n=store.selected?.let { findNode(store.active().nodes,it) }
        if(n==null || !n.gesture()) { say("Select a gesture in the editor first"); return }
        removeToolbar(); removeCapture()
        val (w,h)=screen(); val overlay=FrameLayout(this); val drawing=DrawSurface(this,n.kind); overlay.addView(drawing,FrameLayout.LayoutParams(-1,-1))
        val controls=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=FwTheme.surface(this@ClickService,0xEE25394F.toInt(),0xEE101923.toInt()); setPadding(dp(8),dp(6),dp(8),dp(6)) }
        controls.addView(TextView(this).apply { text=if(n.kind==Kind.MULTI_TAP) "Tap 2–5 separate positions, one at a time. They will play together. Clear to start over." else if(n.kind==Kind.SCROLL) "Draw a straight scroll track in finger direction. Lift to finish." else if(n.moving()) "Draw the ${n.kind.name.lowercase()} path. Lift to finish." else "Touch the desired position."; setTextColor(Color.WHITE) })
        val row=LinearLayout(this); row.addView(button("Clear") { drawing.clear() }); row.addView(button("Cancel") { removeCapture(); showToolbar() }); row.addView(button("Save") {
            val pts=drawing.points.map{Pt(it.x.coerceIn(0f,w-1f),it.y.coerceIn(0f,h-1f))}; if(if(n.kind==Kind.MULTI_TAP) !validMultiPoints(pts) else pts.size < if(n.moving()) 2 else 1) { Toast.makeText(this,if(n.kind==Kind.MULTI_TAP)"Record 2–5 distinct positions" else "Record a path first",Toast.LENGTH_SHORT).show(); return@button }
            val p=store.active(); val target=findNode(p.nodes,n.id)
            if(target!=null) { target.points=when(n.kind) { Kind.SWIPE, Kind.SCROLL -> listOf(pts.first(),pts.last()); Kind.DRAG, Kind.MULTI_TAP -> pts; else -> listOf(pts.first()) }; target.width=w; target.height=h; try{store.saveActive(p)}catch(e:Exception){Toast.makeText(this,e.message?:"Cannot save path",Toast.LENGTH_LONG).show();return@button} }
            removeCapture(); showToolbar(); say(if(target!=null) "Path saved" else "Action no longer exists")
        }); row.addView(button("Flip") { val lp=controls.layoutParams as FrameLayout.LayoutParams; lp.gravity=if(lp.gravity==Gravity.TOP)Gravity.BOTTOM else Gravity.TOP;controls.layoutParams=lp }); controls.addView(row)
        overlay.addView(controls,FrameLayout.LayoutParams(-1,-2,Gravity.TOP))
        val params=WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.LEFT }
        capture=overlay; try { wm.addView(overlay,params) } catch(e:Exception) { capture=null; showToolbar(); say("Cannot open recorder") }
    }
    private class DrawSurface(ctx:android.content.Context,private val kind:Kind):View(ctx) {
        val points=mutableListOf<Pt>(); private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        fun clear(){ points.clear(); invalidate() }
        override fun onTouchEvent(e:MotionEvent):Boolean {
            if(kind==Kind.MULTI_TAP){
                if(e.actionMasked==MotionEvent.ACTION_DOWN && points.size<5){val pt=Pt(e.rawX,e.rawY);if(points.none{it.x.roundToInt()==pt.x.roundToInt() && it.y.roundToInt()==pt.y.roundToInt()})points.add(pt);invalidate()}
                return true
            }
            if(e.actionMasked==MotionEvent.ACTION_DOWN) points.clear()
            if(e.actionMasked==MotionEvent.ACTION_CANCEL) { clear(); return true }
            if(e.actionMasked in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP)) {
                val point=Pt(e.rawX,e.rawY)
                if(kind==Kind.TAP || kind==Kind.HOLD) { if(points.isEmpty()) points.add(point) }
                else if(points.size<9999 && (points.isEmpty() || hypot((point.x-points.last().x).toDouble(),(point.y-points.last().y).toDouble())>=2 || e.actionMasked==MotionEvent.ACTION_UP)) points.add(point)
                invalidate(); return true
            }; return true
        }
        override fun onDraw(c:Canvas) {
            c.drawColor(0x26000000); if(points.isEmpty()) return; val loc=IntArray(2); getLocationOnScreen(loc)
            fun x(p:Pt)=p.x-loc[0]
            fun y(p:Pt)=p.y-loc[1]
            paint.color=0xFF55D6BC.toInt(); paint.strokeWidth=5f; paint.style=Paint.Style.STROKE; paint.strokeCap=Paint.Cap.ROUND; paint.strokeJoin=Paint.Join.ROUND
            if(kind==Kind.MULTI_TAP){paint.style=Paint.Style.FILL;paint.textSize=32f;points.forEachIndexed{i,pt->c.drawCircle(x(pt),y(pt),14f,paint);c.drawText("${i+1}",x(pt)+20f,y(pt),paint)};return}
            val p=Path(); p.moveTo(x(points.first()),y(points.first())); (if(kind==Kind.SWIPE || kind==Kind.SCROLL) listOf(points.last()) else points.drop(1)).forEach { p.lineTo(x(it),y(it)) }; c.drawPath(p,paint)
            paint.style=Paint.Style.FILL; c.drawCircle(x(points.first()),y(points.first()),12f,paint); paint.color=0xFFFF786F.toInt(); c.drawCircle(x(points.last()),y(points.last()),8f,paint)
        }
    }
    private fun start(test:Boolean) {
        if(runner!=null) return
        if(!store.accessibilityConsent){say("Accessibility consent required");return}
        activeDialog?.dismiss();closePalette()
        val p=store.active(); val run=if(test) {
            val n=store.selected?.let { findNode(p.nodes,it) }; if(n==null || !n.gesture()) { say("Select a gesture to test"); return }
            Profile("Test",nodes=mutableListOf(n.copy(repeats=Span(1),infinite=false,delay=Span(0),scrollSeconds=null)))
        } else p
        validate(run)?.let { say(it); return }; unreachableAction(run.nodes)?.let { say("${it.title()} repeats forever; later actions cannot run. Use a time or count limit, or move it last."); return }; if(!hasGesture(run.nodes)) { say("No touch actions in profile"); return }
        val (w,h)=screen()
        fun mismatch(nodes:List<Node>):Boolean=nodes.any { (it.gesture()&&(it.width!=w||it.height!=h))||mismatch(it.children) }
        if(mismatch(run.nodes)) { say("Screen size changed. Re-record paths."); return }
        closePalette();clearMarkers();emergencyKeys.resetPress();runner=Runner(run,++generation,w,h);refreshVolumeShortcut();hiddenForRun=!test && store.hideOnRun && store.doublePressStop && store.volumeStop!=VolumeStop.OFF; if(hiddenForRun)toolbar?.visibility=View.INVISIBLE else if(!test && store.collapseOnRun)setCompact(true);refresh("Running");toolbar?.post{runner?.advance()} ?: runner?.advance()
    }
    private fun stop(reason:String) { runner?.requestStop(reason) ?: refresh(reason) }
    private fun finish(r:Runner,reason:String) { if(runner!==r) return; runner=null; generation++;emergencyKeys.resetPress();refreshVolumeShortcut();hiddenForRun=false;temporarilyHidden=false;revealPending=false;toolbar?.visibility=View.VISIBLE;if(toolbar!=null){if(!compact)refreshMarkers();clampToolbar()};refresh(reason); if(reason!="Stopped" && reason!="Finished") Toast.makeText(this,reason,Toast.LENGTH_SHORT).show() }
    private fun overlapsToolbar(points:List<Pt>):Boolean {
        val v=toolbar ?: return false; if(v.visibility!=View.VISIBLE)return false; val loc=IntArray(2); v.getLocationOnScreen(loc); val left=loc[0].toFloat(); val top=loc[1].toFloat(); val right=left+v.width; val bottom=top+v.height
        // Conservative bounding-box check: protects the control overlay from synthetic taps.
        return points.minOf{it.x}<=right && points.maxOf{it.x}>=left && points.minOf{it.y}<=bottom && points.maxOf{it.y}>=top
    }
    private inner class Runner(profile:Profile,private val token:Int,private val w:Int,private val h:Int) {
        private val iter=steps(profile).iterator(); var paused=false; var stopping=false; private var stopReason="Stopped"; private var inFlight=false; private var completed=0L
        private var delayRemaining=0L; private var delayStart=0L; private val delayTask=Runnable { delayRemaining=0; advance() }
        private fun live()=runner===this && generation==token
        fun busy()=inFlight
        fun togglePause(){ if(stopping) return; paused=!paused; if(paused){ if(delayRemaining>0){handler.removeCallbacks(delayTask); delayRemaining=(delayRemaining-(android.os.SystemClock.uptimeMillis()-delayStart)).coerceAtLeast(0)}; refresh("Pausing / paused") } else { refresh("Running"); if(!inFlight) advance() } }
        fun requestStop(reason:String){ stopping=true; stopReason=reason; handler.removeCallbacks(delayTask); if(!inFlight) finish(this,reason) else refresh("Stopping…") }
        fun advance(){
            if(!live()||inFlight) return; if(stopping){finish(this,stopReason);return}; if(paused)return
            if(!(getSystemService(POWER_SERVICE) as PowerManager).isInteractive){finish(this,"Screen off — stopped");return}
            if(screen()!=(w to h)){finish(this,"Screen size changed");return}
            if(delayRemaining>0){delayStart=android.os.SystemClock.uptimeMillis();handler.postDelayed(delayTask,delayRemaining);return}
            if(!iter.hasNext()){finish(this,"Finished");return}
            when(val s=iter.next()){
                is Step.Wait -> {delayRemaining=s.ms; delayStart=android.os.SystemClock.uptimeMillis(); handler.postDelayed(delayTask,s.ms)}
                is Step.Gesture -> { if(s.node.kind==Kind.MULTI_TAP){val plan=multiTapPlan(s,w,h);if(plan.points.any{overlapsToolbar(listOf(it))}){
                    if(store.volumeStop==VolumeStop.OFF){finish(this,"Gesture overlaps toolbar. Move controls or enable volume stop for automatic hiding.");return}
                    temporarilyHidden=true;toolbar?.visibility=View.INVISIBLE;refresh("Toolbar hidden for gesture");inFlight=true;handler.postDelayed({if(live())dispatchMulti(plan)},40)
                }else{refresh("${s.node.title()} · ${completed+1}");dispatchMulti(plan)};return};val parts=segments(s,w,h); if(parts.any{overlapsToolbar(it.points)}){
                    if(store.volumeStop==VolumeStop.OFF){finish(this,"Gesture overlaps toolbar. Move controls or enable volume stop for automatic hiding.");return}
                    temporarilyHidden=true;toolbar?.visibility=View.INVISIBLE;refresh("Toolbar hidden for gesture");inFlight=true;handler.postDelayed({if(live())dispatch(parts,0,null)},40);return
                }; refresh("${s.node.title()} · ${completed+1}"); dispatch(parts,0,null) }
            }
        }
        private var recovering=false
        private var dispatchSerial=0L
        // Cancel a possibly stranded contact with a fresh gesture confined to
        // an input-consuming overlay, not a tap on the target app.
        private fun recoverContact(reason:String){
            if(!live()||recovering)return
            recovering=true;stopping=true;inFlight=true;refresh("Releasing touch…")
            val shield=View(this@ClickService).apply{setBackgroundColor(Color.TRANSPARENT);setOnTouchListener{_,_->true}}
            val params=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.START}
            fun done(ok:Boolean){if(!live()||!recovering)return;recovering=false;clearReleaseShield();inFlight=false;finish(this,if(ok)reason else "$reason — release unconfirmed; turn screen off")}
            try{wm.addView(shield,params);releaseShield=shield}catch(e:Exception){done(false);return}
            handler.postDelayed({
                if(!live()||!recovering)return@postDelayed
                if(!shield.isAttachedToWindow||!shield.isShown||shield.width<2||shield.height<2){done(false);return@postDelayed}
                val loc=IntArray(2);shield.getLocationOnScreen(loc)
                try{
                    val path=Path().apply{moveTo((loc[0]+shield.width/2).toFloat(),(loc[1]+shield.height/2).toFloat())}
                    val g=GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,40,false)).build()
                    if(!dispatchGesture(g,object:GestureResultCallback(){
                        override fun onCompleted(gestureDescription:GestureDescription){done(true)}
                        override fun onCancelled(gestureDescription:GestureDescription){done(false)}
                    },handler))done(false)
                }catch(e:Exception){done(false)}
            },80)
            handler.postDelayed({done(false)},1500)
        }
        private fun dispatchMulti(plan:MultiTapPlan){
            if(!live()||recovering)return
            if(stopping){inFlight=false;finish(this,stopReason);return}
            inFlight=true
            val serial=++dispatchSerial
            val started=android.os.SystemClock.uptimeMillis()
            fun current()=live()&&!recovering&&serial==dispatchSerial
            fun fail(reason:String){if(!current())return;dispatchSerial++;recoverContact(reason)}
            val watchdog=Runnable{fail("Multi-finger callback timed out — stopped")}
            try{
                val builder=GestureDescription.Builder()
                plan.points.forEach{pt->builder.addStroke(GestureDescription.StrokeDescription(Path().apply{moveTo(pt.x,pt.y)},0,plan.duration,false))}
                val accepted=dispatchGesture(builder.build(),object:GestureResultCallback(){
                    override fun onCompleted(gestureDescription:GestureDescription){
                        if(!current())return;handler.removeCallbacks(watchdog)
                        handler.postDelayed({if(current()){
                            dispatchSerial++;inFlight=false;completed++;afterGesture()
                            if(stopping)finish(this@Runner,stopReason)else handler.post{advance()}
                        }},remainingStrokeTime(started,plan.duration,android.os.SystemClock.uptimeMillis()))
                    }
                    override fun onCancelled(gestureDescription:GestureDescription){handler.removeCallbacks(watchdog);fail(if(stopping)stopReason else "Multi-finger gesture cancelled — stopped")}
                },handler)
                if(!accepted)fail("Android rejected multi-finger gesture")else handler.postDelayed(watchdog,plan.duration+2000L)
            }catch(e:Exception){fail("Multi-finger gesture failed: ${e.message}")}
        }
        private fun dispatch(parts:List<Segment>,i:Int,previous:GestureDescription.StrokeDescription?){
            if(!live()||recovering)return
            val release=stopping && previous!=null
            if(stopping && previous==null){inFlight=false;finish(this,stopReason);return}
            val seg=if(release) Segment(listOf(parts[i-1].points.last()),1) else parts[i]
            val more=!release && i<parts.lastIndex
            val pts=continuationPoints(seg,more,w,h)
            val path=Path().apply { moveTo(pts.first().x,pts.first().y);if(pts.any{it!=pts.first()})pts.drop(1).forEach{lineTo(it.x,it.y)} }
            inFlight=true
            val serial=++dispatchSerial
            val started=android.os.SystemClock.uptimeMillis()
            fun current()=live()&&!recovering&&serial==dispatchSerial
            fun fail(reason:String){if(!current())return;dispatchSerial++;if(previous!=null||more)recoverContact(reason) else {inFlight=false;finish(this,reason)}}
            try {
                val stroke=previous?.continueStroke(path,0,seg.duration,more) ?: GestureDescription.StrokeDescription(path,0,seg.duration,more)
                val gesture=GestureDescription.Builder().addStroke(stroke).build()
                val watchdog=Runnable{fail("Gesture callback timed out — stopped")}
                val accepted=dispatchGesture(gesture,object:GestureResultCallback(){
                    override fun onCompleted(gestureDescription:GestureDescription){
                        if(!current())return;handler.removeCallbacks(watchdog)
                        handler.postDelayed({if(current()){
                            dispatchSerial++
                            if(more)dispatch(parts,i+1,stroke) else {inFlight=false;completed++;afterGesture();if(stopping)finish(this@Runner,stopReason) else handler.post{advance()}}
                        }},remainingStrokeTime(started,seg.duration,android.os.SystemClock.uptimeMillis()))
                    }
                    override fun onCancelled(gestureDescription:GestureDescription){handler.removeCallbacks(watchdog);fail(if(stopping)stopReason else "Gesture cancelled — stopped")}
                },handler)
                if(!accepted)fail("Android rejected gesture") else handler.postDelayed(watchdog,seg.duration+2000L)
            }catch(e:Exception){fail("Gesture failed: ${e.message}")}
        }
    }
}
