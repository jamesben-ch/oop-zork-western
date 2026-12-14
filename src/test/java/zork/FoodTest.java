package zork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Tag 8: Dokument 03 (eat, getEnergy) and Dokument 04 (test first: limits 0 and 100). */
class FoodTest {

    @Test
    void appleGivesItsEnergy() {
        Edible apple = new Food("Apfel", "Ein roter Apfel.", 0.2, 10);

        assertEquals(10, apple.getEnergy());
        assertEquals("Mmh, Apfel!", apple.eat());
    }

    // ---- Dokument 04: Äquivalenzklassen und Grenzwerte ----

    @Test
    void energyZeroIsAllowed() {
        assertEquals(0, new Food("Wasser", "Ein Glas Wasser.", 0.3, 0).getEnergy());
    }

    @Test
    void energyHundredIsAllowed() {
        assertEquals(100, new Food("Kuchen", "Ein ganzer Kuchen.", 0.8, 100).getEnergy());
    }

    @Test
    void negativeEnergyIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Food("Pilz", "Ein giftiger Pilz.", 0.1, -1));
    }

    @Test
    void energyAboveHundredIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Food("Zaubertrank", "Ein Zaubertrank.", 0.1, 101));

        assertEquals("Energie muss zwischen 0 und 100 liegen: 101", e.getMessage());
    }
}
