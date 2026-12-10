package com.psyberition.indexium.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ContactCallsTest {
    @Test fun grantedCallPermissionPlacesTheCallDirectly() {
        assertEquals(CallStep.PlaceDirect, ContactCalls.onTap(callPermissionGranted = true))
    }

    @Test fun missingCallPermissionAsksForItFirst() {
        assertEquals(CallStep.RequestPermission, ContactCalls.onTap(callPermissionGranted = false))
    }

    @Test fun allowingThePermissionPlacesTheCallDirectly() {
        assertEquals(CallStep.PlaceDirect, ContactCalls.afterPermissionResult(granted = true))
    }

    @Test fun denyingThePermissionFallsBackToTheDialer() {
        assertEquals(CallStep.OpenDialer, ContactCalls.afterPermissionResult(granted = false))
    }
}
