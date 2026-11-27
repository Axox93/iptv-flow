package com.iptvflow.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var provider: ProviderFixture
    private lateinit var repo: Repository
    private var account: Account?=null
    @Before fun setup() { provider=ProviderFixture(); repo=(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FlowApp).repo }
    @After fun cleanup() = runBlocking { account?.let { repo.removeAccount(it.id) }; repo.prefs.removePin(); provider.close() }
    private suspend fun login(): Account = repo.login("Test uniquement",provider.url,"test_user","test_secret_827").also { account=it; repo.refresh(it) }
    @Test fun refreshPreservesOverridesAndFiltersNewGroupsAtomically() = runBlocking {
        val a=login()
        repo.saveRule(GroupRule(a.id,"FILM","FR","XXX",true),true)
        repo.setGroup(a.id,"FILM","1") { it.copy(alias="Mes films",rank=17,pinned=true) }
        provider.newGroups=true; repo.refresh(a)
        val groups=repo.dao.groups(a.id,"FILM").associateBy { it.id }
        assertTrue(groups["1"]!!.visible); assertFalse(groups["2"]!!.visible); assertFalse(groups["3"]!!.visible); assertTrue(groups["4"]!!.visible); assertFalse(groups["5"]!!.visible)
        val row=repo.dao.groupRows(a.id,"FILM").first().first()
        assertEquals("Mes films",row.name); assertTrue(row.pinned); assertEquals(17,row.rank)
        assertTrue(repo.dao.groups(a.id,"TV").first { it.id=="2" }.visible)
        assertTrue(repo.dao.search(a.id,"English").none { it.kind=="FILM" })
        assertEquals("Film français",repo.dao.indexedSearch(a.id,"\"franç*\"").first { it.kind=="FILM" }.title)
        provider.failCatalog=true
        try { repo.refresh(a); fail("Expected provider error") } catch(_:ProviderException) {}
        assertEquals(5,repo.dao.groups(a.id,"FILM").size)
        assertEquals("Mes films",repo.dao.groupRows(a.id,"FILM").first().first().name)
        repo.bulk(a.id,"FILM",setOf("2"),true); assertTrue(repo.dao.groups(a.id,"FILM").first { it.id=="2" }.visible)
        repo.bulk(a.id,"FILM",setOf("2"),null); assertFalse(repo.dao.groups(a.id,"FILM").first { it.id=="2" }.visible)
    }
    @Test fun encryptedCredentialsAndPreferenceRoundtrip() = runBlocking {
        val a=login(); assertEquals("test_secret_827",repo.prefs.credentials(a.id).password)
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val file=java.io.File(context.filesDir,"datastore/flow_private.preferences_pb")
        assertFalse(file.readText().contains("test_secret_827"))
        repo.saveRule(GroupRule(a.id,"TV","FR","XXX",true),true)
        repo.setGroup(a.id,"TV","1") { it.copy(alias="Mon groupe",pinned=true) }
        val backup=repo.exportPreferences(a.id)
        assertFalse(backup.contains("test_secret_827")); assertFalse(backup.contains("test_user")); assertFalse(backup.contains(a.server))
        repo.setGroup(a.id,"TV","1") { it.copy(alias="Autre") }; repo.importPreferences(a.id,backup)
        assertEquals("Mon groupe",repo.dao.groupRows(a.id,"TV").first().first().name)
        repo.prefs.setPin("1234"); assertTrue(repo.prefs.checkPin("1234")); assertFalse(repo.prefs.checkPin("9999"))
    }
    @Test fun detailsEpgProgressAndStreamConstruction() = runBlocking {
        val a=login(); val cred=repo.prefs.credentials(a.id)
        val series=repo.dao.content(a.id,"SERIES","100")!!
        val detail=repo.api.detail(a,cred,series); assertEquals(2,detail.episodes.size); assertEquals(1,detail.episodes[0].season)
        val req=PlayRequest(series,detail.episodes[0]); assertTrue(repo.api.stream(a,cred,req).endsWith("/series/test_user/test_secret_827/101.mp4"))
        repo.favorite(series); repo.record(req,57_000,60_000)
        val saved=repo.dao.watch(a.id,"SERIES","100")!!; assertTrue(saved.favorite); assertTrue(saved.watched); assertEquals("101",saved.episode)
        assertTrue(repo.dao.episodes(a.id,"100").first().first().watched)
        val epg=repo.api.epg(a,cred,"1"); assertEquals("Journal",epg[0].title); assertEquals(1700000000000,epg[0].start)
        repo.dao.clearHistory(a.id); assertTrue(repo.dao.watch(a.id,"SERIES","100")!!.favorite); assertEquals(0L,repo.dao.watch(a.id,"SERIES","100")!!.time)
    }
}
