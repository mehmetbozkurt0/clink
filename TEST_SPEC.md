# Test spec: iOS app (sign-in, deletion, store differences)

Shared logic only, as host tests. Run: `sh gradlew :shared:testAndroidHostTest -q --tests "<class>"` with `JAVA_HOME` set
to Android Studio's `Contents/jbr/Contents/Home` on the Mac. Tests of `iosMain` need Firebase linked into a test binary
and are not part of this spec.

## Group 1: confirming a deletion

- Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/account/DeleteAccount.kt`
- New file: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/account/ReauthenticateTest.kt`
- Signatures:
  - `suspend fun reauthenticate(google: GoogleIdTokenProvider, auth: AuthService): ReauthResult`
  - `suspend fun reauthenticate(apple: AppleSignIn, auth: AuthService): ReauthResult`
  - `AppleIdToken.Ok(idToken, rawNonce, authorizationCode, name)`, `GoogleIdToken.Ok(idToken, accessToken = null)`
- Fakes: an `AuthService` that records the tokens of `reauthenticateWithGoogle` / `reauthenticateWithApple` and can throw
  `AuthException(AuthFailure.OTHER)`; an `AppleSignIn` with a fixed `request()` result that records the codes given to
  `revoke` and returns a fixed Boolean. `GoogleIdTokenProvider` is a fun interface.

1. Google `Ok("id", "access")` -> `DONE`; auth got `"id"` and `"access"`.
2. Google `Cancelled` -> `CANCELLED`; auth not called.
3. Google `NoAccount`, `NoNetwork`, `Failed("x")` -> `FAILED`; auth not called.
4. Google `Ok`, auth throws -> `FAILED`.
5. Apple `Ok(code = "c")`, revoke true -> `DONE`; revoke got `"c"` once, after the reauthentication.
6. Apple `Ok`, revoke false -> `FAILED`.
7. Apple `Ok`, auth throws -> `FAILED`; revoke not called.
8. Apple `Cancelled` -> `CANCELLED`; `Failed("x")` -> `FAILED`; auth and revoke not called.
9. `deleteAccount(auth, profiles) { reauthenticate(apple, auth) }` with revoke false ->
   `DeleteResult.FAILED`, and the profile and user are still there.

## Group 2: the two stores

- Target: `shared/src/commonMain/kotlin/com/mehmetbozkurt/clink/purchase/StoreFront.kt`
- New file: `shared/src/commonTest/kotlin/com/mehmetbozkurt/clink/purchase/StoreFrontTest.kt`
- Signature: `enum class StoreFront(val subscriptionsUrl: String, val minVersionField: String)`

1. `GOOGLE_PLAY.minVersionField` -> `"minVersionCode"` (the live Firestore field; old Android builds read it).
2. `APP_STORE.minVersionField` -> `"minIosBuild"`, different from Android's.
3. `GOOGLE_PLAY.subscriptionsUrl` starts with `https://play.google.com/`; `APP_STORE.subscriptionsUrl` with
   `https://apps.apple.com/`.

## Group 3: iOS texts in every language

- Target: `shared/src/commonMain/composeResources/values{,-tr,-de,-it,-fr}/strings.xml`
- New file: `shared/src/androidHostTest/kotlin/com/mehmetbozkurt/clink/IosTextsTest.kt` (reads the files from disk, as
  `content/BaselineContentFileTest.kt` does)

1. All five files have the same set of `<string>` and `<plurals>` names.
2. `plus_cancel_monthly_ios`, `plus_renews_ios`, `update_required_body_ios` -> non-empty, contain "App Store" or
   "App-Store", and not "Google Play", in every file.
3. `signin_apple`, `settings_signed_in_apple`, `delete_body_apple`, `tour_play_4_body_apple` -> contain "Apple" in every
   file.
