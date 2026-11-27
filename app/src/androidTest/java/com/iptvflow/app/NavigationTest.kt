@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package com.iptvflow.app

import android.content.pm.ActivityInfo
import androidx.activity.compose.setContent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
}
