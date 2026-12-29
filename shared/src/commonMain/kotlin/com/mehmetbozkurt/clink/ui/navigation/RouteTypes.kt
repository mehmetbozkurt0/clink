package com.mehmetbozkurt.clink.ui.navigation

import androidx.navigation.NavType
import kotlin.reflect.KType

/**
 * How a route's [com.mehmetbozkurt.clink.game.GameId] is stored, for every route that has one. Android's navigation
 * works enums out by itself; iOS has to be told, and crashes at launch otherwise.
 */
internal expect val gameRouteTypes: Map<KType, NavType<*>>
