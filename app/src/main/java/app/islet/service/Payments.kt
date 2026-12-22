package app.islet.service

import app.islet.core.PaymentAlert

/** Recognises the receipt Google Wallet posts right after a payment. */
object Payments {
    private val WALLETS = setOf("com.google.android.apps.walletnfcrel", "com.google.android.apps.nbu.paisa.user")
    private const val NUMBER = "\\d{1,3}(?:[.,'’\\s\\u00A0\\u202F]\\d{3})*(?:[.,]\\d{2})?|\\d+(?:[.,]\\d{2})?"
    private const val CURRENCY = "€|(?:NT|HK|US|CA|C|A)?\\$|£|(?:CN)?¥|￥|₹|zł|Kč|kr|元|Fr\\.|CHF|EUR|USD|GBP|CAD|CNY|TWD|HKD|SEK|NOK|DKK|PLN|CZK|JPY"
    private val AMOUNT = Regex("(?<![\\d.,])(?:(?:$CURRENCY)[\\s\\u00A0\\u202F]?(?:$NUMBER)|(?:$NUMBER)[\\s\\u00A0\\u202F]?(?:$CURRENCY))(?![\\d])")

    fun parse(packageName: String, title: String, text: String, open: (() -> Unit)?): PaymentAlert? {
        if (packageName !in WALLETS) return null
        val inText = AMOUNT.find(text)
        val hit = inText ?: AMOUNT.find(title) ?: return null
        // Wallet puts the shop into the title and the amount into the text – or the other way round.
        val other = if (inText != null) title else text
        val merchant = AMOUNT.replace(other, "").trim(' ', '-', '–', '·', ',', '，', '。').ifEmpty { "Google Wallet" }
        return PaymentAlert(hit.value.trim(), merchant, open)
    }
}
