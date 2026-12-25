package com.wpsa.tester.wifi

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val OUI_ASSET_NAME = "oui-prefixes.tsv"
private const val REDACTED_BSSID = "02:00:00:00:00:00"
private const val ZERO_BSSID = "00:00:00:00:00:00"
private val MAC_REGEX = Regex("^[0-9a-fA-F]{2}(:[0-9a-fA-F]{2}){5}$")
private val HEX_REGEX = Regex("^[0-9A-F]+$")

sealed interface ManufacturerLookupResult {
    data class Known(val name: String) : ManufacturerLookupResult
    data object LocallyAdministered : ManufacturerLookupResult
    data object Unknown : ManufacturerLookupResult
}

internal class OuiPrefixTable(
    private val prefixes24: Map<String, String>,
    private val prefixes28: Map<String, String>,
    private val prefixes36: Map<String, String>
) {
    fun lookup(rawBssid: String?): ManufacturerLookupResult {
        val trimmed = rawBssid?.trim() ?: return ManufacturerLookupResult.Unknown
        if (!MAC_REGEX.matches(trimmed)) return ManufacturerLookupResult.Unknown
        val normalized = trimmed.lowercase(Locale.ROOT)
        if (normalized == ZERO_BSSID || normalized == REDACTED_BSSID) {
            return ManufacturerLookupResult.Unknown
        }
        val firstOctet = normalized.substring(0, 2).toInt(16)
        // Reject multicast/broadcast addresses before lookup.
        if (firstOctet and 0x01 != 0) return ManufacturerLookupResult.Unknown
        // Check locally administered bit before lookup so randomized/virtual BSSIDs
        // never misattribute to legacy pre-1990 or CID assignments.
        if (firstOctet and 0x02 != 0) return ManufacturerLookupResult.LocallyAdministered

        val hex = normalized.replace(":", "").uppercase(Locale.ROOT)
        val match = prefixes36[hex.substring(0, 9)]
            ?: prefixes28[hex.substring(0, 7)]
            ?: prefixes24[hex.substring(0, 6)]
            ?: return ManufacturerLookupResult.Unknown

        val cleaned = match.trim()
        if (cleaned.isEmpty() || cleaned.equals("Private", ignoreCase = true)) {
            return ManufacturerLookupResult.Unknown
        }
        return ManufacturerLookupResult.Known(cleaned)
    }

    companion object {
        val EMPTY = OuiPrefixTable(emptyMap(), emptyMap(), emptyMap())

        fun parseTsv(reader: BufferedReader): OuiPrefixTable {
            val map24 = HashMap<String, String>(42_000)
            val map28 = HashMap<String, String>(8_000)
            val map36 = HashMap<String, String>(13_000)

            reader.forEachLine { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachLine
                val tab = rawLine.indexOf('\t')
                if (tab <= 0) return@forEachLine
                val prefix = rawLine.substring(0, tab).trim().uppercase(Locale.ROOT)
                val name = rawLine.substring(tab + 1).trim()
                if (name.isEmpty() || name.equals("Private", ignoreCase = true)) return@forEachLine
                if (!HEX_REGEX.matches(prefix)) return@forEachLine
                if (prefix.length != 6 && prefix.length != 7 && prefix.length != 9) return@forEachLine
                if (prefix.all { it == '0' }) return@forEachLine
                val firstOctet = prefix.substring(0, 2).toInt(16)
                if (firstOctet and 0x01 != 0 || firstOctet and 0x02 != 0) return@forEachLine

                when (prefix.length) {
                    6 -> map24[prefix] = name
                    7 -> map28[prefix] = name
                    9 -> map36[prefix] = name
                }
            }
            return OuiPrefixTable(map24, map28, map36)
        }
    }
}

@Singleton
class OuiManufacturerLookup @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val table: OuiPrefixTable by lazy { loadTable() }

    private fun loadTable(): OuiPrefixTable = try {
        context.assets.open(OUI_ASSET_NAME).use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                OuiPrefixTable.parseTsv(reader)
            }
        }
    } catch (_: IOException) {
        OuiPrefixTable.EMPTY
    }

    suspend fun lookup(bssid: String?): ManufacturerLookupResult = withContext(Dispatchers.IO) {
        table.lookup(bssid)
    }
}
