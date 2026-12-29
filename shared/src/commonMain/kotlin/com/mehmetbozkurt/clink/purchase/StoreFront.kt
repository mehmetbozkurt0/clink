package com.mehmetbozkurt.clink.purchase

/**
 * The store this build comes from. [subscriptionsUrl] is where its subscriptions are managed; [minVersionField] is the
 * field of Firestore's `meta/app` with the oldest build still allowed, since the two stores count builds separately.
 */
enum class StoreFront(val subscriptionsUrl: String, val minVersionField: String) {
    GOOGLE_PLAY("https://play.google.com/store/account/subscriptions?package=com.mehmetbozkurt.clink", "minVersionCode"),
    APP_STORE("https://apps.apple.com/account/subscriptions", "minIosBuild"),
}
