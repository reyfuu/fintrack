package com.fintrack.app.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ParsedReceipt(
    val type: TransactionType? = null,
    val amount: Long? = null,
    val date: String? = null,
    val category: String? = null,
    val wallet: Wallet? = null,
    val description: String? = null
)

object ReceiptParser {

    // Ordered from most specific final-total keywords to general ones
    private val primaryTotalKeywords = listOf(
        "grand total",
        "total akhir",
        "total bayar",
        "total dibayar",
        "harus dibayar",
        "total tagihan",
        "jumlah tagihan",
        "total belanja",
        "total pembayaran",
        "total harga",
        "total transaksi",
        "total nota",
        "biaya parkir",
        "tarif",
        "arif :",
        "arif:",
        "netto",
        "total item",
        "total",
        "tagihan",
        "nominal",
        "jumlah",
        "jml"
    )

    private val excludedAmountLineKeywords = listOf(
        "sub total",
        "subtotal",
        "sub-total",
        "harga jual",
        "anda hemat",
        "tunai",
        "cash",
        "kembali",
        "kembalian",
        "change",
        "diskon",
        "potongan",
        "hemat",
        "voucher",
        "ppn",
        "pajak",
        "tax",
        "pb1",
        "dpp",
        "service charge",
        "biaya layanan",
        "telp",
        "telepon",
        "wa ",
        "wa:",
        "sms",
        "kritik",
        "saran",
        "hp",
        "no.",
        "nomor",
        "no nota",
        "no. nota",
        "npwp",
        "tanggal",
        "tgl",
        "kasir",
        "member",
        "poin",
        "expired",
        "tiket",
        "iket",
        "nopol",
        "opol",
        "masuk",
        "asuk",
        "durasi",
        "urasi",
        "login"
    )

    // Matches formatted Rupiah ("3,000", "17,000", "48.500", "42.000,00", "31.000,-")
    // or plain numbers ("50000") not glued to letters/hyphens.
    private val currencyTokenRegex = Regex(
        """(?<![A-Za-z0-9_.-])(rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{2}|,-|-)?|\d{3,10})(,-)?(?![A-Za-z0-9_])""",
        RegexOption.IGNORE_CASE
    )

    private val isoDateRegex = Regex("""\b(20\d{2})[-/.](0[1-9]|1[0-2])[-/.](0[1-9]|[12]\d|3[01])\b""")
    private val dmyDateRegex = Regex("""\b(0?[1-9]|[12]\d|3[01])[-/.](0?[1-9]|1[0-2])[-/.](20\d{2}|\d{2})\b""")
    private val textMonthDateRegex = Regex(
        """\b(0?[1-9]|[12]\d|3[01])[-\s]+(jan|feb|mar|apr|mei|may|jun|jul|agu|aug|sep|okt|oct|nov|des|dec)[a-z]*[-\s]+(20\d{2})\b""",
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
            .map { normalizeOcrLine(it) }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) return ParsedReceipt()

        val fullLower = lines.joinToString("\n").lowercase()
        val (inferredType, inferredCategory) = inferTypeAndCategory(lines, fullLower)

        return ParsedReceipt(
            type = inferredType,
            amount = extractAmount(lines),
            date = extractDate(lines),
            category = inferredCategory,
            wallet = inferWallet(fullLower),
            description = extractMerchantDescription(lines)
        )
    }

    /**
     * Fixes common OCR quirks on receipts:
     * - "31. 000" or "31 ,000" -> "31.000"
     * - "45.OOO" or "45.00O" -> "45.000"
     */
    private fun normalizeOcrLine(line: String): String =
        line.trim()
            .replace(Regex("""(\d)\s*([.,])\s*(\d{3})"""), "$1$2$3")
            .replace(Regex("""(\d[.,])[oO]{3}"""), "${'$'}1000")
            .replace(Regex("""(\d[.,]\d)[oO]{2}"""), "${'$'}100")
            .replace(Regex("""(\d[.,]\d{2})[oO]"""), "${'$'}10")

    private fun extractAmount(lines: List<String>): Long? {
        // 1. Scan from bottom to top for lines matching final total keywords
        //    that have a valid amount on the SAME line (or next line if not a separate label block)
        for (i in lines.indices.reversed()) {
            val lower = lines[i].lowercase()
            if (isExcludedAmountLine(lower)) continue
            if (matchesTotalKeyword(lower)) {
                // Lines that only indicate item count (e.g. "Total Item : 5") must only be used
                // if they contain a valid currency amount >= 500 (like Alfamart "Total Item 2 17,000")
                if ((lower.contains("total item") || lower.contains("total qty") || lower.contains("item :"))
                    && !lower.contains("total bayar") && !lower.contains("total belanja")
                ) {
                    val amounts = parseAmountsFromLine(lines[i], hasKeywordOnLine = true)
                    if (amounts.isNotEmpty()) return amounts.last()
                    continue
                }
                val sameLineAmounts = parseAmountsFromLine(lines[i], hasKeywordOnLine = true)
                if (sameLineAmounts.isNotEmpty()) {
                    return sameLineAmounts.last()
                }
            }
        }

        // 2. Cash-Transaction Equation Solver (Total + Kembalian == Tunai):
        //    Handles split-column receipts (e.g. Alfamart/Indomaret where "Total Item", "Tunai",
        //    "Kembalian" are in a left block and "17,000", "50,000", "33,000" are in a right block).
        solveCashEquationTotal(lines)?.let { return it }

        // 3. Check if the line immediately following a total keyword has the amount
        for (i in lines.indices.reversed()) {
            val lower = lines[i].lowercase()
            if (isExcludedAmountLine(lower)) continue
            // Do NOT use "total item" or "total qty" lines as pointing labels for next line's amount
            if (lower.contains("total item") || lower.contains("total qty") || lower.contains("item :")) continue
            if (matchesTotalKeyword(lower)) {
                if (i + 1 < lines.size && !isExcludedAmountLine(lines[i + 1].lowercase())) {
                    val nextLineAmounts = parseAmountsFromLine(lines[i + 1], hasKeywordOnLine = true)
                    if (nextLineAmounts.isNotEmpty()) {
                        return nextLineAmounts.last()
                    }
                }
            }
        }

        // 4. Fallback: check if there's a "Sub Total" line if no Grand Total existed
        for (i in lines.indices.reversed()) {
            val lower = lines[i].lowercase()
            if (lower.contains("sub total") || lower.contains("subtotal")) {
                val amounts = parseAmountsFromLine(lines[i], hasKeywordOnLine = true)
                if (amounts.isNotEmpty()) return amounts.last()
            }
        }

        // 5. Fallback: pick largest valid Rupiah value from non-excluded lines
        val candidates = mutableListOf<Long>()
        for (line in lines) {
            val lower = line.lowercase()
            if (isExcludedAmountLine(lower)) continue
            if (isoDateRegex.containsMatchIn(line) || dmyDateRegex.containsMatchIn(line)) continue
            candidates.addAll(parseAmountsFromLine(line, hasKeywordOnLine = false))
        }
        return candidates.maxOrNull()
    }

    /**
     * Looks for 3 consecutive non-excluded currency amounts (total, cash, change)
     * satisfying `total + change == cash` (e.g. 17,000 + 33,000 == 50,000).
     * Searches from bottom upwards to avoid accidental item sums matching earlier in multi-item receipts.
     */
    private fun solveCashEquationTotal(lines: List<String>): Long? {
        val hasCashWords = lines.any {
            val l = it.lowercase()
            l.contains("tunai") || l.contains("kembali") || l.contains("kembalian") ||
                l.contains("cash") || l.contains("change") || l.contains("bayar")
        }
        if (!hasCashWords) return null

        val lineAmounts = lines.mapNotNull { line ->
            val lower = line.lowercase()
            if (lower.contains("ppn") || lower.contains("dpp") || lower.contains("npwp") ||
                lower.contains("telp") || lower.contains("sms") || lower.contains("wa:") ||
                lower.contains("wa ") || lower.contains("tgl") || lower.contains("tanggal")
            ) {
                null
            } else {
                parseAmountsFromLine(line, hasKeywordOnLine = false).lastOrNull()
            }
        }
        for (i in (lineAmounts.size - 3) downTo 0) {
            val totalCandidate = lineAmounts[i]
            val cashCandidate = lineAmounts[i + 1]
            val changeCandidate = lineAmounts[i + 2]
            if (totalCandidate > 0L &&
                changeCandidate >= 0L &&
                cashCandidate >= totalCandidate &&
                totalCandidate + changeCandidate == cashCandidate
            ) {
                return totalCandidate
            }
        }
        return null
    }

    private fun matchesTotalKeyword(lower: String): Boolean =
        primaryTotalKeywords.any { lower.contains(it) }

    private fun isExcludedAmountLine(lower: String): Boolean {
        // Exclude lines with explicit cash tendered / change keywords
        val cashOrChangeWords = listOf(
            "tunai", "cash", "kembali", "kembalian", "change",
            "uang bayar", "uang diterima", "diterima", "jml bayar", "sisa bayar"
        )
        if (cashOrChangeWords.any { lower.contains(it) }) return true

        // Standalone "bayar" or "dibayar" (without "total" or "harus") indicates tendered cash!
        if ((lower.contains("bayar") || lower.contains("dibayar")) &&
            !lower.contains("total") && !lower.contains("harus")
        ) {
            return true
        }

        // Grand total exceptions that might contain excluded words (e.g. "total belanja", "total tagihan", "total bayar", "total transaksi", "total akhir", "harus dibayar")
        if (lower.contains("total bayar") || lower.contains("harus dibayar") ||
            lower.contains("total dibayar") || lower.contains("total pembayaran") ||
            lower.contains("grand total") || lower.contains("total belanja") ||
            lower.contains("total tagihan") || lower.contains("jumlah tagihan") ||
            lower.contains("total harga") || lower.contains("total transaksi") ||
            lower.contains("total akhir") || lower.contains("total nota")
        ) {
            return false
        }

        return excludedAmountLineKeywords.any { lower.contains(it) }
    }

    private fun parseAmountsFromLine(line: String, hasKeywordOnLine: Boolean): List<Long> {
        val results = mutableListOf<Long>()
        for (match in currencyTokenRegex.findAll(line)) {
            val hasRpPrefix = match.groupValues[1].isNotBlank()
            val rawNum = match.groupValues[2]
                .removeSuffix(",-")
                .removeSuffix("-")
            val hasDashSuffix = match.groupValues[3].isNotBlank() || match.groupValues[2].endsWith(",-")
            val hasThousandsSeparator = rawNum.contains('.') || rawNum.contains(',')

            // Strip trailing ",00" or ".00" cents if preceded by thousands separator
            val withoutCents = when {
                rawNum.length > 3 && (rawNum.endsWith(",00") || rawNum.endsWith(".00")) &&
                    rawNum.dropLast(3).any { it == '.' || it == ',' } -> rawNum.dropLast(3)
                else -> rawNum
            }
            val digitsOnly = withoutCents.filter { it.isDigit() }
            val value = digitsOnly.toLongOrNull() ?: continue

            if (value !in 500L..500_000_000L) continue

            // Unformatted plain integers (no '.', ',', 'Rp', or ',-') must be round Rupiah
            // multiples of 100 (or on an explicit keyword line) so random codes/IDs/years like
            // 1500959, 3874, 2123, 2026 are rejected.
            val isFormattedCurrency = hasThousandsSeparator || hasRpPrefix || hasDashSuffix
            if (!isFormattedCurrency && !hasKeywordOnLine && value % 100L != 0L) {
                continue
            }
            // Reject bare 4-digit years (2020..2035) when unformatted
            if (!isFormattedCurrency && value in 2020L..2035L) {
                continue
            }

            results.add(value)
        }
        return results
    }

    private fun extractDate(lines: List<String>): String? {
        val nonExpiredLines = lines.filterIndexed { idx, line ->
            val l = line.lowercase()
            val prev = if (idx > 0) lines[idx - 1].lowercase() else ""
            val isExpiredLine = l.contains("expired") || l.contains("exp ") || l.contains("exp:") || l.contains("berlaku")
            val followsExpiredPrompt = prev.contains("expired") || prev.contains("berlaku")
            !isExpiredLine && !followsExpiredPrompt
        }
        val dateKeywordLines = nonExpiredLines.filter { line ->
            val l = line.lowercase()
            l.contains("tgl") || l.contains("tg1") || l.contains("tanggal") || l.contains("masuk") ||
                l.contains("asuk") || l.contains("date") || l.contains("waktu")
        }

        val maxPlausibleYear = LocalDate.now().year + 1
        for (candidateGroup in listOf(dateKeywordLines, nonExpiredLines)) {
            for (line in candidateGroup) {
                val parsed = parseDateFromLine(line) ?: continue
                val year = parsed.take(4).toIntOrNull() ?: continue
                if (year <= maxPlausibleYear) return parsed
            }
        }
        for (candidateGroup in listOf(dateKeywordLines, nonExpiredLines, lines)) {
            for (line in candidateGroup) {
                parseDateFromLine(line)?.let { return it }
            }
        }
        return null
    }

    private fun parseDateFromLine(line: String): String? {
        val lower = line.lowercase()
        isoDateRegex.find(lower)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            toIsoDateOrNull(y, mo, d)?.let { return it }
        }
        dmyDateRegex.find(lower)?.let { m ->
            val first = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val rawThird = m.groupValues[3].toInt()
            val maxShortYear = (LocalDate.now().year % 100) + 1
            if (rawThird < 100 && rawThird > maxShortYear && rawThird <= 31 && first in 20..maxShortYear) {
                // Handle YY-MM-DD (e.g. "26-11-28" -> 2026-11-28 instead of 2028-11-26)
                toIsoDateOrNull(2000 + first, mo, rawThird)?.let { return it }
            }
            val y = if (rawThird < 100) {
                if (rawThird < 70) 2000 + rawThird else 1900 + rawThird
            } else {
                rawThird
            }
            toIsoDateOrNull(y, mo, first)?.let { return it }
        }
        textMonthDateRegex.find(lower)?.let { m ->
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
            "seabank", "debit", "kredit", "e-wallet", "m-banking", "va ", "virtual account"
        )
        val cashKeywords = listOf("tunai", "cash", "kontan", "kembali", "kembalian")
        return when {
            digitalKeywords.any { lowerText.contains(it) } -> Wallet.DIGITAL
            cashKeywords.any { lowerText.contains(it) } -> Wallet.CASH
            else -> null
        }
    }

    private fun inferTypeAndCategory(
        lines: List<String>,
        lowerText: String
    ): Pair<TransactionType, String> {
        // 0. Food delivery & popular food chain checks FIRST (so "ShopeePay" or "GoPay" never overrides Makanan)
        val foodDeliveryKeywords = listOf("gofood", "grabfood", "shopeefood")
        if (foodDeliveryKeywords.any { lowerText.contains(it) }) {
            return TransactionType.EXPENSE to "Makanan"
        }

        // Popular Indonesian restaurant, cafe, and food chains
        val foodChains = listOf(
            "gacoan", "mie gacoan", "kfc", "mcdonald", "mcd", "burger king", "a&w",
            "hokben", "hoka hoka bento", "solaria", "pizza hut", "domino's", "phd",
            "marugame", "yoshinoya", "richeese", "subway", "starbucks", "kopi kenangan",
            "janji jiwa", "point coffee", "fore coffee", "tomoro", "chatime", "mixue",
            "haus!", "d'cost", "dcost", "waroeng ss", "bebek kaleyo", "bebek sinjay",
            "dapur solo", "sate khas senayan", "padang sederhana", "bakso boedjangan",
            "mie mapan", "jco", "j.co", "breadtalk", "mako", "roti'o", "rotio", "holland bakery"
        )
        if (foodChains.any { lowerText.contains(it) }) {
            return TransactionType.EXPENSE to "Makanan"
        }

        // 1. Top-priority retail chains (Alfamart, Indomaret, etc.)
        // Note: ShopeePay is a payment method, so we check for Shopee platform only when NOT ShopeePay.
        val topRetailBrands = listOf(
            "alfamart", "alfagift", "alfamidi", "indomaret", "superindo",
            "hypermart", "transmart", "carrefour", "lottemart", "farmers market", "ranch market",
            "grand lucky", "tiptop", "tip top", "yogya", "griya", "lawson", "family mart", "familymart",
            "circle k", "bright store", "tokopedia", "lazada", "tiktok shop", "blibli",
            "ace hardware", "mr diy", "mr. diy", "informa", "ikea", "miniso"
        )
        if (topRetailBrands.any { lowerText.contains(it) } ||
            (lowerText.contains("shopee") && !lowerText.contains("shopeepay") && !lowerText.contains("shopeefood"))
        ) {
            return TransactionType.EXPENSE to "Belanja"
        }

        // 2. Check strong merchant/ticket rules (including thermal-clipped parking tickets!)
        val strongExpenseRules: List<Pair<String, List<String>>> = listOf(
            "Kesehatan" to listOf(
                "apotek", "apotik", "kimia farma", "k24", "k-24", "century", "guardian", "watsons",
                "klinik", "puskesmas", "rumah sakit", "rsud", "rsia", "laboratorium", "prodia", "halodoc", "alodokter", "optik", "toko obat", "farmasi"
            ),
            "Transportasi" to listOf(
                "parkir", "parking", "secure parking", "sky parking", "nopol", "opol :", "opol:", "durasi", "urasi :",
                "tarif :", "arif :", "- motor", "- mobil", "spbu", "pertamina", "shell", "bp akr", "vivo energy", "pertamax",
                "pertalite", "solar", "dexlite", "goride", "gocar", "grabbike", "grabcar", "maxim", "bluebird", "blue bird",
                "taksi", "e-toll", "etoll", "flazz", "emoney", "krl", "mrt", "lrt", "transjakarta", "whoosh", "kereta api",
                "kai ", "bengkel", "ahass", "tambal ban", "cuci motor", "cuci mobil"
            ),
            "Utilitas" to listOf(
                "pln", "token listrik", "tagihan listrik", "listrik", "pdam", "air bersih", "indihome", "biznet",
                "first media", "myrepublic", "wifi", "paket data", "pulsa", "telkomsel", "indosat", "xl axiata", "smartfren", "by.u", "elpiji", "bright gas"
            ),
            "Makanan" to listOf(
                "kopi", "coffee", "cafe", "kafe", "resto", "restoran", "warung makan", "rumah makan", "rm ",
                "warteg", "warung", "angkringan", "kantin", "food court", "bakery", "bistro", "kedai", "depot", "kuliner", "catering", "dapur"
            ),
            "Belanja" to listOf(
                "minimarket", "supermarket", "swalayan", "toserba", "dept store", "matahari", "ramayana", "uniqlo", "h&m", "zara",
                "fotocopy", "fotokopi", "laundry", "toko buku", "toko kelontong", "toko baju", "toko kain", "toko bangunan", "atk", "alat tulis", "grosir", "sembako"
            ),
            "Hiburan" to listOf(
                "cgv", "xxi", "cinema xxi", "cinepolis", "bioskop", "cinema", "netflix", "spotify", "steam",
                "playstation", "timezone", "karaoke", "futsal", "badminton", "gym", "fitness", "hotel", "traveloka", "tiket.com"
            )
        )

        for ((category, keywords) in strongExpenseRules) {
            if (keywords.any { lowerText.contains(it) }) {
                return TransactionType.EXPENSE to category
            }
        }

        // 3. Check income keywords
        val incomeRules: List<Pair<String, List<String>>> = listOf(
            "Gaji" to listOf("slip gaji", "gaji pokok", "payroll", "salary", "upah"),
            "Freelance" to listOf("freelance", "fee project", "honorarium", "invoice jasa"),
            "Investasi" to listOf("dividen", "kupon obligasi", "imbal hasil", "bunga deposito", "reksadana"),
            "Bonus" to listOf("thr", "tunjangan hari raya", "insentif", "bonus", "cashback")
        )
        for ((category, keywords) in incomeRules) {
            if (keywords.any { lowerText.contains(it) }) {
                return TransactionType.INCOME to category
            }
        }

        // 4. Score item-level keywords for general receipts / handwritten notas
        val itemRules: Map<String, List<String>> = mapOf(
            "Makanan" to listOf(
                "makan", "minum", "nasi", "ayam", "mie", "bakso", "soto", "sate", "bebek", "ikan",
                "teh", "es ", "jus", "susu", "roti", "kue", "snack", "goreng", "bakar", "geprek",
                "padang", "seblak", "martabak", "dimsum", "air mineral", "aqua", "rawon", "pecel",
                "rendang", "gulai", "sop ", "sup ", "capcay", "kwetiau", "bihun", "siomay", "batagor",
                "pempek", "nugget", "sosis", "burger", "pizza", "kentang", "steak", "ramen", "sushi",
                "boba", "kopi", "donat", "toast", "kerupuk", "sambal", "lalapan", "tahu", "tempe",
                "telur", "seafood", "cumi", "udang", "daging", "sapi", "iga"
            ),
            "Kesehatan" to listOf(
                "obat", "vitamin", "paracetamol", "amoxicillin", "panadol", "bodrex", "tolak angin",
                "antangin", "betadine", "hansaplast", "perban", "plester", "kassa", "alkohol",
                "masker", "termometer", "resep", "dokter", "medis", "strip", "sachet", "kapsul", "tablet"
            ),
            "Transportasi" to listOf(
                "bensin", "bbm", "oli", "ban", "tambal", "cuci motor", "cuci mobil", "taksi", "ojek",
                "ongkir", "kurir", "jne", "j&t", "sicepat", "pos indonesia", "wahana", "tiki", "anteraja"
            ),
            "Utilitas" to listOf("internet", "pulsa", "kuota", "gas ", "iuran", "ipl", "kebersihan"),
            "Hiburan" to listOf("game", "voucher", "top up", "wisata", "renang", "billiard"),
            "Belanja" to listOf(
                "nota", "kontan", "barang", "pcs", "lusin", "pack", "dus", "beras", "minyak", "gula",
                "telur", "tepung", "sabun", "shampoo", "deterjen", "tisu", "baju", "celana", "sepatu",
                "tas", "buku", "kertas", "pulpen", "pensil", "map ", "print", "cuci", "setrika",
                "belanja", "sembako", "atk", "folio"
            )
        )

        val scores = itemRules.mapValues { (_, words) ->
            words.count { lowerText.contains(it) }
        }
        val best = scores.maxByOrNull { it.value }
        if (best != null && best.value > 0) {
            return TransactionType.EXPENSE to best.key
        }

        // 5. Guaranteed fallback: any scanned receipt/nota defaults to EXPENSE -> "Belanja"
        return TransactionType.EXPENSE to "Belanja"
    }

    private fun extractMerchantDescription(lines: List<String>): String? {
        val ignoredHeaders = listOf(
            "bukti transaksi",
            "transaksi berhasil",
            "pembayaran berhasil",
            "struk",
            "receipt",
            "welcome",
            "selamat datang",
            "nota kontan",
            "nota pembayaran"
        )
        val candidates = mutableListOf<String>()
        for (line in lines.take(5)) {
            val cleaned = line.replace(Regex("""[-=*_]{3,}"""), "").trim()
            if (cleaned.length < 3) continue
            val lower = cleaned.lowercase()
            if (ignoredHeaders.any { lower.contains(it) }) continue
            if (isoDateRegex.containsMatchIn(cleaned) || dmyDateRegex.containsMatchIn(cleaned)) continue
            if (cleaned.count { it.isLetter() } >= 3) {
                candidates.add(cleaned.take(60))
            }
        }
        if (candidates.size >= 2) {
            val first = candidates[0]
            val second = candidates[1]
            // If first line is a short brand logo ("Alfamart") and second line starts with the brand
            // plus branch name ("ALFAMART REST AREA 66 A"), prefer the descriptive branch line.
            if (!first.contains(' ') && second.startsWith(first, ignoreCase = true) && second.length > first.length) {
                return second
            }
        }
        return candidates.firstOrNull() ?: lines.firstOrNull()?.take(60)
    }
}
