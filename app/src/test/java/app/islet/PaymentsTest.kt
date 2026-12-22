package app.islet

import app.islet.service.NotificationParser
import app.islet.service.Payments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentsTest {
    private val wallet = "com.google.android.apps.walletnfcrel"

    @Test
    fun readsAmountAndShop() {
        Payments.parse(wallet, "Bäckerei Lindner", "12,40 € mit Visa ••4821", null)!!.let {
            assertEquals("12,40 €", it.amount)
            assertEquals("Bäckerei Lindner", it.merchant)
        }
        assertEquals("$1,204.99", Payments.parse(wallet, "Store", "$1,204.99 with Mastercard ••1111", null)!!.amount)
        assertEquals("1.204,99 €", Payments.parse(wallet, "Möbelhaus", "1.204,99 € mit Girocard ••12", null)!!.amount)
        assertEquals("CHF 8.50", Payments.parse(wallet, "Kiosk", "CHF 8.50 mit Visa ••4821", null)!!.amount)
        assertEquals("Kino", Payments.parse(wallet, "9 €", "Kino", null)!!.merchant)
    }

    @Test
    fun ignoresEverythingElse() {
        assertNull(Payments.parse(wallet, "Bordkarte", "Dein Flug LH 123 startet um 12:40", null))
        assertNull(Payments.parse(wallet, "Karte hinzugefügt", "Visa ••4821 ist jetzt bereit", null))
        assertNull(Payments.parse("com.example.shop", "Angebot", "Nur heute 12,40 €", null))
    }

    @Test
    fun knowsWhenATransferIsDone() {
        assertTrue(NotificationParser.saysDone("IMG_2041.jpg empfangen"))
        assertTrue(NotificationParser.saysDone("3 files sent"))
        assertFalse(NotificationParser.saysDone("Senden fehlgeschlagen"))
    }
}
