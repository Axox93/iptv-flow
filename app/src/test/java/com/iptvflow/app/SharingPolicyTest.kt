package com.iptvflow.app
import org.junit.Assert.*
import org.junit.Test
class SharingPolicyTest {
    @Test fun noDefaultOrOutdatedAgreementEnablesSharing() {
        assertFalse(SharingState().enabled)
        assertFalse(SharingState("declined",100,false,0,SHARING_CONSENT_VERSION).enabled)
        assertFalse(SharingState("accepted",100,false,0,"old-policy").enabled)
        assertFalse(SharingState("accepted",100,true,0,SHARING_CONSENT_VERSION).enabled)
        assertTrue(SharingState("accepted",100,false,0,SHARING_CONSENT_VERSION).enabled)
    }
}
