package com.mehmetbozkurt.clink.testing

import com.mehmetbozkurt.clink.account.AppleIdToken
import com.mehmetbozkurt.clink.account.AuthService
import com.mehmetbozkurt.clink.account.AuthUser
import com.mehmetbozkurt.clink.content.Access
import com.mehmetbozkurt.clink.content.Card
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentCache
import com.mehmetbozkurt.clink.content.ContentRemote
import com.mehmetbozkurt.clink.content.CustomCard
import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.content.Deck
import com.mehmetbozkurt.clink.content.DeckStatus
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.Pack
import com.mehmetbozkurt.clink.content.Theme
import com.mehmetbozkurt.clink.purchase.Entitlements
import kotlinx.coroutines.flow.MutableStateFlow

/** A pack of cards whose English text is their id. */
fun pack(
    id: String,
    type: CardType,
    vararg cardIds: String,
    level: Level = Level.CASUAL,
    access: Access = Access.FREE,
    theme: String? = null,
) = Pack(id, type, level, access, cardIds.map { Card(it, mapOf("tr" to "$it tr", "en" to it)) }, theme)

fun theme(
    id: String,
    level: Level = Level.CASUAL,
    types: List<CardType> = CardType.entries,
    sample: Map<String, String> = emptyMap(),
    cardCount: Int = 0,
) = Theme(id, mapOf("en" to id), mapOf("en" to id), "icon", level, types, sample, cardCount)

/** A user's deck with [count] cards of each of [types]; card ids are `<id>-<type>-<n>`. */
fun customDeck(
    id: String,
    vararg types: CardType,
    count: Int = 5,
    level: Level = Level.HARD,
    status: DeckStatus = DeckStatus.APPROVED,
) = CustomDeck(id, "Deck $id", level, types.flatMap { t -> List(count) { CustomCard("$id-$t-$it", t, "$id $t $it") } }, status)

fun deckOf(vararg ids: String) = Deck.of(ids.toList())

fun plus(vararg picks: String, owned: Set<String> = emptySet()) =
    Entitlements(plus = true, plusExpired = false, ownedThemes = owned, picks = picks.toList())

class FakeCache(var text: String? = null) : ContentCache {
    override suspend fun read(): String? = text
    override suspend fun write(text: String) {
        this.text = text
    }
}

/** Serves [packs] and [themes]; the cards of a paid pack only when they are in [paid], as the rules would. */
class FakeRemote(
    val version: Int = 0,
    val packs: List<Pack> = emptyList(),
    val themes: List<Theme> = emptyList(),
    var paid: Map<String, List<Card>> = emptyMap(),
) : ContentRemote {
    val packCardsCalls = mutableListOf<String>()
    override suspend fun version(): Int = version
    override suspend fun packs(): List<Pack> = packs
    override suspend fun themes(): List<Theme> = themes
    override suspend fun packCards(packId: String): List<Card> {
        packCardsCalls += packId
        return paid[packId] ?: error("permission denied")
    }
}

/** An auth whose fresh ID tokens carry [claims] one after the other, the last one from then on; null fails. */
class FakeClaims(private vararg val claims: Set<String>?, private val onRefresh: () -> Unit = {}) : AuthService {
    var refreshes = 0
    override val user = MutableStateFlow<AuthUser?>(null)
    override suspend fun signInWithGoogle(idToken: String, accessToken: String?) = Unit
    override suspend fun signInWithApple(token: AppleIdToken.Ok) = Unit
    override suspend fun signInAnonymously() = Unit
    override suspend fun linkGoogle(idToken: String) = Unit
    override suspend fun reauthenticateWithGoogle(idToken: String, accessToken: String?) = Unit
    override suspend fun reauthenticateWithApple(token: AppleIdToken.Ok) = Unit
    override suspend fun deleteUser() = Unit
    override suspend fun signOut() = Unit
    override suspend fun refreshClaims(): Set<String> {
        onRefresh()
        return claims[refreshes++.coerceAtMost(claims.lastIndex)] ?: error("offline")
    }
}
