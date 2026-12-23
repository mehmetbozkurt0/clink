package com.mehmetbozkurt.clink.content

/** [hidden] cards (spec 2026-12-23-hide-card) are left out of games but keep their text. */
class ContentLibrary(
    private val packs: List<Pack>,
    val themes: List<Theme> = emptyList(),
    private val hidden: Set<String> = emptySet(),
) {
    private val cardsById: Map<String, Card> = packs.flatMap { it.cards }.associateBy { it.id }
    private val paidIds: Set<String> = packs.filter { it.access != Access.FREE }.flatMap { pack -> pack.cards.map { it.id } }.toSet()

    /** True for a card of a PLUS or THEME pack: online guests may not have it, so the host sends its text. */
    fun isPaid(cardId: String): Boolean = cardId in paidIds

    /** All texts of a card by language, or null for a card this phone doesn't have. */
    fun cardText(cardId: String): Map<String, String>? = cardsById[cardId]?.text

    /**
     * All card ids of [type] and [level] across packs, in file order. With [theme] null only the base packs count;
     * otherwise only that theme's packs.
     */
    fun cardIds(type: CardType, level: Level, theme: String? = null): List<String> =
        packs.filter { it.type == type && it.level == level && it.theme == theme }.flatMap { pack -> pack.cards.map { it.id } }

    /**
     * The ids one deck plays. A user's own deck with too few cards of [type] also gets its level's cards
     * (spec 2026-12-23-custom-decks, rule 4); so does one that was deleted or isn't loaded yet.
     */
    private fun deckIds(type: CardType, deck: DeckChoice): List<String> {
        val own = cardIds(type, deck.level, deck.theme)
        return if (deck.isCustom && own.size < CustomDeck.MIN_CARDS) own + cardIds(type, deck.level) else own
    }

    /**
     * All card ids of [type] across [decks], in list order, each once (spec 2026-12-23-deck-mix: no weighting), without
     * the [hidden] ones. When every card is hidden they all play, so hiding never empties a deck.
     */
    fun cardIds(type: CardType, decks: List<DeckChoice>): List<String> {
        val ids = decks.flatMap { deckIds(type, it) }.distinct()
        return ids.filter { it !in hidden }.ifEmpty { ids }
    }

    /** This library with [decks] from a room's pool (spec 2026-12-23-custom-decks); they replace own decks with the same id. */
    fun withDecks(decks: List<CustomDeck>): ContentLibrary {
        if (decks.isEmpty()) return this
        val themeIds = decks.map { it.choice.theme }.toSet()
        return ContentLibrary(packs.filter { it.theme == null || it.theme !in themeIds } + decks.flatMap { it.packs() }, themes, hidden)
    }

    /** Text in [language], falling back to English, then to any available text. */
    fun text(cardId: String, language: String): String {
        val card = requireNotNull(cardsById[cardId]) { "Unknown card id: $cardId" }
        return card.text[language] ?: card.text["en"] ?: card.text.values.first()
    }

    /** Like [text], but null for a card this phone doesn't have (online, the host's content may be newer). */
    fun textOrNull(cardId: String, language: String): String? = if (cardId in cardsById) text(cardId, language) else null
}
