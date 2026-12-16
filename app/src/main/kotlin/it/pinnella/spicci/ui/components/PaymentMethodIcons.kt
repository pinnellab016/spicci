package it.pinnella.spicci.ui.components

import androidx.annotation.DrawableRes
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.PaymentMethodKind
import it.pinnella.spicci.domain.calc.paymentMethodKind
import it.pinnella.spicci.domain.model.PaymentMethod

/**
 * The icon of a payment method, from its name and its group (decided after M5, F25): banknote for cash, card,
 * euro for a bank transfer, phone for payment apps, wallet for anything else.
 */
@DrawableRes
fun paymentMethodIcon(method: PaymentMethod): Int = when (paymentMethodKind(method)) {
    PaymentMethodKind.Cash -> R.drawable.ic_method_cash
    PaymentMethodKind.Transfer -> R.drawable.ic_method_transfer
    PaymentMethodKind.Card -> R.drawable.ic_cat_card
    PaymentMethodKind.App -> R.drawable.ic_cat_phone
    PaymentMethodKind.Other -> R.drawable.ic_cat_wallet
}
