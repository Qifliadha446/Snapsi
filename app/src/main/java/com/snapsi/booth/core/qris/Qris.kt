package com.snapsi.booth.core.qris

/** One EMV data object: two-digit id, two-digit length, value. */
data class Tlv(val tag: String, val value: String) {
    fun encode(): String = tag + value.length.toString().padStart(2, '0') + value
}

/** What the booth shows staff after importing a merchant QRIS (F42 Mode A setup). */
data class QrisInfo(
    val merchantName: String,
    val merchantCity: String,
    val isDynamic: Boolean,
    val amount: Long?,
)

sealed interface QrisResult {
    data class Valid(val info: QrisInfo) : QrisResult
    data class Invalid(val reasons: List<String>) : QrisResult
}

/**
 * QRIS (EMV merchant-presented QR, Indonesian profile) parsing, validation and amount embedding (F42, D71, D72).
 */
object Qris {
    const val NATIONAL_ID = "ID.CO.QRIS.WWW"

    /** Parses a flat TLV string; null when the structure is broken (bad length, non-digit header). */
    fun parse(payload: String): List<Tlv>? {
        val out = ArrayList<Tlv>()
        var i = 0
        while (i < payload.length) {
            if (i + 4 > payload.length) return null
            val tag = payload.substring(i, i + 2)
            val lenStr = payload.substring(i + 2, i + 4)
            if (!tag.all(Char::isDigit) || !lenStr.all(Char::isDigit)) return null
            val len = lenStr.toInt()
            if (i + 4 + len > payload.length) return null
            out += Tlv(tag, payload.substring(i + 4, i + 4 + len))
            i += 4 + len
        }
        return out
    }

    /** CRC-16/CCITT-FALSE (poly 0x1021, init 0xFFFF), as used by EMV QR tag 63. */
    fun crc16(data: String): Int {
        var crc = 0xFFFF
        for (b in data.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1
                crc = crc and 0xFFFF
            }
        }
        return crc
    }

    fun crcHex(data: String): String = crc16(data).toString(16).uppercase().padStart(4, '0')

    /** Validates a merchant-presented QRIS (D71). */
    fun validate(raw: String): QrisResult {
        val payload = raw.trim()
        val reasons = mutableListOf<String>()
        val tlvs = parse(payload) ?: return QrisResult.Invalid(listOf("Not a QRIS code (unreadable structure)"))
        val map = tlvs.associate { it.tag to it.value }
        if (tlvs.firstOrNull()?.tag != "00" || map["00"] != "01") reasons += "Missing payload format indicator"
        val crc = tlvs.lastOrNull()
        if (crc?.tag != "63" || crc.value.length != 4) reasons += "Missing checksum"
        else if (!crc.value.equals(crcHex(payload.dropLast(4)), ignoreCase = true)) reasons += "Checksum does not match (damaged or edited code)"
        val hasNational = tlvs.filter { it.tag.toInt() in 26..51 }.any { t ->
            parse(t.value)?.any { it.tag == "00" && it.value.equals(NATIONAL_ID, ignoreCase = true) } == true
        }
        if (!hasNational) reasons += "Not a QRIS merchant code (no $NATIONAL_ID)"
        if (map["53"] != null && map["53"] != "360") reasons += "Currency is not rupiah"
        if (map["58"] != null && !map["58"].equals("ID", true)) reasons += "Country is not Indonesia"
        val name = map["59"].orEmpty().trim()
        if (name.isEmpty()) reasons += "Missing merchant name"
        if (reasons.isNotEmpty()) return QrisResult.Invalid(reasons)
        val amount = map["54"]?.let { a -> a.substringBefore('.').toLongOrNull() }
        return QrisResult.Valid(QrisInfo(name, map["60"].orEmpty().trim(), map["01"] == "12", amount))
    }

    /**
     * Embeds an amount (D72): point of initiation 12 (dynamic), tag 54 = the whole-rupiah amount, CRC recomputed.
     * Tags keep ascending order; tag 54 goes after 53.
     */
    fun withAmount(raw: String, amount: Long): String {
        require(amount > 0)
        val tlvs = parse(raw.trim()) ?: error("Invalid QRIS")
        val kept = tlvs.filter { it.tag != "63" && it.tag != "54" }.map { if (it.tag == "01") Tlv("01", "12") else it }.toMutableList()
        if (kept.none { it.tag == "01" }) kept.add(1.coerceAtMost(kept.size), Tlv("01", "12"))
        val idx = kept.indexOfFirst { it.tag.toInt() > 54 }.let { if (it < 0) kept.size else it }
        kept.add(idx, Tlv("54", amount.toString()))
        val body = kept.joinToString("") { it.encode() } + "6304"
        return body + crcHex(body)
    }

    /** Builds a payload from TLVs and appends a correct CRC (used for tests and samples). */
    fun build(tlvs: List<Tlv>): String {
        val body = tlvs.filter { it.tag != "63" }.joinToString("") { it.encode() } + "6304"
        return body + crcHex(body)
    }
}
