@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package com.iptvflow.app

import android.content.pm.ActivityInfo
import androidx.activity.compose.setContent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private lateinit var provider: ProviderFixture
    @Before fun setup() { provider=ProviderFixture() }
    @After fun cleanup() { runBlocking { val repo=rule.activity.vm.repo; repo.dao.accountList().filter { it.name.startsWith("Test") }.forEach { repo.removeAccount(it.id) } }; provider.close() }
    @Test fun touchLoginCatalogGroupsAndPortrait() {
        rule.waitUntil(10000) { rule.onAllNodesWithText("Se connecter").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Nom de l’abonnement").performTextInput("Test tactile")
        rule.onNodeWithText("Adresse du serveur").performTextInput(provider.url)
        rule.onNodeWithText("Identifiant").performTextInput("test_user")
        rule.onNodeWithText("Mot de passe").performTextInput("test_secret_827")
        rule.onNodeWithText("Se connecter").performScrollTo().performClick()
        rule.waitUntil(20000) { rule.activity.vm.account.value!=null && !rule.activity.vm.busy.value }
        assertNull(rule.activity.vm.error.value)
        rule.onNodeWithText("Films").performClick()
        rule.waitUntil(10000) { rule.onAllNodesWithText("Film français").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Film français").performClick()
        rule.waitUntil(10000) { rule.onAllNodesWithText("Synopsis de test").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Ajouter aux favoris").performScrollTo().performClick()
        rule.waitUntil(5000) { rule.activity.vm.watches.value.any { it.favorite } }
        rule.onNodeWithText("‹").performClick()
        rule.onNodeWithText("Gérer mes groupes").performClick()
        rule.onNodeWithText("Filtres automatiques").performClick()
        rule.onNodeWithText("Mots-clés à conserver").performTextInput("FR")
        rule.onNodeWithText("Mots-clés à exclure").performTextInput("XXX")
        rule.onAllNodes(isToggleable()).onFirst().performScrollTo().performClick()
        rule.onNodeWithText("Appliquer les filtres").performScrollTo().performClick()
        rule.waitUntil(5000) { rule.activity.vm.groups.value.count { it.visible }==1 }
        rule.runOnUiThread { rule.activity.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        rule.waitForIdle()
        rule.onNodeWithText("Gérer mes groupes").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
    }
    @Test fun remoteFocusDpadAndBack() {
        runBlocking { val a=rule.activity.vm.repo.login("Test télécommande",provider.url,"test_user","test_secret_827"); rule.activity.vm.repo.refresh(a) }
        rule.waitUntil(10000) { rule.activity.vm.account.value!=null }
        rule.runOnUiThread { rule.activity.setContent { FlowRoot(rule.activity.vm,true,false) } }
        rule.waitUntil(10000) { rule.onAllNodesWithText("TV").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("TV").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithText("TV").assertIsFocused().performKeyInput { pressKey(Key.DirectionRight) }
        rule.onNodeWithText("Films").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitUntil(10000) { rule.activity.vm.screen.value=="catalog" }
        assertEquals(Kind.FILM,rule.activity.vm.kind.value)
        rule.onNodeWithText("Gérer mes groupes").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithText("Gérer mes groupes").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitUntil(5000) { rule.activity.vm.screen.value=="groups" }
        rule.onNodeWithText("Tout masquer").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithText("Tout masquer").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitUntil(5000) { rule.activity.vm.groups.value.none { it.visible } }
        rule.onNodeWithText("Tout afficher").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithText("Tout afficher").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitUntil(5000) { rule.activity.vm.groups.value.all { it.visible } }
        rule.onNodeWithText("‹").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithText("‹").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitUntil(5000) { rule.activity.vm.screen.value=="catalog" }
    }

    @Test fun remoteCanSelectRefreshScopeAndBrowseCachedMoviesWhileServerWaits() {
        runBlocking { val a=rule.activity.vm.repo.login("Test actualisation",provider.url,"test_user","test_secret_827"); rule.activity.vm.repo.refresh(a) }
        rule.waitUntil(10000) { rule.activity.vm.account.value!=null }
        rule.runOnUiThread { rule.activity.setContent { FlowRoot(rule.activity.vm,true,false) } }
        rule.waitUntil(5000) { rule.onAllNodesWithText("TV").fetchSemanticsNodes().isNotEmpty() }
        provider.actions.clear(); provider.blockSeries=true
        try {
            rule.onNodeWithContentDescription("Actualiser").performSemanticsAction(SemanticsActions.RequestFocus)
            rule.onNodeWithContentDescription("Actualiser").performKeyInput { pressKey(Key.DirectionCenter) }
            rule.onNodeWithText("Séries uniquement").performSemanticsAction(SemanticsActions.RequestFocus)
            rule.onNodeWithText("Séries uniquement").performKeyInput { pressKey(Key.DirectionCenter) }
            rule.waitUntil(5000) { provider.seriesStarted.count==0L }
            assertTrue(rule.activity.vm.busy.value)
            rule.onNodeWithText("Films").performSemanticsAction(SemanticsActions.RequestFocus)
            rule.onNodeWithText("Films").performKeyInput { pressKey(Key.DirectionCenter) }
            rule.waitUntil(5000) { rule.onAllNodesWithText("Film français").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("Film français").assertIsDisplayed()
            assertTrue("Catalogue must remain usable while the server is blocked",rule.activity.vm.busy.value)
        } finally { provider.seriesRelease.countDown() }
        rule.waitUntil(10000) { !rule.activity.vm.busy.value }
        assertTrue(rule.activity.vm.refreshSummary.value.contains("Réseau"))
        assertEquals(setOf("","get_series_categories","get_series"),provider.actions.toSet())
    }

    @Test fun remoteFieldsRequireOkToOpenKeyboard() {
        rule.runOnUiThread { rule.activity.setContent { FlowRoot(rule.activity.vm,true,false) } }
        fun imeVisible()=ViewCompat.getRootWindowInsets(rule.activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime())==true
        rule.runOnUiThread { WindowInsetsControllerCompat(rule.activity.window,rule.activity.window.decorView).hide(WindowInsetsCompat.Type.ime()) }
        rule.waitUntil(5000) { !imeVisible() }
        val name=rule.onNodeWithText("Nom de l’abonnement")
        name.performSemanticsAction(SemanticsActions.RequestFocus)
        name.assertIsFocused().performKeyInput { pressKey(Key.DirectionDown) }
        rule.onNodeWithText("Adresse du serveur").assertIsFocused()
        rule.waitForIdle()
        assertFalse("Traversing a field must not open the keyboard",imeVisible())
        rule.onNodeWithText("Adresse du serveur").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitUntil(5000) { imeVisible() }
        rule.onNodeWithText("Adresse du serveur").performTextInput("https://example.test")
        rule.onNodeWithText("Adresse du serveur").assertTextContains("https://example.test")
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        rule.waitUntil(5000) { !imeVisible() }
        rule.onNodeWithText("Adresse du serveur").assertIsFocused().performKeyInput { pressKey(Key.DirectionDown) }
        rule.onNodeWithText("Identifiant").assertIsFocused()
        rule.onNodeWithText("Mot de passe").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        assertFalse("Password focus must not open the keyboard",imeVisible())
        rule.onNodeWithText("Mot de passe").performKeyInput { pressKey(Key.DirectionCenter) }
        rule.waitUntil(5000) { imeVisible() }
        rule.onNodeWithText("Mot de passe").performTextInput("tv_visibility_test")
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        rule.waitUntil(5000) { !imeVisible() }
        rule.onNodeWithContentDescription("Afficher le mot de passe").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.onNodeWithContentDescription("Afficher le mot de passe").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        rule.onNodeWithText("Masquer").assertIsFocused()
        val layouts=mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Mot de passe").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("tv_visibility_test",layouts.last().layoutInput.text.text)
        assertFalse("Password visibility is a separate action, not text entry",imeVisible())
    }

    @Test fun remoteMovieAndSeriesFocusWatchAndOkStartsPlayback() {
        provider.longSynopsis=true
        runBlocking { val a=rule.activity.vm.repo.login("Test lecture TV",provider.url,"test_user","test_secret_827"); rule.activity.vm.repo.refresh(a) }
        rule.waitUntil(10000) { rule.activity.vm.account.value!=null }
        rule.runOnUiThread { rule.activity.setContent { FlowRoot(rule.activity.vm,true,false) } }
        for((kind,title) in listOf(Kind.FILM to "Film français",Kind.SERIES to "Série française")) {
            rule.runOnUiThread { rule.activity.vm.open(kind) }
            rule.waitUntil(10000) { rule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText(title).performClick()
            rule.waitUntil(10000) { !rule.activity.vm.detailBusy.value && rule.activity.vm.detail.value!=null }
            rule.waitUntil(5000) { rule.onAllNodesWithText("Regarder").filter(isFocused()).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("‹").assertIsNotFocused()
            rule.onNodeWithText("‹").performSemanticsAction(SemanticsActions.RequestFocus)
            val selected=rule.activity.vm.selected.value!!
            rule.runOnUiThread { rule.activity.vm.toggleFavorite(selected) }
            rule.waitUntil(5000) { rule.activity.vm.watches.value.any { it.id==selected.id && it.kind==selected.kind && it.favorite } }
            rule.onNodeWithText("‹").assertIsFocused()
            rule.onNodeWithText("Regarder").performSemanticsAction(SemanticsActions.RequestFocus)
            rule.onNodeWithText("Regarder").performKeyInput { pressKey(Key.DirectionCenter) }
            rule.waitUntil(5000) { rule.activity.vm.playback.value!=null }
            assertEquals(kind.name,rule.activity.vm.playback.value!!.content.kind)
            if(kind==Kind.SERIES) assertEquals("101",rule.activity.vm.playback.value!!.episode?.id)
            rule.runOnUiThread { rule.activity.vm.closePlayer(); rule.activity.vm.error.value=null }
        }
    }
}
