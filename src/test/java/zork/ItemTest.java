package zork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tag 8, Dokument 03: first own test class. */
class ItemTest {

    @Test
    void isCalledIgnoresCase() {
        Item hammer = new Item("Hammer", "Ein schwerer Hammer.", 1.0);

        assertTrue(hammer.isCalled("hammer"));
        assertTrue(hammer.isCalled("HAMMER"));
        assertFalse(hammer.isCalled("Hamme"));
    }

    @Test
    void keepsNameAndWeight() {
        Item key = new Item("Schlüssel", "Ein kleiner Schlüssel.", 0.1);

        assertEquals("Schlüssel", key.getName());
        assertEquals(0.1, key.getWeight(), 0.0001);
    }
}
