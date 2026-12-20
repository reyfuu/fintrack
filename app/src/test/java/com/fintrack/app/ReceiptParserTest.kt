package com.fintrack.app

import com.fintrack.app.domain.ReceiptParser
import com.fintrack.app.domain.Wallet
import com.fintrack.app.ui.form.OcrTextLine
import com.fintrack.app.ui.form.mergeHorizontalOcrLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptParserTest {

    @Test
    fun parse_minimarketReceiptExtractsTotalNotCashOrChange() {
        val raw = """
            INDOMARET CABANG SUDIRMAN
            Jl. Jend. Sudirman No. 12
            Tgl: 03/10/2026 14:22
            --------------------------------
            ROTI TAWAR               15.000
            SUSU UHT 1L              18.500
             DETERJEN                 15.000
            --------------------------------
            HARGA JUAL :          Rp 48.500
            TOTAL      :          Rp 48.500
            TUNAI      :          Rp 50.000
            KEMBALI    :           Rp 1.500
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(48_500L, parsed.amount)
        assertEquals("2026-10-03", parsed.date)
        assertEquals("Belanja", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
        assertEquals("INDOMARET CABANG SUDIRMAN", parsed.description)
    }

    @Test
    fun parse_qrisCafeReceiptStripsDecimalCentsAndSelectsDigitalWallet() {
        val raw = """
            Kopi Kenangan - Grand Indonesia
            15-11-2026 09:15
            1x Kopi Kenangan Mantan   24.000,00
            1x Toast Coklat           18.000,00
            Total Bayar            Rp 42.000,00
            Pembayaran: QRIS GOPAY
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(42_000L, parsed.amount)
        assertEquals("2026-11-15", parsed.date)
        assertEquals("Makanan", parsed.category)
        assertEquals(Wallet.DIGITAL, parsed.wallet)
        assertEquals("Kopi Kenangan - Grand Indonesia", parsed.description)
    }

    @Test
    fun parse_fuelReceiptDetectsTransportCategoryAndIsoDate() {
        val raw = """
            SPBU PERTAMINA 34.12345
            Tanggal : 2026-10-20
            Produk  : Pertamax
            Nominal : Rp150.000
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(150_000L, parsed.amount)
        assertEquals("2026-10-20", parsed.date)
        assertEquals("Transportasi", parsed.category)
    }

    @Test
    fun parse_transferUtilityScreenshotParsesTextMonthAndCommaThousands() {
        val raw = """
            Bukti Transaksi Berhasil
            12 Okt 2026
            Pembayaran Tagihan PLN Listrik
            Bank BCA Transfer
            Jumlah Tagihan
            Rp 275,000
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(275_000L, parsed.amount)
        assertEquals("2026-10-12", parsed.date)
        assertEquals("Utilitas", parsed.category)
        assertEquals(Wallet.DIGITAL, parsed.wallet)
    }

    @Test
    fun parse_ignoresLongInvoiceAndPhoneNumbersWhenFallingBack() {
        val raw = """
            Apotek Kimia Farma
            No. Nota: 2026100399887766
            Telp: 081234567890
            Vitamin C                 35.000
            Paracetamol               15.000
            50.000
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(50_000L, parsed.amount)
        assertEquals("Kesehatan", parsed.category)
    }

    @Test
    fun parse_receiptWithSubtotalTaxAndOcrSpacesPicksGrandTotalFromBottom() {
        val raw = """
            WARUNG MAKAN SEDERHANA
            Tgl: 22/11/2026
            Nasi Ayam Bakar           25.000
            Es Teh Manis               5.000
            Sub Total               Rp 30.000
            PPN 10%                  Rp 3.000
            Total Diskon             Rp 2.000
            TOTAL                   Rp 31. 000,-
            Tunai                   Rp 50.000,-
            Kembali                 Rp 19.000,-
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(31_000L, parsed.amount)
        assertEquals("2026-11-22", parsed.date)
        assertEquals("Makanan", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
    }

    @Test
    fun parse_genericNotaWithoutKnownKeywordsStillAutoSelectsBelanjaCategory() {
        val raw = """
            NOTA KONTAN
            22-11-2026
            2 pcs Barang A            15.000
            1 pcs Barang B            20.000
            Jumlah                    35.000,-
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(35_000L, parsed.amount)
        assertNotNull("Category must always auto-select on valid nota", parsed.category)
        assertEquals("Belanja", parsed.category)
    }

    @Test
    fun mergeHorizontalOcrLines_joinsLeftLabelsAndRightAmountsOnSameRow() {
        // Simulates ML Kit returning left column lines in Block 1 and right column lines in Block 2
        val lines = listOf(
            OcrTextLine(text = "TOKO BERKAH JAYA", top = 10, bottom = 30, left = 20),
            OcrTextLine(text = "Sub Total", top = 100, bottom = 120, left = 20),
            OcrTextLine(text = "TOTAL", top = 140, bottom = 160, left = 20),
            OcrTextLine(text = "TUNAI", top = 180, bottom = 200, left = 20),
            OcrTextLine(text = "Rp 65.000", top = 102, bottom = 122, left = 280),
            OcrTextLine(text = "Rp 65.000", top = 141, bottom = 161, left = 280),
            OcrTextLine(text = "Rp 100.000", top = 182, bottom = 202, left = 280)
        )

        val merged = mergeHorizontalOcrLines(lines)
        val parsed = ReceiptParser.parse(merged)
        assertEquals(65_000L, parsed.amount)
        assertEquals("Belanja", parsed.category)
    }

    @Test
    fun parse_realParkirDharmahusadaReceipt_extracts3000TransportasiAndDate() {
        val raw = """
            PUNCAK DHARMAHUSADA
            Jl. Dr. Ir. H. Soekarno No.30-32
            2026-11-16 19:07:21
            Login ilham @ PK1
            iket : DP226BG940509
            opol : DP226BG94050920261116094048 - MOTOR
            asuk : 2026-11-16 09:40:48
            urasi : 9 Jam 26 Menit 33 Detik
            arif : 3,000
            ------------------------------------
            erima kasih atas kunjungan anda.
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(3_000L, parsed.amount)
        assertEquals("2026-11-16", parsed.date)
        assertEquals("Transportasi", parsed.category)
        assertEquals("PUNCAK DHARMAHUSADA", parsed.description)
    }

    @Test
    fun parse_realAlfamartRestAreaReceipt_MergedAndSplitColumns_extracts17000BelanjaAndDate() {
        val mergedRaw = """
            Alfamart
            ALFAMART REST AREA 66 A
            ALFA TOWER LT.12, ALAM SUTERA,TANGERANG
            JL TOL PANDAAN-MALANG PURWOSARI
            NPWP : 01.336.238.9-054.000
            REST AREA 66 A [R66A]
            Bon M1X4-606-181183T5   Kasir : ELISA
            AQUA AIR 600ML   1   6,500   6,500
            PUCUK 500ML   1   10,500   10,500
            KP BRANDING (L)   1   500   500
            KP BRANDING (L)   -1   500   -500
            Total Item   2   17,000
            Tunai   50,000
            Kembalian   33,000
            PPN   DPP: 15,315   PPN: 1,684
            Tgl. 18-11-2026 10:42:42 V.2026.9.2
            MEMBER : AUDI ********
            A-POIN ANDA 3874
            2123 poin Anda akan expired pada
            31-Oct-2028
            STRUK ANDA AKAN DIKIRIM KE APLIKASI
            ALFAGIFT
            Potensi Poin Jika Anda Member 76
            KRITIK&SARAN:1500959
            SMS/WA: 081110640888
        """.trimIndent()

        val parsedMerged = ReceiptParser.parse(mergedRaw)
        assertEquals(17_000L, parsedMerged.amount)
        assertEquals("2026-11-18", parsedMerged.date)
        assertEquals("Belanja", parsedMerged.category)
        assertEquals(Wallet.CASH, parsedMerged.wallet)
        assertEquals("ALFAMART REST AREA 66 A", parsedMerged.description)

        // Also test when ML Kit separates left labels and right numbers into different blocks
        val splitColumnsRaw = """
            Alfamart
            ALFAMART REST AREA 66 A
            ALFA TOWER LT.12, ALAM SUTERA,TANGERANG
            JL TOL PANDAAN-MALANG PURWOSARI
            NPWP : 01.336.238.9-054.000
            REST AREA 66 A [R66A]
            Bon M1X4-606-181183T5
            Kasir : ELISA
            AQUA AIR 600ML
            PUCUK 500ML
            KP BRANDING (L)
            KP BRANDING (L)
            6,500
            10,500
            500
            -500
            Total Item
            2
            Tunai
            Kembalian
            PPN
            17,000
            50,000
            33,000
            DPP: 15,315   PPN: 1,684
            Tgl. 18-11-2026 10:42:42 V.2026.9.2
            MEMBER : AUDI ********
            A-POIN ANDA 3874
            2123 poin Anda akan expired pada
            31-Oct-2028
            STRUK ANDA AKAN DIKIRIM KE APLIKASI
            ALFAGIFT
            Potensi Poin Jika Anda Member 76
            KRITIK&SARAN:1500959
            SMS/WA: 081110640888
        """.trimIndent()

        val parsedSplit = ReceiptParser.parse(splitColumnsRaw)
        assertEquals(17_000L, parsedSplit.amount)
        assertEquals("2026-11-18", parsedSplit.date)
        assertEquals("Belanja", parsedSplit.category)
        assertEquals(Wallet.CASH, parsedSplit.wallet)
        assertEquals("ALFAMART REST AREA 66 A", parsedSplit.description)
    }

    @Test
    fun parse_realIndomaretNota2Receipt_extracts12800BelanjaAndDate() {
        val raw = """
            Indomaret
            RUNGKUT ASRI TIMUR 2 081133384947
            JL. RUNGKUT ASRI TIMUR NO. 2
            KEC. RUNGKUT, SURABAYA, 60293
            10.11.26-09:47/4.6.0/FDT2-30364/NAGIT/02
            CC CNDY A PCS 10.5 G   3   2900   8,700
            VOUCHER :   (2,900)
            FRESTEA TEH APEL 500   1   7000   7,000
            TOTAL BELANJA :   12,800
            TUNAI :   50,000
            KEMBALI :   37,200
            ANDA HEMAT :   2,900
            PPN : DPP= 12,965 PPN= 1,556
            HARGA JUAL :   14,144
            LAYANAN KONSUMEN
            1500 280 TELP 1500280
            INDOMARET.CO.ID
            LEBIH MUDAH DI INDOMARET
            ONGKIR 1 JAM SAMPAI
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(12_800L, parsed.amount)
        assertEquals("2026-11-10", parsed.date)
        assertEquals("Belanja", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
        assertEquals("Indomaret", parsed.description)
    }

    @Test
    fun parse_multiItemGroceryReceipt_picksTotalNotCashTendered() {
        val raw = """
            TOKO KELONTONG BERKAH
            Tgl: 23-11-2026
            1. Susu Indomilk           10.000
            2. Minyak Goreng 1L        25.000
            3. Gula Pasir 1kg          15.000
            4. Telur Ayam 1kg          28.000
            ---------------------------------
            TOTAL                      78.000
            TUNAI                     100.000
            KEMBALIAN                  22.000
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(78_000L, parsed.amount)
        assertEquals("2026-11-23", parsed.date)
        assertEquals("Belanja", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
    }

    @Test
    fun parse_multiItemRestaurantReceipt_withBayarLinePicksTotalNotBayar() {
        val raw = """
            WARUNG MAKAN BU KRIS
            Jl. Manyar Kertoarjo 56 Surabaya
            23/11/2026
            Nasi Rawon Daging          35.000
            Nasi Campur Spesial        30.000
            Tahu Telor                 20.000
            Es Teh Manis (x3)          15.000
            ---------------------------------
            SUB TOTAL                 100.000
            TOTAL                     100.000
            BAYAR                     150.000
            KEMBALI                    50.000
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(100_000L, parsed.amount)
        assertEquals("2026-11-23", parsed.date)
        assertEquals("Makanan", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
    }

    @Test
    fun parse_multiItemCafeReceipt_withTableHeadersAndQrisPicksTotalAndDigitalWallet() {
        val raw = """
            KAFE KOPI SENJA
            Nama Item       Qty    Harga     Jumlah
            Americano        2    18.000     36.000
            Croissant        1    25.000     25.000
            Red Velvet Cake  1    32.000     32.000
            Mineral Water    1    10.000     10.000
            ---------------------------------------
            Total                            103.000
            QRIS BCA                         103.000
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(103_000L, parsed.amount)
        assertEquals("Makanan", parsed.category)
        assertEquals(Wallet.DIGITAL, parsed.wallet)
    }

    @Test
    fun parse_supermarketMultiItemWithTotalItemAndDiscounts_picksTotalBayar() {
        val raw = """
            SUPERINDO CABANG RUNGKUT
            INDOMIE AYAM BAWANG 5x 3.000     15.000
            BERAS PANDAN WANGI 5KG           75.000
            MINYAK GORENG SANIA 2L           34.000
            SABUN MANDI LIFEBUOY             22.000
            TISU PASEO 250S                  14.000
            ---------------------------------------
            SUBTOTAL                        160.000
            DISKON MEMBER                   -10.000
            PPN 11%                          16.500
            TOTAL BAYAR                     166.500
            TOTAL ITEM : 5
            TUNAI                           200.000
            KEMBALI                          33.500
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(166_500L, parsed.amount)
        assertEquals("Belanja", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
    }

    @Test
    fun parse_chainRestaurantReceiptWithoutRestoKeyword_detectsMakananCategory() {
        val raw = """
            MIE GACOAN MERR
            23-11-2026
            1 Mie Hompimpa Lv 2              12.000
            1 Mie Iblis Lv 3                 12.000
            1 Udang Keju                     11.000
            1 Es Gobak Sodor                 10.000
            ---------------------------------------
            Subtotal                         45.000
            PB1 10%                           4.500
            Total                            49.500
            QRIS ShopeePay                   49.500
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(49_500L, parsed.amount)
        assertEquals("Makanan", parsed.category)
        assertEquals(Wallet.DIGITAL, parsed.wallet)
    }

    @Test
    fun parse_receiptWithTotalWordInItemName_doesNotMistakeItemForGrandTotal() {
        val raw = """
            INDOMARET RAYA
            1  TOTAL CARE MOUTHWASH 250ML    18.500
            1  ROTI TAWAR SARI ROTI          15.000
            1  ULTRA MILK COKLAT 1L          20.000
            Total Item 3
            TOTAL                            53.500
            TUNAI                           100.000
            KEMBALI                          46.500
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(53_500L, parsed.amount)
        assertEquals("Belanja", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
    }

    @Test
    fun parse_multiItemStationeryStore_autoSelectsBelanjaCategory() {
        val raw = """
            TOKO BUKU & ATK BINTANG
            1. Buku Tulis Sidu 1 Pack        45.000
            2. Pulpen Hi-Tech 2 Pcs          30.000
            3. Kertas HVS A4 80gr 1 Rim      58.000
            ---------------------------------------
            Total Belanja                   133.000
            Bayar Tunai                     150.000
            Kembalian                        17.000
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(133_000L, parsed.amount)
        assertEquals("Belanja", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
    }

    @Test
    fun parse_multiItemSplitColumnsWith3Items_picksGrandTotalViaDeskewedMerging() {
        val lines = listOf(
            OcrTextLine(text = "MIE GACOAN MERR", top = 10, bottom = 30, left = 20),
            OcrTextLine(text = "1 Mie Hompimpa Lv 2", top = 50, bottom = 70, left = 20),
            OcrTextLine(text = "1 Mie Iblis Lv 3", top = 80, bottom = 100, left = 20),
            OcrTextLine(text = "1 Udang Keju", top = 110, bottom = 130, left = 20),
            OcrTextLine(text = "Total", top = 150, bottom = 170, left = 20),
            OcrTextLine(text = "Tunai", top = 180, bottom = 200, left = 20),
            OcrTextLine(text = "Kembali", top = 210, bottom = 230, left = 20),
            OcrTextLine(text = "12.000", top = 52, bottom = 72, left = 280),
            OcrTextLine(text = "12.000", top = 82, bottom = 102, left = 280),
            OcrTextLine(text = "11.000", top = 112, bottom = 132, left = 280),
            OcrTextLine(text = "35.000", top = 152, bottom = 172, left = 280),
            OcrTextLine(text = "50.000", top = 182, bottom = 202, left = 280),
            OcrTextLine(text = "15.000", top = 212, bottom = 232, left = 280)
        )
        val merged = mergeHorizontalOcrLines(lines)
        val parsed = ReceiptParser.parse(merged)
        assertEquals(35_000L, parsed.amount)
        assertEquals("Makanan", parsed.category)
        assertEquals(Wallet.CASH, parsed.wallet)
    }

    @Test
    fun parse_ignoresNextLinePointExpiration2028AndHandlesYyMmDdDate() {
        val raw = """
            ALFAMART CABANG RUNGKUT
            26-11-28 19:20
            ROTI TAWAR                 18.900
            Total Item 1               18.900
            Tunai                      20.000
            Kembalian                   1.100
            1500 poin Anda akan expired pada
            30-Nov-2028
        """.trimIndent()

        val parsed = ReceiptParser.parse(raw)
        assertEquals(18_900L, parsed.amount)
        assertEquals("2026-11-28", parsed.date)
        assertEquals("Belanja", parsed.category)
    }

    @Test
    fun parse_emptyTextReturnsEmptyParsedReceipt() {
        val parsed = ReceiptParser.parse("   ")
        assertNull(parsed.amount)
        assertNull(parsed.date)
        assertNull(parsed.category)
        assertNull(parsed.wallet)
        assertNull(parsed.description)
    }
}
