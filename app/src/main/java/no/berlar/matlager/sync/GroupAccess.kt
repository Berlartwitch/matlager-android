package no.berlar.matlager.sync

import no.berlar.matlager.language.*

import java.net.URI
import java.security.*
import java.security.interfaces.ECPublicKey
import java.security.spec.*
import java.util.Base64
import java.util.UUID
import javax.crypto.*
import javax.crypto.spec.*
import org.json.*
import no.berlar.matlager.data.AccessKeys

data class Member(val id: String, val name: String, val state: String) {
    val fingerprint get() = id.replace("-", "").take(12).uppercase().chunked(4).joinToString(" ")
}

internal object GroupAccess {
    private val random = SecureRandom()
    private fun random(n: Int) = ByteArray(n).also { random.nextBytes(it) }
    private fun enc(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    private fun dec(s: String) = Base64.getUrlDecoder().decode(s)
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
    private fun pub(s: String): ECPublicKey {
        require(s.length in 100..150)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(dec(s))) as ECPublicKey
        require(key.params.curve.field.fieldSize == 256 && enc(key.encoded) == s)
        return key
    }
    fun id(key: String): String {
        val b = java.nio.ByteBuffer.wrap(hash(dec(key)))
        return UUID(b.long,b.long).toString()
    }
    fun generate(): JSONObject {
        val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        return JSONObject().put("pub",enc(pair.public.encoded)).put("priv",enc(pair.private.encoded))
            .put("peers",JSONObject()).put("sent",0)
    }
    fun relay(code: String) = code.split('.')[3].let { if (it=="default") "" else String(dec(it),Charsets.UTF_8) }
    fun owner(code: String) = code.split('.')[1]
    fun invite(keys: JSONObject, relay: String) = validate("ML7."+keys.getString("pub")+"."+enc(random(16))+"."+(if (relay.isBlank()) "default" else enc(relay.trim().toByteArray())))
    fun validate(code: String): String {
        val parts = code.split('.')
        require(code.length <= 900 && parts.size == 4 && parts[0]=="ML7" && dec(parts[2]).size==16) { Words.INVALID_INVITE() }
        pub(owner(code))
        val url = relay(code)
        if (url.isNotEmpty()) {
            val u = URI(url)
            require(u.scheme=="wss" && !u.host.isNullOrBlank() && u.userInfo==null && u.fragment==null && u.query==null &&
                url.length <= 480 && url.all { it.code in 33..126 }) { Words.USE_A_SECURE_SERVER_ADDRESS_STARTING() }
        }
        return code
    }
    fun peers(k: JSONObject) = k.getJSONObject("peers")
    fun name(s: String): String = s.trim().also { require(it.length in 1..40 && it.none { c -> c.isISOControl() }) }
    fun members(row: AccessKeys?): List<Member> {
        val k = row?.let { JSONObject(it.payload) } ?: return emptyList()
        val list = k.optJSONObject("list") ?: peers(k)
        return list.keys().asSequence().map { key ->
            val r = list.getJSONObject(key)
            Member(key,r.getString("name"),r.getString("state"))
        }.filter { it.state != "removed" }.sortedBy { it.name.lowercase() }.toList()
    }
    fun roster(k: JSONObject, name: String): JSONObject {
        val list = JSONObject().put(id(k.getString("pub")),JSONObject().put("name",name).put("state","owner"))
        val peers = peers(k)
        for (i in peers.keys()) {
            val p = peers.getJSONObject(i)
            if (p.getString("state")=="active") list.put(i,JSONObject().put("name",p.getString("name")).put("state","active"))
        }
        return list
    }
    // Per-device ECDH keys. Bind both directions and the invitation to the key.
    // Knowing the invitation or a different member's key never grants access to stock.
    private fun cipher(k: JSONObject, code: String, other: String, sender: String, recipient: String, iv: ByteArray, mode: Int): Cipher {
        val priv = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(dec(k.getString("priv"))))
        val secret = KeyAgreement.getInstance("ECDH").run { init(priv); doPhase(pub(other),true); generateSecret() }
        val context = "Matlager/7/$sender/$recipient".toByteArray()
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(hash(code.toByteArray()),"HmacSHA256"))
        val prk = mac.doFinal(secret)
        mac.init(SecretKeySpec(prk,"HmacSHA256"))
        val key = mac.doFinal(context + byteArrayOf(1))
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv))
            updateAAD(context)
        }
    }
    fun seal(k: JSONObject,code: String,other: String,body: JSONObject): String {
        val me = k.getString("pub")
        val from = id(me); val to = id(other)
        val seq = Math.addExact(k.getLong("sent"),1L)
        k.put("sent",seq)
        val iv = random(12)
        val plain = body.put("seq",seq).toString().toByteArray()
        val bytes = cipher(k,code,other,from,to,iv,Cipher.ENCRYPT_MODE).doFinal(plain)
        val lane = body.optJSONObject("body")?.optString("type") ?: body.getString("kind")
        return JSONObject().put("lane",lane).put("device",from).put("to",to).put("pub",me).put("box",enc(iv+bytes)).toString()
    }
    fun open(k: JSONObject,code: String,packet: JSONObject): JSONObject {
        val from = packet.getString("device"); val to = packet.getString("to")
        val other = packet.getString("pub")
        require(to==id(k.getString("pub")) && from==id(other) && from!=to)
        val bytes = dec(packet.getString("box"))
        require(bytes.size>=28)
        val plain = cipher(k,code,other,from,to,bytes.copyOfRange(0,12),Cipher.DECRYPT_MODE)
            .doFinal(bytes,12,bytes.size-12)
        return JSONObject(String(plain,Charsets.UTF_8))
    }
}
