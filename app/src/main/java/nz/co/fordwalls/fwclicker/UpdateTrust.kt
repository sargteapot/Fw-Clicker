package nz.co.fordwalls.fwclicker

import java.net.URI

object UpdateTrust {
    const val CERT="321e6cff9b5627e85a9c229ed40a27c2e9cce901495f883c3a1b1d6ba46fa633"
    const val ROOT="https://github.com/sargteapot/Fw-Clicker/releases/download/"
    private val hosts=setOf("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com")
    fun allowedUrl(raw:String):Boolean=runCatching {
        val u=URI(raw)
        u.scheme=="https" && u.userInfo==null && u.host in hosts && (u.port==-1 || u.port==443) && u.fragment==null
    }.getOrDefault(false)
    fun assetUrl(raw:String,tag:String,name:String):Boolean=tag.matches(Regex("v[0-9]+\\.[0-9]+\\.[0-9]+(?:-[A-Za-z0-9.-]+)?")) && name.matches(Regex("FW-Clicker-[0-9]+\\.apk")) && raw=="$ROOT$tag/$name" && allowedUrl(raw)
    fun trustedSigners(installed:Set<String>,download:Set<String>):Boolean=installed==setOf(CERT) && download==installed
    fun validDigest(expected:String?,actual:String):Boolean=expected!=null && expected.matches(Regex("[0-9a-fA-F]{64}")) && expected.equals(actual,true)
}
