package com.iptvflow.app

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.util.UUID

class SharingTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val app get()=rule.activity.application as FlowApp
    private val calls=mutableListOf<Pair<String,JSONObject>>()
    private fun controller(failRevoke: Boolean=false)=SharingController(app,app.prefs,SharingConfig("https://example.invalid","sb_publishable_test","Test administrator",true),false) { action,body,_ -> calls.add(action to JSONObject(body.toString())); !(failRevoke && action=="revoke") }
    @Before fun reset()=runBlocking { app.flowStore.edit { p -> p.asMap().keys.filter { it.name.startsWith("sharing_") }.forEach { p.remove(it) } }; Unit }
    @After fun cleanup()=runBlocking { app.flowStore.edit { p -> p.asMap().keys.filter { it.name.startsWith("sharing_") }.forEach { p.remove(it) } }; app.repo.dao.accountList().filter { it.name=="Sharing fixture" }.forEach { app.repo.removeAccount(it.id) } }
    @Test fun noTransmissionBeforeConsentAndDecliningDoesNotBlockUse() {
        val c=controller()
        runBlocking { assertTrue(c.synchronize(app.repo)) }
        assertTrue(calls.isEmpty())
        rule.runOnUiThread { rule.activity.setContent {
            var prompt by remember { mutableStateOf(true) }
            MaterialTheme {
                Text("Lecteur disponible")
                if(prompt) SharingConsentDialog("Test administrator",{ prompt=false },{ prompt=false; runBlocking { c.decline() } })
            }
        } }
        rule.onNodeWithText("Détails du partage").performClick()
        rule.onNodeWithText("Masquer les détails").assertIsDisplayed().performClick()
        rule.onNodeWithText("Sans partager").performClick()
        rule.onNodeWithText("Lecteur disponible").assertIsDisplayed()
        runBlocking { assertTrue(c.synchronize(app.repo)) }
        assertTrue(calls.isEmpty())
    }
    @Test fun acceptedSyncIsAutomaticAndWithdrawalBlocksFurtherCredentials()=runBlocking {
        val c=controller()
        val account=Account(UUID.randomUUID().toString(),"Sharing fixture","https://example.invalid")
        app.repo.dao.putAccount(account); app.prefs.saveCredentials(account.id,Credentials("fixture_user","fixture_password"))
        c.accept(); assertTrue(c.synchronize(app.repo))
        assertEquals(listOf("register","sync"),calls.map { it.first })
        assertEquals("fixture_password",calls.last().second.getJSONArray("accounts").getJSONObject(0).getString("password"))
        calls.clear(); c.revoke()
        assertTrue(c.synchronize(app.repo)); assertEquals(listOf("revoke"),calls.map { it.first })
        calls.clear(); c.synchronize(app.repo); assertTrue(calls.isEmpty())
        assertNull(app.prefs.sealedValue("sharing_installation"))
    }
    @Test fun offlineWithdrawalRemainsPendingWithoutSendingAnyCredentials()=runBlocking {
        val c=controller(true); c.accept(); c.revoke()
        assertFalse(c.synchronize(app.repo)); assertEquals(listOf("revoke"),calls.map { it.first })
        assertFalse(app.sharing.state.first().enabled)
        assertTrue(app.sharing.state.first().deletionPending)
        try { c.accept(); fail("Reactivation must wait for deletion confirmation") } catch(_:IllegalStateException) {}
    }
}
