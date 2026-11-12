package ro.tnote.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.tnote.app.domain.security.PinHasher

class PinHasherTest {
    @Test fun roundTrip() {
        val h = PinHasher.hash("1234")
        assertTrue(PinHasher.verify("1234", h))
        assertFalse(PinHasher.verify("1235", h))
        assertFalse(PinHasher.verify("1234", null))
        assertFalse(PinHasher.verify("1234", "garbage"))
    }

    @Test fun saltMakesHashesDiffer() {
        assertNotEquals(PinHasher.hash("1234"), PinHasher.hash("1234"))
    }
}
