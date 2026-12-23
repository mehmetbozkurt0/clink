package com.mehmetbozkurt.clink.night

import com.mehmetbozkurt.clink.core.systemNow
import com.mehmetbozkurt.clink.prefs.PrefsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Adds what happens in the games to the night saved on this phone. Runs on the app's [scope], so leaving a game doesn't lose it. */
class NightLog(private val prefs: PrefsRepository, private val scope: CoroutineScope, private val clock: () -> Long = ::systemNow) {

    fun record(counts: NightCounts) {
        if (counts.isEmpty()) return
        scope.launch { prefs.update { it.copy(night = it.night.plus(counts, clock())) } }
    }

    /** The titles of the night in [night] right now. */
    fun titles(night: Night): List<NightTitle> = night.titles(clock())
}
