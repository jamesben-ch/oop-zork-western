package zork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;

/** Tag 8, Dokument 03: Lamp and Note behind the interface Usable. */
class UsableTest {

    @Test
    void lampSwitchesOnAndOff() {
        Lamp lamp = new Lamp("Lampe", "Eine Öllampe.", 0.5);

        assertEquals("Die Lampe leuchtet.", lamp.use());
        assertTrue(lamp.isOn());
        assertEquals("Die Lampe ist aus.", lamp.use());
        assertFalse(lamp.isOn());
    }

    @Test
    void noteShowsItsText() {
        Usable note = new Note("Zettel", "Ein Zettel.", 0.01, "Geh nach Westen.");

        assertEquals("Auf dem Zettel steht: «Geh nach Westen.»", note.use());
    }

    @Test
    void listOfUsablesWorksForBothClasses() {
        ArrayList<Usable> things = new ArrayList<>();
        things.add(new Lamp("Lampe", "Eine Öllampe.", 0.5));
        things.add(new Note("Zettel", "Ein Zettel.", 0.01, "Hallo"));

        assertEquals("Die Lampe leuchtet.", things.get(0).use());
        assertEquals("Auf dem Zettel steht: «Hallo»", things.get(1).use());
    }
}
