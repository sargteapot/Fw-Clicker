package nz.co.fordwalls.fwclicker

import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import org.json.JSONArray
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.security.MessageDigest

/** Manual-only updater. Downloads public release APKs and requires the installed signing certificate. */
object AppUpdater {
    private const val API="https://api.github.com/repos/sargteapot/Fw-Clicker/releases?per_page=30"
    private const val MAX_APK=50L*1024*1024
    private val assetPattern=Regex("FW-Clicker-([0-9]+)\\.apk")
    private data class Release(val code:Long,val tag:String,val url:String,val digest:String?)
    @Suppress("DEPRECATION") private fun code(p:PackageInfo)=if(Build.VERSION.SDK_INT>=28)p.longVersionCode else p.versionCode.toLong()
    @Suppress("DEPRECATION") private fun signingFlags()=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    @Suppress("DEPRECATION") private fun signatures(p:PackageInfo):Set<String>{
        val signers=if(Build.VERSION.SDK_INT>=28)p.signingInfo?.apkContentsSigners else p.signatures
        return signers?.map{sig->MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}}?.toSet().orEmpty()
    }
    @Suppress("DEPRECATION") private fun installed(a:Activity)=a.packageManager.getPackageInfo(a.packageName,signingFlags())
    private val busy=java.util.concurrent.atomic.AtomicBoolean(false)
    private fun request(url:String):HttpsURLConnection {
        var next=URL(url)
        repeat(6){
            require(UpdateTrust.allowedUrl(next.toString())){"Unexpected update host"}
            val c=next.openConnection() as HttpsURLConnection;c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=30000;c.setRequestProperty("User-Agent","FW-Clicker-Updater");c.setRequestProperty("Accept","application/json, application/octet-stream")
            val status=c.responseCode
            if(status in listOf(301,302,303,307,308)){val redirect=c.getHeaderField("Location") ?: error("Missing redirect");c.disconnect();next=URL(next,redirect)}
            else {if(status!=200){c.disconnect();error("GitHub returned HTTP $status")};return c}
        };error("Too many redirects")
    }
    private fun find(a:Activity):Release? {
        val current=code(installed(a));val conn=request(API)
        val raw=try{conn.inputStream.use{input->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=2_000_000){"Release metadata too large"};out.write(buf,0,n)};out.toString("UTF-8")}}finally{conn.disconnect()}
        val releases=JSONArray(raw);var best:Release?=null
        for(i in 0 until releases.length()){
            val r=releases.getJSONObject(i);if(r.optBoolean("draft"))continue
            val assets=r.optJSONArray("assets")?:continue
            for(j in 0 until assets.length()){
                val asset=assets.getJSONObject(j);val name=asset.optString("name");val version=assetPattern.matchEntire(name)?.groupValues?.get(1)?.toLongOrNull()?:continue
                val url=asset.optString("browser_download_url");if(!UpdateTrust.assetUrl(url,r.optString("tag_name"),name)||version<=current||version<=(best?.code?:0)||asset.optLong("size") !in 1..MAX_APK)continue
                best=Release(version,r.optString("tag_name"),url,asset.optString("digest").takeIf{it.matches(Regex("sha256:[0-9a-fA-F]{64}"))}?.substringAfter(':'))
            }
        };return best
    }
    private fun message(a:Activity,title:String,text:String){if(!a.isFinishing&&!a.isDestroyed)AlertDialog.Builder(a).setTitle(title).setMessage(text).setPositiveButton("OK",null).show()}
    private fun task(a:Activity,title:String,work:()->Unit){
        if(ClickService.instance?.isRunning()==true){message(a,"Stop automation first","Stop the active routine before checking for or installing updates.");return}
        ClickService.instance?.closeForSensitiveScreen()
        if(!busy.compareAndSet(false,true)){message(a,"Update already running","Finish the current update check first.");return}
        val dialog=AlertDialog.Builder(a).setMessage(title).setCancelable(false).create();dialog.show()
        Thread{try{work()}catch(e:Exception){a.runOnUiThread{message(a,"Update unavailable",e.message?:"Update failed")}}finally{busy.set(false);a.runOnUiThread{if(!a.isDestroyed)dialog.dismiss()}}}.start()
    }
    fun check(a:Activity){task(a,"Checking GitHub releases…"){
        val release=find(a);a.runOnUiThread{if(a.isFinishing||a.isDestroyed)return@runOnUiThread
            if(release==null)message(a,"No newer release","No newer published APK was found. Test builds in GitHub Actions are not updates.")
            else AlertDialog.Builder(a).setTitle("Update ${release.tag} available").setMessage("Download the APK from the public FW Clicker repository and verify its package name, version and signing certificate. Android will ask you to confirm installation.").setNegativeButton("Cancel",null).setPositiveButton("Download"){_,_->download(a,release)}.show()
        }
    }}
    @Suppress("DEPRECATION") private fun download(a:Activity,r:Release){
        if(ClickService.instance?.isRunning()==true){message(a,"Stop automation first","Stop the active routine before installing updates.");return}
        ClickService.instance?.closeForSensitiveScreen()
        if(!a.packageManager.canRequestPackageInstalls()){
            AlertDialog.Builder(a).setTitle("Installation permission").setMessage("Android requires your approval for FW Clicker to request updates. Only allow this for the trusted, signed release. Return here and check again after changing the setting.").setNegativeButton("Cancel",null).setPositiveButton("Open settings"){_,_->runCatching{a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:${a.packageName}")))}.onFailure{message(a,"Settings unavailable",it.message?:"Open app settings manually")}}.show();return
        }
        task(a,"Downloading and verifying update…"){
            val folder=File(a.cacheDir,"updates").apply{mkdirs()};val tmp=File(folder,"download.tmp.apk");val apk=File(folder,"FW-Clicker.apk");tmp.delete();apk.delete()
            try{
                val conn=request(r.url);val digest=MessageDigest.getInstance("SHA-256");var size=0L
                try{conn.inputStream.use{input->tmp.outputStream().use{out->val buf=ByteArray(65536);while(true){val n=input.read(buf);if(n<0)break;size+=n;require(size<=MAX_APK){"APK exceeds size limit"};digest.update(buf,0,n);out.write(buf,0,n)}}}}finally{conn.disconnect()}
                val actual=digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)};require(UpdateTrust.validDigest(r.digest,actual)){"Missing or mismatched release checksum. Download the official release manually if needed."}
                val pm=a.packageManager;val p=pm.getPackageArchiveInfo(tmp.absolutePath,signingFlags())?:error("Invalid APK")
                val old=installed(a);require(p.packageName==a.packageName && code(p)==r.code && code(p)>code(old)){"Wrong application or version"};require(UpdateTrust.trustedSigners(signatures(old),signatures(p))){"Signing certificate differs. Export profiles before installing the official signed build separately."}
                require(tmp.renameTo(apk)){"Cannot prepare APK"}
                a.runOnUiThread{if(a.isFinishing||a.isDestroyed)return@runOnUiThread;if(ClickService.instance?.isRunning()==true){message(a,"Stop automation first","Check again after stopping your routine.");return@runOnUiThread}
                    ClickService.instance?.closeForSensitiveScreen()
                    val uri=Uri.parse("content://${a.packageName}.updates/FW-Clicker.apk");val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching{a.startActivity(intent)}.onFailure{message(a,"Installer unavailable",it.message?:"Android declined the install request")}
                }
            }finally{tmp.delete()}
        }
    }
}

/** Only the verified, private-cache APK is exposed, and only through an explicit read grant. */
class UpdateFileProvider:ContentProvider(){
    override fun onCreate()=true
    private fun file(uri:Uri):File{require(uri.path=="/FW-Clicker.apk"){"Unknown update file"};return File(requireNotNull(context).cacheDir,"updates/FW-Clicker.apk")}
    override fun getType(uri:Uri):String{file(uri);return "application/vnd.android.package-archive"}
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor{require(mode=="r");return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY)}
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor{
        val f=file(uri);val cols=projection?.map{it}?.toTypedArray()?:arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)
        return MatrixCursor(cols).apply{addRow(cols.map{when(it){OpenableColumns.DISPLAY_NAME->f.name;OpenableColumns.SIZE->f.length();else->null}})}
    }
    override fun insert(uri:Uri,values:ContentValues?):Uri?=throw UnsupportedOperationException()
    override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
    override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
}
