package eu.pretix.scan.main.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.TextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import eu.pretix.desktop.app.sync.SyncRootService
import eu.pretix.desktop.app.update.UpdateChecker
import eu.pretix.desktop.cache.AppCache
import eu.pretix.desktop.cache.DataStoreConfigStore
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

class UpdateBannerUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var downloads = 0
    private var dismissals = 0

    private fun showBanner() {
        composeTestRule.setContent {
            UpdateBanner(
                version = "2.1.0",
                onDownload = { downloads++ },
                onDismiss = { dismissals++ }
            )
        }
    }

    @Test
    fun testBanner_showsAvailableVersion() {
        showBanner()

        composeTestRule.onNodeWithText("Update available").assertIsDisplayed()
        composeTestRule.onNodeWithText("Your version of this software is outdated. Version 2.1.0 is available.")
            .assertIsDisplayed()
    }

    @Test
    fun testDownload_invokesCallback() {
        showBanner()

        composeTestRule.onNodeWithText("Download").performClick()

        assertEquals(1, downloads)
        assertEquals(0, dismissals)
    }

    @Test
    fun testDismiss_invokesCallback() {
        showBanner()

        composeTestRule.onNodeWithContentDescription("Dismiss").performClick()

        assertEquals(0, downloads)
        assertEquals(1, dismissals)
    }

    @Test
    fun testBannerButtons_doNotTakeFocusFromSearchField() {
        val searchFocus = FocusRequester()
        composeTestRule.setContent {
            Column {
                UpdateBanner(version = "2.1.0", onDownload = {}, onDismiss = {})
                TextField(
                    value = "",
                    onValueChange = {},
                    modifier = Modifier.testTag("search").focusRequester(searchFocus)
                )
            }
        }
        composeTestRule.runOnIdle { searchFocus.requestFocus() }

        composeTestRule.onNodeWithText("Download").performSemanticsAction(SemanticsActions.RequestFocus)
        composeTestRule.onNodeWithContentDescription("Dismiss").performSemanticsAction(SemanticsActions.RequestFocus)

        composeTestRule.onNodeWithText("Download").assertIsNotFocused()
        composeTestRule.onNodeWithContentDescription("Dismiss").assertIsNotFocused()
        composeTestRule.onNodeWithTag("search").assertIsFocused()
    }

    @Test
    fun testMainUpdateBanner_downloadOpensDownloadPageAndHidesBanner() {
        val openedUris = mutableListOf<String>()
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                openedUris += uri
            }
        }
        val updateChecker = mockk<UpdateChecker>()
        coEvery { updateChecker.availableUpdate() } returns Result.success("2.1.0")
        val viewModel = MainViewModel(
            mockk<DataStoreConfigStore>(relaxed = true),
            mockk<SyncRootService>(relaxed = true),
            mockk<AppCache>(relaxed = true),
            updateChecker
        )
        composeTestRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                MainUpdateBanner(viewModel)
            }
        }

        composeTestRule.onNodeWithText("Download").performClick()

        assertEquals(listOf("https://pretix.eu/about/en/scan"), openedUris)
        composeTestRule.onNodeWithText("Update available").assertDoesNotExist()
    }
}
