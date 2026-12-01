package com.mehmetbozkurt.clink.purchase

import com.mehmetbozkurt.clink.account.AuthUser

/** Where a buy button leads: guests and signed-out users sign in first, so a purchase never lands on an anonymous uid. */
sealed interface PurchaseGate {
    data object SignIn : PurchaseGate
    data object Buy : PurchaseGate
}

fun purchaseGate(user: AuthUser?): PurchaseGate =
    if (user == null || user.isAnonymous) PurchaseGate.SignIn else PurchaseGate.Buy
