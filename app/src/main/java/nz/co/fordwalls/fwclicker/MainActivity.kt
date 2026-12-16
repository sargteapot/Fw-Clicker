package nz.co.fordwalls.fwclicker

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.math.roundToInt

class MainActivity:Activity(){
    private lateinit var store:Store
    private lateinit var profile:Profile
    private lateinit var root:LinearLayout
    private var sequenceOpen=false
    private val blue=FwTheme.ice;private val green=FwTheme.green;private val orange=FwTheme.orange;private val red=FwTheme.red
    private val mint=FwTheme.gold; private val muted=FwTheme.muted; private val panel=FwTheme.panel
    private fun dp(n:Int)=(n*resources.displayMetrics.density).roundToInt()
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);store=Store(this)}
    override fun onResume(){super.onResume();profile=store.active();render()}
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    private fun label(s:String,size:Float=14f,color:Int=Color.WHITE,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(0,dp(4),0,dp(4))}
    private fun col()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun row()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun btn(s:String,action:()->Unit)=Button(this).apply{text=s;isAllCaps=false;minWidth=0;minimumWidth=0;setPadding(dp(10),dp(8),dp(10),dp(8));FwTheme.textControl(this);setOnClickListener{action()}}
    private fun chip(s:String,action:()->Unit)=btn(s,action).apply{textSize=12f;minHeight=dp(36);minimumHeight=dp(36)}
    private fun card()=col().apply{setPadding(dp(14),dp(12),dp(14),dp(12));background=FwTheme.surface(this@MainActivity);layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)}}
    private fun edit(value:String,hint:String="",numeric:Boolean=false)=EditText(this).apply{setText(value);this.hint=hint;setSingleLine(true);inputType=if(numeric)InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT;setSelection(text.length);configureEditorInput(this)}
    private fun save(){try{store.saveActive(profile)}catch(e:Exception){toast(e.message?:"Cannot save routine");profile=store.active()};ClickService.instance?.refreshMarkers();render()}
    private fun render(){
        val scroll=ScrollView(this).apply{isFillViewport=true;clipToPadding=false;setBackgroundColor(FwTheme.background)};root=col().apply{setPadding(dp(16),dp(16),dp(16),dp(28))};scroll.addView(root);setContentView(scroll)
        val header=row();val mark=ImageView(this).apply{setImageResource(R.drawable.fw_clicker_brand);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="FW Clicker logo"}
        header.addView(mark,LinearLayout.LayoutParams(dp(60),dp(60)).apply{rightMargin=dp(12)})
        val titleCol=col();titleCol.addView(label("FW Clicker",27f,FwTheme.text,true).apply{typeface=Typeface.create("serif",Typeface.BOLD)});titleCol.addView(label("FORD WALLS  /  GESTURE STUDIO",10f,FwTheme.purple,true).apply{letterSpacing=.08f});header.addView(titleCol,LinearLayout.LayoutParams(0,-2,1f));header.addView(btn("⚙"){mainSettings()}.apply{contentDescription="Settings"},LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(header)
        root.addView(label("INDEPENDENT SOFTWARE  •  ${packageManager.getPackageInfo(packageName,0).versionName}",11f,muted,true).apply{setPadding(0,dp(10),0,dp(14))})
        val service=ClickService.instance;val ready=service!=null && store.accessibilityConsent
        val p=card().apply{background=FwTheme.surface(this@MainActivity,0xFF233D59.toInt(),FwTheme.panel,16,0xFF536B84.toInt())}
        p.addView(label("CURRENT ROUTINE",11f,FwTheme.gold,true).apply{letterSpacing=.10f});p.addView(label(profile.name,25f,FwTheme.text,true));p.addView(label("${actionEntries(profile.nodes).size} actions · ${if(profile.infinite) "Until stopped" else "${profile.repeats} repeats"}",14f,muted))
        val launch=btn(if(!ready)"Enable accessibility" else "▶  Launch floating controller"){if(service==null || !store.accessibilityConsent)accessibilitySetup()else{service.showToolbar();moveTaskToBack(true)}}.apply{FwTheme.textControl(this,true,12);layoutParams=LinearLayout.LayoutParams(-1,dp(52)).apply{topMargin=dp(10)}};p.addView(launch)
        p.addView(btn("Save named routine"){saveProfile()}.apply{layoutParams=LinearLayout.LayoutParams(-1,dp(46)).apply{topMargin=dp(8)}})
        p.addView(label(if(ready)"✓ Accessibility enabled" else "○ Accessibility setup required",12f,if(ready)green else orange,true));root.addView(p)
        root.addView(label("WORKSPACE",11f,FwTheme.gold,true).apply{letterSpacing=.12f;setPadding(0,dp(10),0,dp(4))})
        fun tile(symbol:String,title:String,detail:String,color:Int,action:()->Unit)=card().apply{gravity=Gravity.START;isClickable=true;isFocusable=true;contentDescription=title;foreground=FwTheme.iconFeedback(this@MainActivity);addView(label(symbol,26f,color,true));addView(label(title,15f,FwTheme.text,true));addView(label(detail,12f,muted));minimumHeight=dp(112);setOnClickListener{action()}}
        fun pair(a:LinearLayout,b:LinearLayout){val r=row();listOf(a,b).forEach{v->r.addView(v,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(5))})};root.addView(r)}
        pair(tile("+","New routine","Start fresh",green){newRoutine()},tile("▣","Saved routines","Your library",FwTheme.gold){profiles()})
        pair(tile("☷","Edit sequence","Arrange actions",blue){sequenceOpen=!sequenceOpen;render()},tile("⚗","Gesture lab","Test your gestures",0xFFB79AF5.toInt()){startActivity(Intent(this,GestureLabActivity::class.java))})
        pair(tile("⚙","Toolbar settings","Size and opacity",blue){toolbarSettings()},tile("■","Emergency stop","Volume shortcut",red){volumeShortcutSettings()})
        pair(tile("⇄","Import / Export","Manage backups",muted){ioMenu()},tile("↻","Check for updates","Signed releases",green){AppUpdater.check(this)})
        root.addView(label("TRUST & PRIVACY",11f,FwTheme.gold,true).apply{letterSpacing=.12f;setPadding(0,dp(10),0,dp(4))})
        val privacy=card();privacy.addView(label("Your device. Your routines.",17f,FwTheme.text,true));privacy.addView(label("Local automation • No advertising or tracking",12f,muted));privacy.addView(btn("Privacy & accessibility"){privacyMenu()});root.addView(privacy)
        if(sequenceOpen){val title=row();title.addView(label("Sequence",19f,Color.WHITE,true),LinearLayout.LayoutParams(0,-2,1f));title.addView(btn("+ Action"){chooseAction(profile.nodes)});root.addView(title);val r=row();r.addView(btn("Settings"){profileSettings()});r.addView(btn("Save routine"){saveProfile()});root.addView(r)
            if(profile.nodes.isEmpty())root.addView(label("Add actions here or directly on the live screen.",14f,muted));unreachableAction(profile.nodes)?.let{root.addView(label("${it.title()} repeats forever. Later actions will not run.",14f,orange,true))};renderNodes(profile.nodes,root,0)}
    }
    private fun newRoutine(){AlertDialog.Builder(this).setMessage("Replace current draft? Save a named copy first if needed.").setNegativeButton("Cancel",null).setPositiveButton("New"){_,_->profile=Profile();store.selected=null;save()}.show()}
    private fun mainSettings(){AlertDialog.Builder(this).setTitle("FW Clicker settings").setItems(arrayOf("Routine settings","Save named routine","Toolbar settings","Emergency stop","Accessibility settings","Privacy & accessibility")){_,i->when(i){0->profileSettings();1->saveProfile();2->toolbarSettings();3->volumeShortcutSettings();4->accessibilitySetup();5->privacyMenu()}}.show()}
    private fun accessibilitySetup(){
        val service=ClickService.instance
        if(service?.isRunning()==true){toast("Stop automation first");return}
        service?.closeForSensitiveScreen()
        if(store.accessibilityConsent){startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));return}
        AlertDialog.Builder(this).setTitle("Allow gesture automation?")
            .setMessage(PrivacyNotice.ACCESSIBILITY).setNegativeButton("Not now",null)
            .setPositiveButton("I agree — continue"){_,_->store.accessibilityConsent=true;startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}.show()
    }
    private fun privacyMenu(){
        AlertDialog.Builder(this).setTitle("Privacy & accessibility")
            .setMessage(PrivacyNotice.ACCESSIBILITY+"\n\n"+PrivacyNotice.DATA)
            .setNegativeButton("Close",null).setNeutralButton("Privacy policy"){_,_->startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(PrivacyNotice.POLICY)))}
            .setPositiveButton("Revoke consent"){_,_->
                val service=ClickService.instance
                if(service?.isRunning()==true){toast("Stop automation before revoking consent")}else{store.accessibilityConsent=false;service?.closeForSensitiveScreen();service?.disableSelf();render()}
            }.show()
    }
    private fun ioMenu(){AlertDialog.Builder(this).setTitle("Import / Export").setItems(arrayOf("Import routine","Export current routine")){_,i->if(i==0)startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE),10)else startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"${profile.name}.fwclicker.json"),11)}.show()}
    private fun renderNodes(nodes:MutableList<Node>,parent:LinearLayout,depth:Int){
        nodes.forEachIndexed{index,n->
            val box=card();if(depth>0)(box.layoutParams as LinearLayout.LayoutParams).leftMargin=dp(minOf(depth*8,40));val selected=store.selected==n.id
            box.addView(label("${index+1}. ${n.title()}${if(selected)"  • SELECTED" else ""}",16f,if(selected)mint else Color.WHITE,true));box.addView(label(n.summary(),13f,muted))
            val a=row();a.addView(chip("Edit"){editNode(n)});if(n.gesture())a.addView(chip(if(selected)if(n.kind==Kind.MULTI_TAP)"Record positions" else "Record path" else "Select"){store.selected=n.id;save();if(selected){val s=ClickService.instance;if(s==null)toast("Enable accessibility first")else{s.showToolbar();moveTaskToBack(true);toast("Open toolbar settings → Draw selected path")}}});if(n.kind==Kind.GROUP)a.addView(chip("+ Child"){if(depth>=11)toast("Maximum nesting reached")else chooseAction(n.children)});box.addView(a)
            val b=row();b.addView(chip("↑"){if(index>0){java.util.Collections.swap(nodes,index,index-1);save()}}.apply{isEnabled=index>0});b.addView(chip("↓"){if(index<nodes.lastIndex){java.util.Collections.swap(nodes,index,index+1);save()}}.apply{isEnabled=index<nodes.lastIndex});b.addView(chip("Copy"){nodes.add(index+1,Codec.duplicate(n));save()});b.addView(chip("Delete"){AlertDialog.Builder(this).setMessage("Delete ${n.title()} and any children?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->nodes.remove(n);if(store.selected?.let{findNode(profile.nodes,it)}==null)store.selected=null;save()}.show()});box.addView(b)
            if(n.gesture()&&n.points.isNotEmpty()){val pathTools=row();pathTools.addView(chip("Points"){editPoints(n)});if(n.moving())pathTools.addView(chip("Reverse"){n.points=n.points.reversed();save()});box.addView(pathTools)}
            if(n.kind==Kind.GROUP)renderNodes(n.children,box,depth+1);parent.addView(box)
        }
    }
    private fun chooseAction(nodes:MutableList<Node>){val kinds=Kind.values();AlertDialog.Builder(this).setTitle("Add action").setItems(arrayOf("Tap","Click and hold","Straight swipe","Custom drag / hold and drag","Wait","Repeat group","Continuous scroll","Multi-finger tap")){_,i->val n=defaultAction(kinds[i]);ActionEditor(this).show(n,nodes.size+1,nodes.size+1,{idx->placeInOrder(nodes,n,idx);if(n.gesture())store.selected=n.id;save()})}.show()}
    private fun readSpan(e:EditText,min:Long,max:Long):Span{
        val parts=e.text.toString().trim().split(Regex("\\s*[-–]\\s*"));require(parts.size in 1..2){"Enter a number or min-max range"};val first=parts.first().toLongOrNull()?:error("Invalid number");val last=parts.last().toLongOrNull()?:error("Invalid number");return Span(first,last).also{require(it.valid(min,max)){"Use $min to $max, minimum first"}}
    }
    private fun spanField(box:LinearLayout,title:String,s:Span):EditText{box.addView(label(title,13f,muted));return edit(s.toString(),"Fixed or min-max").also{it.inputType=InputType.TYPE_CLASS_TEXT;box.addView(it)}}
    private fun dialogBody():Pair<ScrollView,LinearLayout>{val b=col().apply{setPadding(dp(20),dp(8),dp(20),dp(16))};return editorScroll(this,b) to b}
    private fun editNode(n:Node){val e=actionEntries(profile.nodes).firstOrNull{it.node.id==n.id}?:return;ActionEditor(this).show(n,e.siblings.indexOf(n)+1,e.siblings.size,{idx->placeInOrder(e.siblings,n,idx);save()})}
    private fun editPoints(n:Node){
        val (scroll,b)=dialogBody();b.addView(label("Screen coordinates in pixels, one x,y pair per line. Recorded size: ${n.width} × ${n.height}.",13f,muted));val points=EditText(this).apply{setText(n.points.joinToString("\n"){"${it.x},${it.y}"});inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE;minLines=4;maxLines=12;gravity=Gravity.TOP};b.addView(points)
        val d=AlertDialog.Builder(this).setTitle("Edit gesture points").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener{d.getButton(-1).setOnClickListener{try{val parsed=points.text.toString().lineSequence().filter{it.isNotBlank()}.map{line->val p=line.split(',');require(p.size==2){"Each line must contain x,y"};Pt(p[0].trim().toFloat(),p[1].trim().toFloat())}.toList();require(parsed.size<=10000){"Too many points"};require(when(n.kind){Kind.SWIPE->parsed.size==2;Kind.SCROLL->parsed.size==2 && parsed.first()!=parsed.last();Kind.DRAG->parsed.size>=2;Kind.MULTI_TAP->validMultiPoints(parsed);else->parsed.size==1}){"Incorrect number of points"};require(parsed.all{it.x.isFinite()&&it.y.isFinite()&&it.x in 0f..(n.width-1f)&&it.y in 0f..(n.height-1f)}){"Point outside recorded screen"};n.points=parsed;save();d.dismiss()}catch(e:Exception){toast(e.message?:"Invalid coordinates")}}};prepareEditorWindow(d);d.show();finishEditorWindow(d)
    }
    private fun volumeShortcutSettings(){
        val (scroll,b)=dialogBody();val modes=VolumeStop.values();val choices=RadioGroup(this);modes.forEachIndexed{i,m->choices.addView(RadioButton(this).apply{id=200+i;text=m.label})};choices.check(200+store.volumeStop.ordinal);b.addView(choices)
        val double=CheckBox(this).apply{text="Press once to reveal toolbar; twice within 800 ms to stop";isChecked=store.doublePressStop};b.addView(double);b.addView(label("A held button does not count as two presses. Single-press stop remains available. Volume works normally when idle.",13f,muted))
        AlertDialog.Builder(this).setTitle("Volume-button shortcut").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->store.volumeStop=modes[choices.checkedRadioButtonId-200];store.doublePressStop=double.isChecked;ClickService.instance?.refreshVolumeShortcut();render()}.show()
    }
    private fun toolbarSettings(){
        val (scroll,b)=dialogBody();val amount=label("Opacity: ${store.toolbarOpacity}%");b.addView(amount);val slider=SeekBar(this).apply{max=70;progress=store.toolbarOpacity-30};b.addView(slider)
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean){amount.text="Opacity: ${p+30}%"};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){}})
        val compact=CheckBox(this).apply{text="Collapse automatically when running";isChecked=store.collapseOnRun};b.addView(compact)
        val hide=CheckBox(this).apply{text="Hide completely during automation (volume shortcut restores)";isChecked=store.hideOnRun;isEnabled=store.doublePressStop&&store.volumeStop!=VolumeStop.OFF};b.addView(hide)
        b.addView(label("Collapsed mode is one square. Tap to play or pause; hold to expand; drag to move.",13f,muted));b.addView(label("Enable the double-press volume shortcut before hiding controls. If a volume shortcut is enabled, an overlapping gesture temporarily hides the toolbar. Otherwise the routine stops safely.",13f,muted))
        AlertDialog.Builder(this).setTitle("Floating toolbar").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->store.toolbarOpacity=slider.progress+30;store.collapseOnRun=compact.isChecked;store.hideOnRun=hide.isChecked&&hide.isEnabled;ClickService.instance?.refreshToolbarSettings();render()}.show()
    }
    private fun profileSettings(){val (scroll,b)=dialogBody();b.addView(label("Routine name"));val name=edit(profile.name);b.addView(name);val rep=spanField(b,"Whole-sequence repetitions",profile.repeats);val forever=CheckBox(this).apply{text="Repeat whole sequence until stopped";isChecked=profile.infinite};b.addView(forever);val d=AlertDialog.Builder(this).setTitle("Routine settings").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener{d.getButton(-1).setOnClickListener{try{val r=readSpan(rep,1,100000);profile.name=name.text.toString().trim().take(100).ifBlank{"Untitled"};profile.repeats=r;profile.infinite=forever.isChecked;save();d.dismiss()}catch(e:Exception){toast(e.message?:"Invalid range")}}};prepareEditorWindow(d);d.show();finishEditorWindow(d)}
    private fun saveProfile(){val name=edit(profile.name);val d=AlertDialog.Builder(this).setTitle("Save named copy").setView(name).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener{d.getButton(-1).setOnClickListener{val key=name.text.toString().trim().take(100);if(key.isBlank()){toast("Enter a profile name");return@setOnClickListener};fun write(){try{profile.name=key;store.saveNamed(profile);save();d.dismiss();toast("Profile saved")}catch(e:Exception){toast(e.message?:"Cannot save profile")}};if(key in store.names())AlertDialog.Builder(this).setMessage("Replace saved profile $key?").setNegativeButton("Cancel",null).setPositiveButton("Replace"){_,_->write()}.show()else write()}};prepareEditorWindow(d);d.show();finishEditorWindow(d)}
    private fun profiles(){val names=store.names();val choices=(listOf("New blank routine")+names).toTypedArray();AlertDialog.Builder(this).setTitle("Saved profiles").setItems(choices){_,i->if(i==0){AlertDialog.Builder(this).setMessage("Replace the active routine with a blank one? Save a named copy first if needed.").setNegativeButton("Cancel",null).setPositiveButton("New"){_,_->profile=Profile();store.selected=null;save()}.show()}else{val key=names[i-1];AlertDialog.Builder(this).setTitle(key).setItems(arrayOf("Load (replace active routine)","Delete saved copy")){_,action->if(action==0){store.loadNamed(key)?.let{profile=it;store.selected=null;save()}}else AlertDialog.Builder(this).setMessage("Delete saved copy $key?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->store.deleteNamed(key)}.show()}.show()}}.show()}
    @Deprecated("Legacy activity result for a dependency-free app") override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK)return;val uri=data?.data?:return;try{if(requestCode==10){val raw=contentResolver.openInputStream(uri)?.use{stream->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=stream.read(buffer);if(n<0)break;require(out.size()+n<=5_000_000){"Profile too large"};out.write(buffer,0,n)};out.toString("UTF-8")}?:error("Cannot read file");val imported=Codec.decode(raw);AlertDialog.Builder(this).setMessage("Import ${imported.name} and replace the active routine?").setNegativeButton("Cancel",null).setPositiveButton("Import"){_,_->profile=imported;store.selected=null;save();toast("Imported")}.show()}else if(requestCode==11){contentResolver.openOutputStream(uri)?.use{it.write(Codec.encode(store.active()).toByteArray(Charsets.UTF_8))}?:error("Cannot open output");toast("Profile exported")}}catch(e:Exception){toast("File error: ${e.message}")}}
}
