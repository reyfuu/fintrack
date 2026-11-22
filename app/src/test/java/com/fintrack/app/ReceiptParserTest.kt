package com.fintrack.app

import com.fintrack.app.domain.ReceiptParser
import com.fintrack.app.domain.Wallet
import org.junit.Assert.assertEquals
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
    fun parse_emptyTextReturnsEmptyParsedReceipt() {
        val parsed = ReceiptParser.parse("   ")
        assertNull(parsed.amount)
        assertNull(parsed.date)
        assertNull(parsed.category)
        assertNull(parsed.wallet)
        assertNull(parsed.description)
    }
}
