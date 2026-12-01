package com.mehmetbozkurt.clink.content

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FirestorePackTest {
    private val cards = listOf(Card("c1", mapOf("en" to "x")))

    private fun pack(type: String = "NEVER_HAVE_I_EVER", level: String = "SPICY", access: String = "FREE") =
        packOrNull("p", type, level, access, cards)

    @Test
    fun knownValuesMakeAPack() = assertEquals(
        Pack("p", CardType.NEVER_HAVE_I_EVER, Level.SPICY, Access.FREE, cards),
        pack(),
    )

    @Test
    fun unknownTypeIsSkipped() = assertNull(pack(type = "FUTURE_TYPE"))

    @Test
    fun unknownLevelIsSkipped() = assertNull(pack(level = "EXTREME"))

    @Test
    fun unknownAccessIsSkipped() = assertNull(pack(access = "PAID"))

    @Test
    fun theWrongCaseIsUnknown() = assertNull(pack(type = "truth"))
}
