package kz.yers.quiz

import kz.yers.quiz.model.AnswerMark.CORRECT
import kz.yers.quiz.model.AnswerMark.SKIPPED
import kz.yers.quiz.model.AnswerMark.WRONG
import kz.yers.quiz.utils.ShareSource
import kz.yers.quiz.utils.buildScoreShareText
import kz.yers.quiz.utils.duelInviteText
import kz.yers.quiz.utils.emojiGridFor
import kz.yers.quiz.utils.friendInviteText
import kz.yers.quiz.utils.storeLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTextTest {
    @Test
    fun gridKeepsTheOrderOfAnswers() {
        assertEquals("🟩🟥🟩🟥⬜", emojiGridFor(listOf(CORRECT, WRONG, CORRECT, WRONG, SKIPPED)))
        assertEquals("🟥🟥🟥🟥🟥", emojiGridFor(List(5) { WRONG }))
    }

    @Test
    fun longRunsUseWiderRows() {
        assertEquals(3, emojiGridFor(List(30) { CORRECT }).lines().size)
    }

    @Test
    fun everyInviteCarriesATrackedStoreLink() {
        assertTrue(duelInviteText("ABC234").run { contains("ABC234") && endsWith(storeLink(ShareSource.DUEL)) })
        assertTrue(friendInviteText("uid1").run { contains("uid1") && endsWith(storeLink(ShareSource.FRIEND)) })
        val daily = buildScoreShareText(score = 40, marks = listOf(CORRECT), isDaily = true, modeName = "Норм")
        assertTrue(daily.contains("Дневной вызов") && daily.endsWith(storeLink(ShareSource.DAILY)))
    }

    @Test
    fun referrerIsASingleEncodedParameter() {
        assertEquals(
            "https://play.google.com/store/apps/details?id=kz.yers.quiz" +
                "&referrer=utm_source%3Dapp%26utm_medium%3Dshare%26utm_campaign%3Dduel",
            storeLink(ShareSource.DUEL),
        )
    }
}
