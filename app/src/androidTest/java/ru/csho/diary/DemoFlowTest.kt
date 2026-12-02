package ru.csho.diary

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Сквозной сценарий демо-режима: вход без сети, домашний экран, оценки, предмет.
 * Стабильные testTag: login_button, demo_button, diary_list, subject_card_<guid>.
 */
@RunWith(AndroidJUnit4::class)
class DemoFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Before
    fun prepare() {
        runBlocking {
            AppGraph.settings.completeOnboarding()
            AppGraph.settings.clearPin()
            AppGraph.settings.setDemoMode(false)
            AppGraph.auth.logoutEverywhere()
        }
        awaitTag("login_button")
    }

    private fun awaitTag(tag: String, timeout: Long = 15_000) {
        rule.waitUntil(timeout) {
            rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun demoModeOpensDiaryAndGrades() {
        rule.onNodeWithTag("login_button").assertExists()
        rule.onNodeWithTag("demo_button").performClick()

        awaitTag("diary_list", 20_000)
        rule.onNodeWithTag("diary_list").assertExists()

        rule.onNodeWithTag("tab_grades").performClick()
        awaitTag("grades_list", 15_000)
        rule.onNodeWithTag("grades_list").performScrollToNode(hasTestTag("subject_card_demo-subject-math"))
        awaitTag("subject_card_demo-subject-math")

        rule.onNodeWithTag("subject_card_demo-subject-math").assertExists()
        rule.onNode(hasTestTag("subject_card_demo-subject-math")).performClick()
        awaitTag("subject_detail")
        rule.onNodeWithTag("subject_detail").assertExists()
    }
}
