package zork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/** Tag 8, Dokument 03: items in a room and changing rooms. */
class InventoryTest {

    @Test
    void newRoomHasNoItems() {
        Room hall = new Room("Halle", "in der Halle", "campus");

        assertEquals("", hall.itemsAsText());
    }

    @Test
    void sameItemIsAddedOnlyOnce() {
        Room hall = new Room("Halle", "in der Halle", "campus");
        Item hammer = new Item("Hammer", "Ein Hammer.", 1.0);

        hall.addItem(hammer);
        hall.addItem(hammer);

        assertEquals("Hammer", hall.itemsAsText());
    }

    @Test
    void itemsAreListedInOrder() {
        Room hall = new Room("Halle", "in der Halle", "campus");
        hall.addItem(new Item("Hammer", "Ein Hammer.", 1.0));
        hall.addItem(new Item("Schlüssel", "Ein Schlüssel.", 0.1));

        assertEquals("Hammer, Schlüssel", hall.itemsAsText());
    }

    @Test
    void removedItemIsGone() {
        Room hall = new Room("Halle", "in der Halle", "campus");
        Item hammer = new Item("Hammer", "Ein Hammer.", 1.0);
        hall.addItem(hammer);

        hall.removeItem(hammer);

        assertNull(hall.findItem("Hammer"));
    }

    @Test
    void walkingThereAndBackEndsInStartRoom() {
        Room campus = new Room("Campus", "auf dem Campus", "campus");
        Room tavern = new Room("Taverne", "in der Taverne", "tavern");
        campus.connect(Direction.WEST, tavern);

        Room there = campus.getExit(Direction.WEST);
        Room back = there.getExit(Direction.WEST.opposite());

        assertSame(tavern, there);
        assertSame(campus, back);
    }
}
