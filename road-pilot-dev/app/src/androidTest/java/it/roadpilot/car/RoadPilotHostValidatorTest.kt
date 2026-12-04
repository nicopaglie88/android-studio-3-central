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
    fun rejectsAnUnknownHostWithoutOpeningTheService() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val validator = roadPilotHostValidator(context)
        assertNotSame(HostValidator.ALLOW_ALL_HOSTS_VALIDATOR, validator)
        assertFalse(validator.isValidHost(HostInfo("invalid.roadpilot.untrusted", 11111)))
    }
}
