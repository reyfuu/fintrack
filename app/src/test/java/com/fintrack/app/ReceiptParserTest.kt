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
    fun parse_emptyTextReturnsEmptyParsedReceipt() {
        val parsed = ReceiptParser.parse("   ")
        assertNull(parsed.amount)
        assertNull(parsed.date)
        assertNull(parsed.category)
        assertNull(parsed.wallet)
        assertNull(parsed.description)
    }
}
