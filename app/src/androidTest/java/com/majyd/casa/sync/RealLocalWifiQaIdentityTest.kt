package com.majyd.casa.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Emits only QA household/device identifiers so a host bridge can be configured explicitly. */
@RunWith(AndroidJUnit4::class)
class RealLocalWifiQaIdentityTest {
    @Test
    fun printsSyntheticPeerIdentifiersWhenExplicitlyEnabled() = runTest {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("casa_qa_identity") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = EntryPointAccessors.fromApplication(context, SyncAppEntryPoint::class.java)
        val device = entryPoint.deviceManager().ensureDevice()
        assertFalse(device.deviceId.isBlank())
        assertFalse(device.householdId.isBlank())
        println("ARC03_QA_IDENTITY deviceId=${device.deviceId} householdId=${device.householdId}")
    }
}
