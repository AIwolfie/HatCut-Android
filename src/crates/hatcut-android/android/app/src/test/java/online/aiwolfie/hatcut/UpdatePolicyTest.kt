package online.aiwolfie.hatcut

import online.aiwolfie.hatcut.ui.home.shouldOfferUpdate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {
    @Test fun dismissedVersionWaitsOneDay() {
        assertFalse(shouldOfferUpdate(4022, 4022, 1, 86_400_000, false))
        assertTrue(shouldOfferUpdate(4022, 4022, 1, 86_400_001, false))
    }

    @Test fun newReleaseAndManualChecksBypassDelay() {
        assertTrue(shouldOfferUpdate(4032, 4022, 100, 101, false))
        assertTrue(shouldOfferUpdate(4022, 4022, 100, 101, true))
    }

    @Test fun clockCorrectionDoesNotSuppressUpdates() {
        assertTrue(shouldOfferUpdate(4022, 4022, 100, 1, false))
    }
}
