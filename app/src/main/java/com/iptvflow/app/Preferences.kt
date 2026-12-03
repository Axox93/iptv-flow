package com.iptvflow.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

val Context.flowStore by preferencesDataStore("flow_private")
data class Settings(val active: String="", val dark: Boolean=true, val autoplay: Boolean=true, val buffer: Int=15, val refreshHours: Int=24, val parental: Boolean=false, val language: String="fr")
class Preferences(private val context: Context) {
    val downloads=context.flowStore.data.map(::offlineOptions)
    val settings = context.flowStore.data.map { p -> Settings(p[stringPreferencesKey("active")] ?: "",p[booleanPreferencesKey("dark")] ?: true,p[booleanPreferencesKey("autoplay")] ?: true,p[intPreferencesKey("buffer")] ?: 15,p[intPreferencesKey("refresh")] ?: 24,p[stringPreferencesKey("pin")] != null,p[stringPreferencesKey("language")] ?: "fr") }
    suspend fun active(id: String) { context.flowStore.edit { it[stringPreferencesKey("active")] = id } }
    suspend fun bool(key: String,value: Boolean) { context.flowStore.edit { it[booleanPreferencesKey(key)] = value } }
    suspend fun number(key: String,value: Int) { context.flowStore.edit { it[intPreferencesKey(key)] = value } }
    suspend fun language(value: String) { context.flowStore.edit { it[stringPreferencesKey("language")] = value } }
    suspend fun sealedValue(name: String): String? {
        val saved=context.flowStore.data.first()[stringPreferencesKey(name)] ?: return null
        val bytes=Base64.decode(saved,Base64.NO_WRAP)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12))) }
        return String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8)
    }
    suspend fun saveSealed(name: String,value: String?) {
        val encoded=value?.let {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key()) }
            Base64.encodeToString(cipher.iv+cipher.doFinal(it.toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)
        }
        context.flowStore.edit { if(encoded==null) it.remove(stringPreferencesKey(name)) else it[stringPreferencesKey(name)]=encoded }
    }
    @Synchronized private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("iptv_flow_aes_v1",null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("iptv_flow_aes_v1",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    suspend fun saveCredentials(id: String,c: Credentials) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key()) }
        val raw = JSONObject().put("user",c.user).put("password",c.password).toString().toByteArray(Charsets.UTF_8)
        val data = Base64.encodeToString(cipher.iv + cipher.doFinal(raw),Base64.NO_WRAP)
        context.flowStore.edit { it[stringPreferencesKey("secret_$id")] = data }
    }
    suspend fun credentials(id: String): Credentials {
        val data = context.flowStore.data.first()[stringPreferencesKey("secret_$id")] ?: error("Identifiants absents. Reconnectez l’abonnement.")
        val bytes = Base64.decode(data,Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12))) }
        val json = JSONObject(String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8))
        return Credentials(json.getString("user"),json.getString("password"))
    }
    suspend fun deleteCredentials(id: String) { context.flowStore.edit { it.remove(stringPreferencesKey("secret_$id")) } }
    private fun hash(pin: String,salt: ByteArray) = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pin.toCharArray(),salt,120_000,256)).encoded
    suspend fun setPin(pin: String) {
        require(pin.matches(Regex("\\d{4,8}"))) { "Le code doit contenir de 4 à 8 chiffres." }
        val salt=ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val encoded=Base64.encodeToString(salt+hash(pin,salt),Base64.NO_WRAP)
        context.flowStore.edit { it[stringPreferencesKey("pin")] = encoded; it.remove(longPreferencesKey("pin_until")); it.remove(intPreferencesKey("pin_failures")) }
    }
    suspend fun checkPin(pin: String): Boolean {
        val data=context.flowStore.data.first()
        if((data[longPreferencesKey("pin_until")] ?: 0) > System.currentTimeMillis()) throw ProviderException("Trop d’essais. Réessayez dans une minute.")
        val saved=data[stringPreferencesKey("pin")] ?: return true
        val bytes=Base64.decode(saved,Base64.NO_WRAP)
        val ok=MessageDigest.isEqual(bytes.copyOfRange(16,bytes.size),hash(pin,bytes.copyOfRange(0,16)))
        context.flowStore.edit {
            val count=if(ok) 0 else (data[intPreferencesKey("pin_failures")] ?: 0)+1
            it[intPreferencesKey("pin_failures")]=count
            if(count >= 5) { it[longPreferencesKey("pin_until")]=System.currentTimeMillis()+60_000; it[intPreferencesKey("pin_failures")]=0 }
        }
        return ok
    }
    suspend fun removePin() { context.flowStore.edit { it.remove(stringPreferencesKey("pin")) } }
}
