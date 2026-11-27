package com.iptvflow.app

import org.junit.Assert.*
import org.junit.Test

class GroupFilterTest {
    private fun rule(include: String="FR,FRENCH,VOSTFR,MULTI",exclude: String="ADULT,XXX",only: Boolean=true) = GroupRule("a","TV",include,exclude,only)
    @Test fun frenchAndMultiAreKept() { listOf("FR | Action","french comedy","VOSTFR | Drama","MULTI UHD").forEach { assertTrue(it,GroupFilter.visible(it,rule(),null)) } }
    @Test fun foreignGroupsAreHidden() { listOf("EN | Movies","AR | Films","ES | Cinema").forEach { assertFalse(it,GroupFilter.visible(it,rule(),null)) } }
    @Test fun excludeWinsOverInclude() { assertFalse(GroupFilter.visible("FR | ADULT",rule(),null)); assertFalse(GroupFilter.visible("FR | xxx",rule(),null)) }
    @Test fun localOverrideIsReversible() { assertTrue(GroupFilter.visible("EN | Movies",rule(),true)); assertFalse(GroupFilter.visible("FR | Cinema",rule(),false)); assertFalse(GroupFilter.visible("EN | Movies",rule(),null)) }
    @Test fun emptyFilterDoesNotHideEverything() { assertTrue(GroupFilter.visible("FR | Action",rule(include=""),null)) }
    @Test fun accentsAndCaseAreNormalized() { assertTrue(GroupFilter.visible("FR | Comédie",rule(include="comedie"),null)) }
    @Test fun exclusionWorksWithoutInclusionMode() { assertFalse(GroupFilter.visible("EN | adult",rule(only=false),null)); assertTrue(GroupFilter.visible("EN | Movies",rule(only=false),null)) }
    @Test fun rulesAreIndependentOfCategory() { val tv=rule(include="FR"); val film=GroupRule("a","FILM","EN","",true); assertFalse(GroupFilter.visible("EN | Movies",tv,null)); assertTrue(GroupFilter.visible("EN | Movies",film,null)) }
    @Test fun separatorsAndWhitespace() { assertEquals(listOf("FR","FRENCH","MULTI"),GroupFilter.words(" FR ; french\nMULTI,,")) }
    @Test fun searchMetacharactersAreLiteral() { assertEquals("50\\%\\_\\\\",FlowViewModel.escapeLike("50%_\\")) }
    @Test fun adultDetection() { assertTrue(GroupFilter.adult("FR | XXX")); assertFalse(GroupFilter.adult("FR | Cinéma")) }
    @Test fun serverValidation() { assertEquals("http://example.com:8080",Xtream.server("example.com:8080/")); assertEquals("https://example.com/base",Xtream.server("https://example.com/base/player_api.php")); assertEquals("a%20b%2Fc",Xtream.enc("a b/c")) }
    @Test fun embeddedCredentialsRejected() { try { Xtream.server("https://secret:pass@example.com"); fail() } catch(_:IllegalArgumentException) {} }
}
