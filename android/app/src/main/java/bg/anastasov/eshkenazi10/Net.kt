package bg.anastasov.eshkenazi10

import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class AuthError : Exception("auth")

/** GitHub: data.json lives in the public repository next to the website. */
object Gh {
    const val OWNER = "ivo831012"
    const val REPO = "eshkenazi10"
    private const val API = "https://api.github.com/repos/$OWNER/$REPO"
    private const val FILE = "data.json"

    private fun http(url: String, method: String = "GET", token: String? = null, body: String? = null): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 12000
        c.readTimeout = 20000
        c.useCaches = false
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "Eshkenazi10-Android")
        if (!token.isNullOrBlank()) c.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = c.responseCode
        val text = (if (code >= 400) c.errorStream else c.inputStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        c.disconnect()
        return code to text
    }

    /** Returns the whole data.json and its sha (null when read from the public copy). */
    fun read(token: String?): Pair<JSONObject, String?> {
        val (code, text) = http("$API/contents/$FILE?t=${System.currentTimeMillis()}", token = token)
        if (code == 404) return JSONObject().put("months", JSONObject()) to null
        if (code in 200..299) {
            val j = JSONObject(text)
            val raw = String(Base64.decode(j.getString("content"), Base64.DEFAULT), Charsets.UTF_8)
            return JSONObject(raw.ifBlank { "{}" }) to j.getString("sha")
        }
        // over the hourly limit: the public copy may be a few minutes old
        val (c2, t2) = http("https://raw.githubusercontent.com/$OWNER/$REPO/main/$FILE?t=${System.currentTimeMillis()}")
        if (c2 == 404) return JSONObject().put("months", JSONObject()) to null
        if (c2 !in 200..299) throw Exception("read $c2")
        return JSONObject(t2) to null
    }

    fun write(token: String, message: String, mutate: (JSONObject) -> Unit): JSONObject {
        repeat(2) {
            val (data, sha) = read(token)
            if (!data.has("months")) data.put("months", JSONObject())
            mutate(data)
            val content = Base64.encodeToString(data.toString(1).toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val body = JSONObject().put("message", message).put("content", content)
            if (sha != null) body.put("sha", sha)
            val (code, _) = http("$API/contents/$FILE", "PUT", token, body.toString())
            if (code in 200..299) return data
            if (code == 401 || code == 403 || code == 404) throw AuthError()
            if (code != 409 && code != 422) throw Exception("save $code")
        }
        throw Exception("save conflict")
    }

    fun canWrite(token: String): Boolean {
        val (code, text) = http(API, token = token)
        if (code !in 200..299) return false
        return JSONObject(text).optJSONObject("permissions")?.optBoolean("push") == true
    }

    data class Release(val code: Int, val name: String, val url: String)

    fun latestRelease(): Release? {
        val (code, text) = http("$API/releases/latest")
        if (code !in 200..299) return null
        val j = JSONObject(text)
        val n = j.optString("tag_name").removePrefix("v").toIntOrNull() ?: return null
        val assets = j.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name").endsWith(".apk")) return Release(n, "1.0.$n", a.getString("browser_download_url"))
        }
        return null
    }

    fun download(url: String, dest: File, progress: (Float) -> Unit) {
        var u = url
        var c: HttpURLConnection
        var hops = 0
        while (true) {
            c = URL(u).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "Eshkenazi10-Android")
            c.connectTimeout = 15000; c.readTimeout = 30000
            val code = c.responseCode
            if (code in 300..399 && hops < 5) { u = c.getHeaderField("Location"); c.disconnect(); hops++; continue }
            if (code !in 200..299) throw Exception("download $code")
            break
        }
        val total = c.contentLengthLong.takeIf { it > 0 } ?: -1L
        dest.parentFile?.mkdirs()
        c.inputStream.use { inp ->
            dest.outputStream().use { out ->
                val buf = ByteArray(32 * 1024)
                var done = 0L
                while (true) {
                    val r = inp.read(buf); if (r < 0) break
                    out.write(buf, 0, r); done += r
                    if (total > 0) progress(done.toFloat() / total)
                }
            }
        }
        c.disconnect()
    }
}

/** PBKDF2-SHA256 → AES-256-GCM, the same format the website writes. */
object VaultCrypto {
    const val ITER = 210000
    private var cache: Triple<String, String, ByteArray>? = null

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.DEFAULT)

    private fun pbkdf2(pass: ByteArray, salt: ByteArray, iter: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(pass, "HmacSHA256"))
        mac.update(salt); mac.update(byteArrayOf(0, 0, 0, 1))
        var u = mac.doFinal()
        val out = u.copyOf()
        for (i in 1 until iter) {
            u = mac.doFinal(u)
            for (j in out.indices) out[j] = (out[j].toInt() xor u[j].toInt()).toByte()
        }
        return out
    }

    private fun key(pass: String, salt: String, iter: Int): ByteArray {
        val id = "$salt:$iter"
        cache?.let { if (it.first == pass && it.second == id) return it.third }
        require(pass.isNotEmpty())
        val k = pbkdf2(pass.toByteArray(Charsets.UTF_8), unb64(salt), iter)
        cache = Triple(pass, id, k)
        return k
    }

    fun open(raw: JSONObject, pass: String): Vault {
        val k = key(pass, raw.getString("salt"), raw.optInt("iter", ITER))
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(128, unb64(raw.getString("iv"))))
        return vaultFromJson(JSONObject(String(c.doFinal(unb64(raw.getString("ct"))), Charsets.UTF_8)))
    }

    fun seal(v: Vault, pass: String, salt: String? = null, iter: Int = ITER): JSONObject {
        val rnd = SecureRandom()
        val s = salt ?: b64(ByteArray(16).also { rnd.nextBytes(it) })
        val k = key(pass, s, iter)
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(128, iv))
        val ct = c.doFinal(vaultToJson(v).toString().toByteArray(Charsets.UTF_8))
        return JSONObject().put("v", 1).put("kdf", "PBKDF2-SHA256").put("iter", iter).put("salt", s).put("iv", b64(iv)).put("ct", b64(ct))
    }

    fun forget() { cache = null }
}
