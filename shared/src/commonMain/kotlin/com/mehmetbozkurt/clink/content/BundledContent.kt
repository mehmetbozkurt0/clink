package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.resources.Res

/** The baseline content shipped inside the app, so the first local game works offline. */
suspend fun loadBundledPacks(): List<Pack> =
    ContentParser.parse(Res.readBytes("files/content/baseline.json").decodeToString())

/**
 * The theme catalog shipped inside the app (written by `./gradlew :tools:content-import:catalog`): every paid pack
 * without its cards and every theme, so theme packs show and can be unlocked before any download.
 */
suspend fun loadBundledCatalog(): ParsedContent =
    ContentParser.parseContent(Res.readBytes("files/content/catalog.json").decodeToString())
