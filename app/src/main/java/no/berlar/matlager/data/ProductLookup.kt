package no.berlar.matlager.data

import no.berlar.matlager.language.*

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

object ProductLookup {
    private val fields = listOf("product_name_nb", "product_name_no", "product_name_nn",
        "product_name", "product_name_en", "product_name_sv", "product_name_da")

    private fun preferredFields(): List<String> {
        val language = Language.current
        if (language == Language.NB) return fields
        return (listOf("product_name_" + language.tag, "product_name", "product_name_en") + fields).distinct()
    }

    fun supports(code: String) = code.length in listOf(8, 12, 13, 14) && code.all { it in '0'..'9' }

    fun readName(json: String): String? {
        val response = JSONObject(json)
        if (response.optInt("status") != 1) return null
        val product = response.optJSONObject("product") ?: return null
        return preferredFields().firstNotNullOfOrNull { field ->
            (product.opt(field) as? String)?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
        }
    }

    suspend fun findName(code: String): String? = withContext(Dispatchers.IO) {
        if (!supports(code)) return@withContext null
        val url = URL("https://world.openfoodfacts.org/api/v2/product/$code.json?product_type=all&fields=${fields.joinToString(",")}")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 3500
            connection.readTimeout = 4000
            connection.setRequestProperty("User-Agent", "Matlager/1.9 (https://github.com/Berlartwitch/matlager-android)")
            if (connection.responseCode != 200) return@withContext null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { readName(it.readText()) }
        } catch (_: IOException) { null }
          catch (_: JSONException) { null }
        finally { connection.disconnect() }
    }
}
