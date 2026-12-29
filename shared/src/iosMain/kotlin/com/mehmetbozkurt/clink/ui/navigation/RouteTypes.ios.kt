package com.mehmetbozkurt.clink.ui.navigation

import androidx.navigation.NavType
import androidx.savedstate.SavedState
import com.mehmetbozkurt.clink.game.GameId
import kotlin.reflect.KType
import kotlin.reflect.typeOf

internal actual val gameRouteTypes: Map<KType, NavType<*>> = mapOf(typeOf<GameId>() to GameIdNavType)

/** Stored as the game's name. */
private object GameIdNavType : NavType<GameId>(isNullableAllowed = false) {
    override fun put(bundle: SavedState, key: String, value: GameId) = StringType.put(bundle, key, value.name)

    override fun get(bundle: SavedState, key: String): GameId? = StringType.get(bundle, key)?.let(GameId::valueOf)

    override fun parseValue(value: String): GameId = GameId.valueOf(value)
}
