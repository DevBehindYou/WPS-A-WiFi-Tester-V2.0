package com.wpsa.tester.wifi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.StringReader

class OuiManufacturerLookupTest {

    private val syntheticTsv = listOf(
        "# Synthetic fixture",
        "001A2B\tExample Corp",
        "001A2B3\tSubBlock Labs",
        "001A2B3C4\tSmallBlock Inc.",
        "00AA00\tPrivate",
        "000000\tShouldBeFilteredZero",
        "02608C\tShouldBeFilteredLaa",
        "01005E\tShouldBeFilteredMulticast",
        "INVALID\tBadHex",
        "0011\tTooShort",
        "\tMissingPrefix"
    ).joinToString("\n")

    private fun fixtureTable(): OuiPrefixTable =
        OuiPrefixTable.parseTsv(BufferedReader(StringReader(syntheticTsv)))

    @Test fun matchesLongestPrefixAndNormalizesCase() {
        val table = fixtureTable()
        assertEquals(ManufacturerLookupResult.Known("Example Corp"), table.lookup("00:1a:2b:99:88:77"))
        assertEquals(ManufacturerLookupResult.Known("SubBlock Labs"), table.lookup("00:1A:2B:3F:00:01"))
        assertEquals(ManufacturerLookupResult.Known("SmallBlock Inc."), table.lookup(" 00:1a:2b:3c:4f:99 "))
    }

    @Test fun returnsUnknownForAbsentPrivateMalformedZeroRedactedAndMulticast() {
        val table = fixtureTable()
        val unknowns = listOf(
            null,
            "",
            "   ",
            "not-a-mac",
            "00:1A:2B",
            "ZZ:11:22:33:44:55",
            "00-1A-2B-33-44-55",
            "00:FE:DC:11:22:33",
            "00:AA:00:12:34:56", // Private
            "00:00:00:00:00:00", // Zeroed / unassigned
            "02:00:00:00:00:00", // Android redaction sentinel
            "01:00:5E:00:00:01", // Multicast
            "FF:FF:FF:FF:FF:FF"  // Broadcast
        )
        unknowns.forEach { addr ->
            assertEquals("Expected Unknown for '$addr'", ManufacturerLookupResult.Unknown, table.lookup(addr))
        }
    }

    @Test fun guardsLocallyAdministeredBitBeforeLookup() {
        val table = fixtureTable()
        assertEquals(ManufacturerLookupResult.LocallyAdministered, table.lookup("02:11:22:33:44:55"))
        assertEquals(ManufacturerLookupResult.LocallyAdministered, table.lookup("06:AA:BB:CC:DD:EE"))
        // Even though the raw TSV fixture contained 02608C, the LAA guard blocks it.
        assertEquals(ManufacturerLookupResult.LocallyAdministered, table.lookup("02:60:8C:AA:BB:CC"))
        assertEquals(ManufacturerLookupResult.LocallyAdministered, table.lookup("da:12:34:56:78:90"))
    }

    @Test fun bundledAssetLoadsCleanlyAndMatchesSanitizationRules() {
        val asset = File("src/main/assets/oui-prefixes.tsv")
        assertTrue("Expected bundled asset at ${asset.absolutePath}", asset.exists())

        var count24 = 0
        var count28 = 0
        var count36 = 0
        asset.bufferedReader(Charsets.UTF_8).use { reader ->
            reader.forEachLine { line ->
                val tab = line.indexOf('\t')
                assertTrue("Expected tab-separated line: $line", tab > 0)
                val prefix = line.substring(0, tab)
                val vendor = line.substring(tab + 1)
                assertFalse("Private leaked: $line", vendor.equals("Private", ignoreCase = true))
                assertTrue("Blank vendor: $line", vendor.isNotBlank())
                assertFalse("Zero prefix leaked: $line", prefix.all { it == '0' })
                val firstOctet = prefix.substring(0, 2).toInt(16)
                assertEquals("Multicast leaked: $line", 0, firstOctet and 0x01)
                assertEquals("LAA leaked: $line", 0, firstOctet and 0x02)
                when (prefix.length) {
                    6 -> count24++
                    7 -> count28++
                    9 -> count36++
                    else -> throw AssertionError("Unexpected prefix length: $line")
                }
            }
        }
        assertTrue("Expected >= 35000 /24 entries, got $count24", count24 >= 35_000)
        assertTrue("Expected >= 5000 /28 entries, got $count28", count28 >= 5_000)
        assertTrue("Expected >= 10000 /36 entries, got $count36", count36 >= 10_000)

        val table = asset.bufferedReader(Charsets.UTF_8).use { OuiPrefixTable.parseTsv(it) }
        assertEquals(ManufacturerLookupResult.Unknown, table.lookup("00:00:00:00:00:00"))
        assertEquals(ManufacturerLookupResult.Unknown, table.lookup("02:00:00:00:00:00"))
        assertEquals(ManufacturerLookupResult.LocallyAdministered, table.lookup("02:60:8C:11:22:33"))

        // Verify LF line endings, metadata SHA-256 parity, and packaged license/notice files.
        val assetBytes = asset.readBytes()
        assertFalse("oui-prefixes.tsv must use LF line endings", assetBytes.contains('\r'.code.toByte()))
        val metadataFile = File("src/main/assets/oui-metadata.json")
        assertTrue("Expected oui-metadata.json", metadataFile.exists())
        val metadataBytes = metadataFile.readBytes()
        assertFalse("oui-metadata.json must use LF line endings", metadataBytes.contains('\r'.code.toByte()))
        val metadataText = metadataBytes.toString(Charsets.UTF_8)
        val expectedSha = Regex("\"outputSha256\"\\s*:\\s*\"([0-9a-f]{64})\"")
            .find(metadataText)?.groupValues?.get(1)
            ?: throw AssertionError("outputSha256 missing from oui-metadata.json")
        val actualSha = java.security.MessageDigest.getInstance("SHA-256")
            .digest(assetBytes)
            .joinToString("") { "%02x".format(it) }
        assertEquals("oui-prefixes.tsv SHA-256 must match oui-metadata.json", expectedSha, actualSha)
        assertTrue(metadataText.contains("uncompressed manuf bytes"))

        listOf("oui-NOTICE.txt", "oui-GPL-2.0.txt", "oui-GPL-3.0.txt").forEach { name ->
            val file = File("src/main/assets/$name")
            assertTrue("Expected packaged notice/license $name", file.exists() && file.length() > 500)
            assertFalse("$name must use LF line endings", file.readBytes().contains('\r'.code.toByte()))
        }
    }
}
