package com.poruasathi.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.poruasathi.app.domain.model.Citation
import com.poruasathi.app.domain.model.RateLimitStatus
import com.poruasathi.app.domain.model.Subject
import com.poruasathi.app.ui.components.CitationChips
import com.poruasathi.app.ui.components.RateLimitBanner
import com.poruasathi.app.ui.components.SubjectChipRow
import com.poruasathi.app.ui.theme.PoruaSathiTheme
import org.junit.Rule
import org.junit.Test

class PoruaSathiUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun citationChips_displaysBengaliCitation() {
        composeTestRule.setContent {
            PoruaSathiTheme {
                CitationChips(
                    citations = listOf(Citation("জীবন বিজ্ঞান", "অধ্যায় ১", 7)),
                    isBengali = true
                )
            }
        }
        composeTestRule.onNodeWithText("[জীবন বিজ্ঞান · অধ্যায় ১ · পৃষ্ঠা 7]").assertIsDisplayed()
    }

    @Test
    fun rateLimitBanner_showsWaitSeconds() {
        composeTestRule.setContent {
            PoruaSathiTheme {
                RateLimitBanner(status = RateLimitStatus.Retrying(waitSeconds = 5, attempt = 1))
            }
        }
        composeTestRule.onNodeWithText("5", substring = true).assertIsDisplayed()
    }

    @Test
    fun subjectChipRow_rendersSubjects() {
        composeTestRule.setContent {
            PoruaSathiTheme {
                SubjectChipRow(
                    selectedSubject = Subject.LIFE_SCIENCE,
                    onSelect = {},
                    includeAllOption = true
                )
            }
        }
        composeTestRule.onNodeWithText("জীবন বিজ্ঞান").assertIsDisplayed()
    }
}
