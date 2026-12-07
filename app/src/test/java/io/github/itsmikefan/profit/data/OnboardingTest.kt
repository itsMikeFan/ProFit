package io.github.itsmikefan.profit.data

import io.github.itsmikefan.profit.core.About
import io.github.itsmikefan.profit.core.Answers
import io.github.itsmikefan.profit.core.Goal
import io.github.itsmikefan.profit.core.Quiz
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingTest {
    @Test fun answersSurviveTheBackupRoundTrip() {
        val a = Answers(Goal.FatLoss, 4, listOf(1, 2, 4, 5), 1, Quiz.HOME_GYM, setOf("knee"), About(false, 31, 168.0, 62.5, 1))
        assertEquals(a, Onboarding.answersFrom(Onboarding.toJson(a)))
        val noAbout = a.copy(about = null)
        assertEquals(noAbout, Onboarding.answersFrom(Onboarding.toJson(noAbout)))
    }
}
