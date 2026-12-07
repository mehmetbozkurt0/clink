package com.mehmetbozkurt.clink.content

import kotlinx.serialization.Serializable

@Serializable
enum class Level { CASUAL, HARD, SPICY }

@Serializable
enum class CardType { TRUTH, DARE, PENALTY, MOST_LIKELY, NEVER_HAVE_I_EVER }

/** Who may play a pack (spec 2026-12-01-clink-plus): everyone, Clink+ (full Spicy), or a theme's owners. */
@Serializable
enum class Access { FREE, PLUS, THEME }

/** One card. [text] maps a language code ("tr", "en") to the card's text in that language. */
@Serializable
data class Card(val id: String, val text: Map<String, String>)

/**
 * A pack of one card type. [theme] is the theme it belongs to, null for the base levels. A paid pack whose cards
 * were not downloaded (yet) has empty [cards].
 */
@Serializable
data class Pack(
    val id: String,
    val type: CardType,
    val level: Level,
    val access: Access,
    val cards: List<Card>,
    val theme: String? = null,
)

/**
 * A theme pack as shown on the level screen: [name] and [description] by language, an [icon] id, the [level] that
 * sets its tone (SPICY asks 18+), and the card [types] its packs cover. [sample] is one of its cards, safe to show
 * anyone, for the store's deck; [cardCount] is how many cards its packs hold (written by content-import).
 */
@Serializable
data class Theme(
    val id: String,
    val name: Map<String, String>,
    val description: Map<String, String>,
    val icon: String,
    val level: Level,
    val types: List<CardType>,
    val sample: Map<String, String> = emptyMap(),
    val cardCount: Int = 0,
)
