package com.fintrack.app.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ParsedReceipt(
    val amount: Long? = null,
    val date: String? = null,
    val category: String? = null,
    val wallet: Wallet? = null,
    val description: String? = null
)

object ReceiptParser {

    private val totalKeywords = listOf(
        "grand total",
        "total bayar",
        "total belanja",
        "jumlah tagihan",
        "total tagihan",
        "total pembayaran",
        "nominal",
        "harga jual",
        "total",
        "jumlah",
        "bayar"
    )

    private val excludedAmountLineKeywords = listOf(
        "tunai",
        "cash",
        "kembali",
        "kembalian",
        "change",
        "diskon",
        "hemat",
        "voucher",
        "telp",
        "hp",
        "no.",
        "nota",
        "npwp",
        "tanggal",
        "tgl"
    )

    // Matches Rupiah amounts like "Rp 48.500", "42.000,00", "275,000", "150000"
    private val currencyRegex = Regex(
        """(?:rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{2})?|\d{4,10})(?!\d)""",
        RegexOption.IGNORE_CASE
    )

    private val isoDateRegex = Regex("""\b(20\d{2})[-/](0[1-9]|1[0-2])[-/](0[1-9]|[12]\d|3[01])\b""")
    private val dmyDateRegex = Regex("""\b(0?[1-9]|[12]\d|3[01])[-/](0?[1-9]|1[0-2])[-/](20\d{2})\b""")
    private val textMonthDateRegex = Regex(
        """\b(0?[1-9]|[12]\d|3[01])\s+(jan|feb|mar|apr|mei|may|jun|jul|agu|aug|sep|okt|oct|nov|des|dec)[a-z]*\s+(20\d{2})\b""",
        RegexOption.IGNORE_CASE
    )

    private val monthMap = mapOf(
        "jan" to 1,
        "feb" to 2,
        "mar" to 3,
        "apr" to 4,
        "mei" to 5,
        "may" to 5,
        "jun" to 6,
        "jul" to 7,
        "agu" to 8,
        "aug" to 8,
        "sep" to 9,
        "okt" to 10,
        "oct" to 10,
        "nov" to 11,
        "des" to 12,
        "dec" to 12
    )

    fun parse(rawText: String): ParsedReceipt {
        val lines = rawText
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) return ParsedReceipt()

        val fullLower = lines.joinToString("\n").lowercase()

        return ParsedReceipt(
            amount = extractAmount(lines),
            date = extractDate(fullLower),
            category = inferCategory(fullLower),
            wallet = inferWallet(fullLower),
            description = extractMerchantDescription(lines)
        )
    }

    private fun extractAmount(lines: List<String>): Long? {
        // 1. Check lines containing total keywords (including next line if keyword line has no digits)
        for (i in lines.indices) {
            val lower = lines[i].lowercase()
            if (excludedAmountLineKeywords.any { lower.startsWith(it) }) continue
            if (totalKeywords.any { lower.contains(it) }) {
                val sameLineAmounts = parseAmountsFromLine(lines[i])
                if (sameLineAmounts.isNotEmpty()) {
                    return sameLineAmounts.last()
                }
                if (i + 1 < lines.size) {
                    val nextLineAmounts = parseAmountsFromLine(lines[i + 1])
                    if (nextLineAmounts.isNotEmpty()) {
                        return nextLineAmounts.last()
                    }
                }
            }
        }

        // 2. Fallback: pick largest reasonable Rupiah value from non-excluded lines
        val candidates = mutableListOf<Long>()
        for (line in lines) {
            val lower = line.lowercase()
            if (excludedAmountLineKeywords.any { lower.contains(it) }) continue
            if (isoDateRegex.containsMatchIn(line) || dmyDateRegex.containsMatchIn(line)) continue
            candidates.addAll(parseAmountsFromLine(line))
        }
        return candidates.maxOrNull()
    }

    private fun parseAmountsFromLine(line: String): List<Long> {
        val results = mutableListOf<Long>()
        for (match in currencyRegex.findAll(line)) {
            val rawNum = match.groupValues[1]
            // Strip trailing ",00" or ".00" cents if preceded by thousands separator
            val withoutCents = when {
                rawNum.length > 3 && (rawNum.endsWith(",00") || rawNum.endsWith(".00")) &&
                    rawNum.dropLast(3).any { it == '.' || it == ',' } -> rawNum.dropLast(3)
                else -> rawNum
            }
            val digitsOnly = withoutCents.filter { it.isDigit() }
            val value = digitsOnly.toLongOrNull() ?: continue
            // Filter out unrealistic receipt amounts (< Rp 500 or > Rp 500.000.000)
            if (value in 500L..500_000_000L) {
                results.add(value)
            }
        }
        return results
    }

    private fun extractDate(text: String): String? {
        isoDateRegex.find(text)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            toIsoDateOrNull(y, mo, d)?.let { return it }
        }
        dmyDateRegex.find(text)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val y = m.groupValues[3].toInt()
            toIsoDateOrNull(y, mo, d)?.let { return it }
        }
        textMonthDateRegex.find(text)?.let { m ->
            val d = m.groupValues[1].toInt()
            val moKey = m.groupValues[2].take(3).lowercase()
            val mo = monthMap[moKey] ?: return@let
            val y = m.groupValues[3].toInt()
            toIsoDateOrNull(y, mo, d)?.let { return it }
        }
        return null
    }

    private fun toIsoDateOrNull(year: Int, month: Int, day: Int): String? =
        runCatching {
            LocalDate.of(year, month, day).format(DateTimeFormatter.ISO_LOCAL_DATE)
        }.getOrNull()

    private fun inferWallet(lowerText: String): Wallet? {
        val digitalKeywords = listOf(
            "qris", "gopay", "ovo", "dana", "shopeepay", "linkaja",
            "transfer", "bca", "mandiri", "bri", "bni", "bsi", "jago",
            "seabank", "debit", "kredit", "e-wallet", "m-banking"
        )
        val cashKeywords = listOf("tunai", "cash")
        return when {
            digitalKeywords.any { lowerText.contains(it) } -> Wallet.DIGITAL
            cashKeywords.any { lowerText.contains(it) } -> Wallet.CASH
            else -> null
        }
    }

    private fun inferCategory(lowerText: String): String? {
        val rules: List<Pair<String, List<String>>> = listOf(
            "Kesehatan" to listOf("apotek", "kimia farma", "k24", "century", "klinik", "rumah sakit", "rs ", "obat", "vitamin", "dokter"),
            "Transportasi" to listOf("spbu", "pertamina", "shell", "pertamax", "pertalite", "parkir", "gojek", "goride", "gocar", "grab", "tol ", "krl", "mrt", "transjakarta", "bensin"),
            "Utilitas" to listOf("pln", "listrik", "token", "pdam", "air ", "indihome", "biznet", "wifi", "internet", "pulsa", "paket data", "telkomsel", "xl "),
            "Belanja" to listOf("indomaret", "alfamart", "alfamidi", "superindo", "hypermart", "transmart", "tokopedia", "shopee", "lazada", "tiktok shop", "minimarket", "supermarket", "mart"),
            "Makanan" to listOf("kopi", "coffee", "cafe", "resto", "restoran", "warung", "makan", "ayam", "nasi", "mie", "bakso", "gofood", "grabfood", "shopeefood", "bakery", "roti", "tea", "boba"),
            "Hiburan" to listOf("cgv", "xxi", "cinepolis", "bioskop", "netflix", "spotify", "steam", "game", "tiket")
        )
        for ((category, keywords) in rules) {
            if (keywords.any { lowerText.contains(it) }) {
                return category
            }
        }
        return null
    }

    private fun extractMerchantDescription(lines: List<String>): String? {
        val ignoredHeaders = listOf(
            "bukti transaksi",
            "transaksi berhasil",
            "pembayaran berhasil",
            "struk",
            "receipt",
            "welcome",
            "selamat datang"
        )
        for (line in lines.take(4)) {
            val cleaned = line.replace(Regex("""[-=*_]{3,}"""), "").trim()
            if (cleaned.length < 3) continue
            val lower = cleaned.lowercase()
            if (ignoredHeaders.any { lower.contains(it) }) continue
            if (isoDateRegex.containsMatchIn(cleaned) || dmyDateRegex.containsMatchIn(cleaned)) continue
            if (cleaned.count { it.isLetter() } >= 3) {
                return cleaned.take(60)
            }
        }
        return lines.firstOrNull()?.take(60)
    }
}
