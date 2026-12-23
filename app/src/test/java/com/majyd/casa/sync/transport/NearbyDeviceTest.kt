package com.majyd.casa.sync.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyDeviceTest {
    @Test
    fun pairingCandidatesMustHaveAResolvedRemoteIdentityAndHost() {
        val local = device("device-a")
        val remote = device("device-b")
        val unresolved = device("device-c").copy(host = "")
        val missingId = device("device-d").copy(deviceId = null)

        assertFalse(local.isRemoteFrom("device-a"))
        assertTrue(remote.isRemoteFrom("device-a"))
        assertFalse(unresolved.isRemoteFrom("device-a"))
        assertFalse(missingId.isRemoteFrom("device-a"))
    }

    private fun device(id: String) = NearbyDevice(
        serviceName = "Casa-test-$id",
        host = "192.0.2.1",
        port = 45678,
        householdId = "home-test",
        deviceId = id,
    )
}
