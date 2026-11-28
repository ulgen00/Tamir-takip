package com.cepatolyesi.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Google Drive REST (v3) üzerinden yedek dosyaları. Erişim drive.file kapsamıyla: uygulama yalnızca
 * kendi oluşturduğu klasör ve dosyaları görür, Drive'daki diğer dosyalara dokunamaz.
 * Adresler testlerde sahte sunucuya yönlendirilebilir.
 */
class DriveClient(
    private val token: String,
    private val api: String = "https://www.googleapis.com/drive/v3",
    private val upload: String = "https://www.googleapis.com/upload/drive/v3",
) {
    data class Backup(val id: String, val name: String, val createdTime: String, val size: Long)

    class DriveException(val code: Int, message: String) : IOException(message)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun request(method: String, url: String, body: ByteArray? = null, contentType: String? = null): ByteArray {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") setRequestProperty("X-HTTP-Method-Override", "PATCH")
            connectTimeout = 15000; readTimeout = 60000
            setRequestProperty("Authorization", "Bearer $token")
            if (body != null) { doOutput = true; setRequestProperty("Content-Type", contentType ?: "application/json; charset=UTF-8") }
        }
        if (body != null) c.outputStream.use { it.write(body) }
        val code = c.responseCode
        val bytes = (if (code < 400) c.inputStream else c.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
        if (code >= 400) throw DriveException(code, "Drive hatası $code: " + String(bytes).take(300))
        return bytes
    }

    private fun json(b: ByteArray) = JSONObject(String(b, Charsets.UTF_8))

    /** Bağlı hesabın e-posta adresi */
    fun email(): String = json(request("GET", "$api/about?fields=user(emailAddress)")).optJSONObject("user")?.optString("emailAddress").orEmpty()

    /** Yedek klasörünü bulur, yoksa oluşturur */
    fun folderId(name: String = FOLDER): String {
        val q = "mimeType='application/vnd.google-apps.folder' and name='${name.replace("'", "\\'")}' and trashed=false"
        val r = json(request("GET", "$api/files?q=${enc(q)}&spaces=drive&fields=${enc("files(id,name)")}"))
        r.optJSONArray("files")?.takeIf { it.length() > 0 }?.let { return it.getJSONObject(0).getString("id") }
        val body = JSONObject().put("name", name).put("mimeType", "application/vnd.google-apps.folder").toString().toByteArray()
        return json(request("POST", "$api/files?fields=id", body)).getString("id")
    }

    /** Klasördeki yedekler, en yenisi başta */
    fun list(folder: String): List<Backup> {
        val q = "'$folder' in parents and trashed=false"
        val r = json(request("GET", "$api/files?q=${enc(q)}&orderBy=${enc("createdTime desc")}&pageSize=100&fields=${enc("files(id,name,createdTime,size)")}"))
        val a = r.optJSONArray("files") ?: JSONArray()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { Backup(it.getString("id"), it.optString("name"), it.optString("createdTime"), it.optString("size", "0").toLongOrNull() ?: 0) }
    }

    /** Aynı adda dosya varsa içeriğini günceller, yoksa yeni dosya oluşturur. Dosya kimliğini döner. */
    fun uploadOrUpdate(folder: String, name: String, content: ByteArray): String {
        val existing = list(folder).firstOrNull { it.name == name }
        val boundary = "cepatolyesi" + System.nanoTime()
        val meta = JSONObject().put("name", name).put("mimeType", "application/json").apply {
            if (existing == null) put("parents", JSONArray().put(folder))
        }
        val body = buildString {
            append("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n").append(meta.toString()).append("\r\n")
            append("--$boundary\r\nContent-Type: application/json\r\n\r\n")
        }.toByteArray() + content + "\r\n--$boundary--\r\n".toByteArray()
        val ct = "multipart/related; boundary=$boundary"
        val r = if (existing == null) request("POST", "$upload/files?uploadType=multipart&fields=id", body, ct)
                else request("PATCH", "$upload/files/${existing.id}?uploadType=multipart&fields=id", body, ct)
        return json(r).getString("id")
    }

    /** En yeni keep yedeği bırakıp eskilerini siler; silinen sayısını döner */
    fun prune(folder: String, keep: Int): Int {
        val old = list(folder).drop(keep)
        old.forEach { request("DELETE", "$api/files/${it.id}") }
        return old.size
    }

    fun download(id: String): ByteArray = request("GET", "$api/files/$id?alt=media")

    companion object {
        const val FOLDER = "Cep Atölyesi Yedekleri"
        const val KEEP = 30
        fun fileName(date: String) = "cep-atolyesi-yedek-$date.json"
    }
}
