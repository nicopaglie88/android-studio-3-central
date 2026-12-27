package it.evoluzione.app.dev

import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeppScaleWeightReaderTest {
    @Test fun requiresExactZeppOriginAndRejectsOtherNamedDevices() {
        val auto = Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED
        assertTrue(ZeppScaleWeightReader.verifiedOrigin("com.huami.watch.hmwatchmanager", Device.TYPE_SCALE, auto))
        assertFalse(ZeppScaleWeightReader.verifiedOrigin("com.huami.watch.hmwatchmanager.other", Device.TYPE_SCALE, auto))
        assertFalse(ZeppScaleWeightReader.verifiedOrigin("com.fitbit.FitbitMobile", Device.TYPE_SCALE, auto))
        assertTrue(ZeppScaleWeightReader.verifiedOrigin("com.huami.watch.hmwatchmanager", null, auto))
        assertFalse(ZeppScaleWeightReader.verifiedOrigin("com.huami.watch.hmwatchmanager", Device.TYPE_WATCH, auto))
    }

    @Test fun rejectsManualButAcceptsZeppImportsWithoutHardwareMetadata() {
        val origin = "com.huami.watch.hmwatchmanager"
        assertFalse(ZeppScaleWeightReader.verifiedOrigin(origin, Device.TYPE_SCALE, Metadata.RECORDING_METHOD_MANUAL_ENTRY))
        assertTrue(ZeppScaleWeightReader.verifiedOrigin(origin, Device.TYPE_UNKNOWN, Metadata.RECORDING_METHOD_UNKNOWN))
        assertFalse(ZeppScaleWeightReader.verifiedOrigin(origin, null, Metadata.RECORDING_METHOD_MANUAL_ENTRY))
        assertFalse(ZeppScaleWeightReader.verifiedOrigin(origin, Device.TYPE_PHONE, Metadata.RECORDING_METHOD_UNKNOWN))
        assertTrue(ZeppScaleWeightReader.verifiedOrigin(origin, Device.TYPE_SCALE, Metadata.RECORDING_METHOD_ACTIVELY_RECORDED))
    }
}
