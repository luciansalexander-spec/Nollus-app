package com.example

import com.example.core.privacy.UrlAliasValidator
import com.example.core.security.VaultCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerisaiCoreUnitTest {
  @Test
  fun aliasRejectsOfficialTldAndAcceptsShortAlias() {
    val rejected = UrlAliasValidator.validate("www.google.com", "chatgpt.com")
    assertTrue("chatgpt.com must be rejected per PRD 10.9", rejected is UrlAliasValidator.ValidationResult.Invalid)

    val accepted = UrlAliasValidator.validate("www.google.com", "g.c")
    assertTrue("g.c must be accepted", accepted is UrlAliasValidator.ValidationResult.Valid)

    val dup = UrlAliasValidator.validate("example.org", "g.c", existingAliases = setOf("g.c"))
    assertTrue("Duplicate alias must be rejected", dup is UrlAliasValidator.ValidationResult.Invalid)
  }

  @Test
  fun passwordAndPinHashWorkProperly() {
    val (pwd, entropy) = VaultCrypto.generatePassword(20)
    assertEquals(20, pwd.length)
    assertTrue(entropy > 80.0)

    val salt = VaultCrypto.randomSaltHex()
    val hash = VaultCrypto.hashPin("4829", salt)
    assertTrue(VaultCrypto.verifyPin("4829", salt, hash))
    assertFalse(VaultCrypto.verifyPin("0000", salt, hash))
  }

  @Test
  fun totpProducesSixDigits() {
    val res = VaultCrypto.computeTotp("JBSWY3DPEHPK3PXP", 1_700_000_000_000L)
    assertTrue(res.isSuccess)
    assertEquals(6, res.getOrThrow().code.length)
  }

  @Test
  fun proxyUriParserHandlesEncryptedAndPlainFormats() {
    val httpsParsed = com.example.core.network.ProxyDiscovery.parseProxyUri("https://alice:secret@proxy.example.com:8443#Rumah")
    assertTrue(httpsParsed.isSuccess)
    val p1 = httpsParsed.getOrThrow()
    assertEquals("HTTPS", p1.type)
    assertEquals("proxy.example.com", p1.host)
    assertEquals(8443, p1.port)
    assertEquals("alice", p1.username)
    assertEquals("secret", p1.password)
    assertEquals("Rumah", p1.name)

    val shortParsed = com.example.core.network.ProxyDiscovery.parseProxyUri("10.0.0.5:3128")
    assertTrue(shortParsed.isSuccess)
    assertEquals("HTTPS", shortParsed.getOrThrow().type)
    assertEquals("10.0.0.5", shortParsed.getOrThrow().host)
    assertEquals(3128, shortParsed.getOrThrow().port)

    val badParsed = com.example.core.network.ProxyDiscovery.parseProxyUri("ftp://invalid:21")
    assertTrue(badParsed.isFailure)
  }
}
