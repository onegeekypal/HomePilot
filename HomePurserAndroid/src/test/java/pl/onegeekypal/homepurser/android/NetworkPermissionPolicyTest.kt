package pl.onegeekypal.homepurser.android

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NetworkPermissionPolicyTest {
    @Test fun oldAndroidNeverRequestsTheNewPermission() {
        for (sdk in 30..36) assertFalse(needsLocalNetworkPermission(sdk, false))
    }

    @Test fun android17BlocksUntilPermissionIsGranted() {
        assertTrue(needsLocalNetworkPermission(37, false))
        assertFalse(needsLocalNetworkPermission(37, true))
    }

    @Test fun revokedPermissionClosesTheGateAgain() {
        assertFalse(needsLocalNetworkPermission(37, true))
        assertTrue(needsLocalNetworkPermission(37, false))
    }
}
