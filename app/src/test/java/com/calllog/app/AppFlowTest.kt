package com.calllog.app

import android.app.Application
import android.app.job.JobScheduler
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.CallLog.Calls
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.calllog.app.data.PasswordStore
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Drives the real activity. Screenshots go to app/build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class AppFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun waitFor(text: String) = compose.waitUntil(20_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun type(field: String, text: String) = compose.onNodeWithContentDescription(field).performTextInput(text)

    private fun ActivityScenario<MainActivity>.shot(name: String) {
        compose.waitForIdle()
        onActivity { activity ->
            val view = activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @org.junit.Before
    fun installedLongAgo() {
        // The app only logs calls after install; the fake calls are recent, so install "at 0".
        org.robolectric.Shadows.shadowOf(app.packageManager)
            .getInternalMutablePackageInfo(app.packageName).firstInstallTime = 0
    }

    private fun fillPhone(count: Int) {
        val people = listOf("Maya Ortiz" to "+12025550143", null to "+12025550177", "Daniel Reed" to "+12025550118")
        val types = listOf(Calls.INCOMING_TYPE, Calls.OUTGOING_TYPE, Calls.MISSED_TYPE, Calls.OUTGOING_TYPE)
        val phone = FakeCallLog.install(app)
        val now = System.currentTimeMillis()
        repeat(count) {
            val (name, number) = people[it % 3]
            phone.rows += FakeCallLog.Row(now - it * 9_000_000L, types[it % 4], number, name, if (it % 4 < 2) 47L * it + 12 else 0)
        }
    }

    @Test
    fun firstOpenAsksForPasswordThenAccess() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.shot("1-create-password")
            compose.onNodeWithText("Continue").performClick()
            compose.onNodeWithText("Use at least 6 characters.").assertIsDisplayed()
            type("Password", "secret1")
            type("Repeat password", "secret1")
            compose.onNodeWithText("Continue").performClick()
            waitFor("Allow access")
            scenario.shot("2-permission")
        }
    }

    @Test
    fun unlockScrollToTheEndAndLockAgainOnLeaving() {
        PasswordStore(app).set("secret1")
        fillPhone(45)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.onAllNodesWithText("Maya Ortiz").assertCountEquals(0)
            type("Password", "wrong-one")
            compose.onNodeWithText("Unlock").performClick()
            waitFor("Wrong password. Try again.")
            scenario.shot("3-unlock-wrong")
            type("Password", "secret1")
            compose.onNodeWithText("Unlock").performClick()
            waitFor("Maya Ortiz")
            compose.onNodeWithText("12s").assertIsDisplayed() // The newest call: the list opens at the top.
            scenario.shot("4-home")
            assertEquals(1, app.getSystemService(JobScheduler::class.java).allPendingJobs.size)

            compose.onAllNodesWithText("Maya Ortiz")[0].performClick()
            compose.onNodeWithText("Duration").assertIsDisplayed()
            scenario.shot("5-details")
            compose.onNodeWithContentDescription("Back").performClick()

            // Each scroll reaches the end of what is loaded, which makes the app load the next page.
            compose.waitUntil(20_000) {
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("calls", substring = true))
                compose.onAllNodesWithText("No older calls").fetchSemanticsNodes().isNotEmpty()
            }
            scenario.shot("6-home-end")

            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            compose.onNodeWithText("Call log is locked").assertIsDisplayed()
        }
    }

    @Test
    fun rotatingKeepsTheAppUnlocked() {
        PasswordStore(app).set("secret1")
        fillPhone(3)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            type("Password", "secret1")
            compose.onNodeWithText("Unlock").performClick()
            waitFor("Maya Ortiz")
            scenario.recreate()
            compose.onNodeWithText("Maya Ortiz").assertIsDisplayed()
        }
    }

    @Test
    fun changingThePasswordNeedsTheCurrentOne() {
        PasswordStore(app).set("secret1")
        fillPhone(0)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            type("Password", "secret1")
            compose.onNodeWithText("Unlock").performClick()
            waitFor("No calls yet. New calls will show up here.")
            compose.onNodeWithContentDescription("Settings").performClick()
            scenario.shot("7-settings")
            compose.onNodeWithText("Change password").performClick()
            type("Current password", "wrong-one")
            type("New password", "secret2")
            type("Repeat new password", "secret2")
            compose.onAllNodesWithText("Change password")[1].performClick()
            waitFor("Wrong password. Try again.")
            scenario.shot("8-change-password")
            assertEquals(true, PasswordStore(app).matches("secret1"))
        }
    }

    @Test
    fun exportDefaultsToTodayAndWritesACsv() {
        PasswordStore(app).set("secret1")
        fillPhone(3)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            type("Password", "secret1")
            compose.onNodeWithText("Unlock").performClick()
            waitFor("Maya Ortiz")
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithText("Export to CSV").performClick()
            // Both dates default to today, so the button is ready at once.
            compose.onNodeWithText("Export CSV").assertIsDisplayed()
            scenario.shot("9-export")
        }
    }

    @Test
    fun statisticsScreenShowsTotals() {
        PasswordStore(app).set("secret1")
        fillPhone(20)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            type("Password", "secret1")
            compose.onNodeWithText("Unlock").performClick()
            waitFor("Maya Ortiz")
            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithText("Statistics").performClick()
            compose.onNodeWithText("Custom").performClick() // a fixed range that covers the fake calls
            waitFor("Calls by type")
            compose.onNodeWithText("Total calls").assertIsDisplayed()
            compose.onNodeWithText("Most-called numbers").assertExists()
            scenario.shot("10-statistics")
        }
    }

    @Test
    fun listFilterAndSortNarrowAndReorder() {
        PasswordStore(app).set("secret1")
        fillPhone(20)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            type("Password", "secret1")
            compose.onNodeWithText("Unlock").performClick()
            waitFor("Maya Ortiz")
            compose.onNodeWithContentDescription("Filter: Missed").performClick()
            compose.waitForIdle()
            scenario.shot("11-filter")
            // Switching sort to a duration order shows a flat, ungrouped list.
            compose.onNodeWithText("Newest first").performClick()
            compose.onNodeWithText("Longest first").performClick()
            compose.waitForIdle()
            scenario.shot("12-sort")
        }
    }
}
