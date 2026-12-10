package it.roadpilot.car

import androidx.car.app.HostInfo
import androidx.car.app.validation.HostValidator
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoadPilotHostValidatorTest {
    @Test
    fun offlineDevPackageDoesNotRequestInternet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS)
        assertFalse(info.requestedPermissions.orEmpty().contains(android.Manifest.permission.INTERNET))
        assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(android.Manifest.permission.INTERNET))
    }

    @Test
    fun rejectsAnUnknownHostWithoutOpeningTheService() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val validator = roadPilotHostValidator(context)
        assertNotSame(HostValidator.ALLOW_ALL_HOSTS_VALIDATOR, validator)
        assertFalse(validator.isValidHost(HostInfo("invalid.roadpilot.untrusted", 11111)))
    }
}
