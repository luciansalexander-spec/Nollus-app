package com.example.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.log2

/**
 * Real Android Keystore AES-256-GCM vault sealing + offline security utilities (hash, encoder, JWT, TOTP, password gen).
 */
object VaultCrypto {
  private const val KEY_ALIAS = "perisai_vault_master_key"
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val CIPHER_TRANSFORM = "AES/GCM/NoPadding"
  private const val GCM_TAG_BITS = 128

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = ks.getKey(KEY_ALIAS, null)
    if (existing is SecretKey) return existing
    val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    kg.init(
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    )
    return kg.generateKey()
  }

  fun seal(plaintext: String): String {
    if (plaintext.isEmpty()) return ""
    val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
    val combined = ByteArray(1 + iv.size + ct.size)
    combined[0] = iv.size.toByte()
    System.arraycopy(iv, 0, combined, 1, iv.size)
    System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
    return "v1:" + Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  fun open(sealedBlob: String): Result<String> = runCatching {
    if (sealedBlob.isEmpty()) return@runCatching ""
    require(sealedBlob.startsWith("v1:")) { "Format blob tidak dikenali" }
    val raw = Base64.decode(sealedBlob.removePrefix("v1:"), Base64.NO_WRAP)
    val ivLen = raw[0].toInt() and 0xFF
    val iv = raw.copyOfRange(1, 1 + ivLen)
    val ct = raw.copyOfRange(1 + ivLen, raw.size)
    val cipher = Cipher.getInstance(CIPHER_TRANSFORM)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
    String(cipher.doFinal(ct), StandardCharsets.UTF_8)
  }

  fun hashPin(pin: String, saltHex: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    var bytes = ("$saltHex:$pin:perisai-pin-v1").toByteArray(StandardCharsets.UTF_8)
    repeat(10000) {
      md.reset()
      bytes = md.digest(bytes)
    }
    return bytes.toHex()
  }

  fun verifyPin(pin: String, saltHex: String, expectedHash: String): Boolean {
    val actual = hashPin(pin, saltHex).toByteArray(StandardCharsets.UTF_8)
    val expected = expectedHash.toByteArray(StandardCharsets.UTF_8)
    return MessageDigest.isEqual(actual, expected)
  }

  fun randomSaltHex(): String {
    val b = ByteArray(16)
    SecureRandom().nextBytes(b)
    return b.toHex()
  }

  fun digest(input: String, algorithm: String): String {
    val md = MessageDigest.getInstance(algorithm)
    return md.digest(input.toByteArray(StandardCharsets.UTF_8)).toHex()
  }

  fun digestBytes(bytes: ByteArray, algorithm: String = "SHA-256"): String =
    MessageDigest.getInstance(algorithm).digest(bytes).toHex()

  fun base64Encode(input: String): String =
    Base64.encodeToString(input.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)

  fun base64Decode(input: String): Result<String> = runCatching {
    String(Base64.decode(input.trim(), Base64.DEFAULT), StandardCharsets.UTF_8)
  }

  fun hexEncode(input: String): String = input.toByteArray(StandardCharsets.UTF_8).toHex()

  fun hexDecode(hex: String): Result<String> = runCatching {
    val clean = hex.replace("\\s".toRegex(), "").replace(":", "")
    require(clean.length % 2 == 0) { "Panjang hex harus genap" }
    val out = ByteArray(clean.length / 2) { i ->
      clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
    String(out, StandardCharsets.UTF_8)
  }

  fun decodeJwt(token: String): Result<JwtDecoded> = runCatching {
    val parts = token.trim().split(".")
    require(parts.size >= 2) { "JWT harus memiliki minimal 2 bagian dipisahkan titik" }
    val headerJson = decodeBase64Url(parts[0])
    val payloadJson = decodeBase64Url(parts[1])
    val headerObj = JSONObject(headerJson)
    val payloadObj = JSONObject(payloadJson)
    val alg = headerObj.optString("alg", "tidak diketahui")
    val warnings = mutableListOf<String>()
    if (alg.equals("none", ignoreCase = true)) warnings += "Peringatan kritis: alg='none' tidak aman!"
    if (alg.startsWith("HS", ignoreCase = true)) warnings += "Algoritma simetris ($alg): pastikan secret kuat."
    val exp = payloadObj.optLong("exp", 0L)
    if (exp > 0 && exp * 1000L < System.currentTimeMillis()) {
      warnings += "Token sudah kedaluwarsa (exp)."
    }
    JwtDecoded(
      headerPretty = headerObj.toString(2),
      payloadPretty = payloadObj.toString(2),
      signature = parts.getOrNull(2).orEmpty(),
      algorithm = alg,
      warnings = warnings,
    )
  }

  private fun decodeBase64Url(part: String): String {
    val padded = part + "=".repeat((4 - part.length % 4) % 4)
    val bytes = Base64.decode(padded, Base64.URL_SAFE or Base64.NO_WRAP)
    return String(bytes, StandardCharsets.UTF_8)
  }

  fun generatePassword(
    length: Int = 18,
    upper: Boolean = true,
    lower: Boolean = true,
    digits: Boolean = true,
    symbols: Boolean = true,
  ): Pair<String, Double> {
    val pool = buildString {
      if (lower) append("abcdefghijkmnopqrstuvwxyz")
      if (upper) append("ABCDEFGHJKLMNPQRSTUVWXYZ")
      if (digits) append("23456789")
      if (symbols) append("!@#\$%^&*()-_=+[]{}?")
    }.ifEmpty { "abcdefghijkmnopqrstuvwxyz23456789" }
    val rng = SecureRandom()
    val pwd = buildString(length) {
      repeat(length) { append(pool[rng.nextInt(pool.length)]) }
    }
    val entropy = length * log2(pool.length.toDouble())
    return pwd to entropy
  }

  private val diceWords = listOf(
    "perisai", "kunci", "batu", "langit", "hutan", "ombak", "bintang", "sandi",
    "awan", "sinar", "angin", "sungai", "gunung", "daun", "pohon", "cahaya",
    "gerbang", "menara", "benteng", "kompas", "jejak", "bayang", "kilat", "kabut",
    "karat", "besi", "perak", "emas", "inti", "akar", "jalur", "titik",
    "nadi", "lampu", "jendela", "cermin", "layar", "peta", "ruang", "waktu",
    "senja", "fajar", "malam", "rimba", "danau", "lembah", "karang", "pasir",
  )

  fun generatePassphrase(words: Int = 5, separator: String = "-"): Pair<String, Double> {
    val rng = SecureRandom()
    val phrase = (1..words).joinToString(separator) { diceWords[rng.nextInt(diceWords.size)] }
    val entropy = words * log2(diceWords.size.toDouble())
    return phrase to entropy
  }

  /**
   * Real RFC 6238 TOTP generator (6 digits, 30s period, HMAC-SHA1).
   */
  fun computeTotp(base32Secret: String, timeMillis: Long = System.currentTimeMillis()): Result<TotpResult> = runCatching {
    val clean = base32Secret.uppercase().replace("\\s".toRegex(), "").replace("=", "")
    require(clean.isNotEmpty()) { "Secret Base32 kosong" }
    val keyBytes = base32Decode(clean)
    val period = 30L
    val counter = (timeMillis / 1000L) / period
    val remaining = (period - ((timeMillis / 1000L) % period)).toInt()
    val data = ByteArray(8)
    var c = counter
    for (i in 7 downTo 0) {
      data[i] = (c and 0xFF).toByte()
      c = c ushr 8
    }
    val mac = Mac.getInstance("HmacSHA1")
    mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
    val hash = mac.doFinal(data)
    val offset = hash[hash.size - 1].toInt() and 0x0F
    val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
      ((hash[offset + 1].toInt() and 0xFF) shl 16) or
      ((hash[offset + 2].toInt() and 0xFF) shl 8) or
      (hash[offset + 3].toInt() and 0xFF)
    val otp = (binary % 1_000_000).toString().padStart(6, '0')
    TotpResult(otp, remaining)
  }

  private fun base32Decode(input: String): ByteArray {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    var buffer = 0
    var bitsLeft = 0
    val out = ArrayList<Byte>(input.length * 5 / 8)
    for (ch in input) {
      val value = alphabet.indexOf(ch)
      require(value >= 0) { "Karakter Base32 tidak valid: '$ch'" }
      buffer = (buffer shl 5) or value
      bitsLeft += 5
      if (bitsLeft >= 8) {
        out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
        bitsLeft -= 8
      }
    }
    return out.toByteArray()
  }

  private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

data class JwtDecoded(
  val headerPretty: String,
  val payloadPretty: String,
  val signature: String,
  val algorithm: String,
  val warnings: List<String>,
)

data class TotpResult(
  val code: String,
  val remainingSeconds: Int,
)
