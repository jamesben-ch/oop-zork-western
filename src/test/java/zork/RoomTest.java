package zork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class RoomTest {

    @Test
    void connectSetsBothDirections() {
        Room hall = new Room("Halle", "in der Halle", "campus");
        Room kitchen = new Room("Küche", "in der Küche", "office");

        hall.connect(Direction.EAST, kitchen);

        assertEquals(kitchen, hall.getExit(Direction.EAST));
        assertEquals(hall, kitchen.getExit(Direction.WEST));
    }

    @Test
    void roomWithoutExitHasNoNeighbour() {
        Room hall = new Room("Halle", "in der Halle", "campus");

        assertFalse(hall.hasExit(Direction.NORTH));
    }

    @Test
    void directionToFindsTheWayBack() {
        Room hall = new Room("Halle", "in der Halle", "campus");
        Room kitchen = new Room("Küche", "in der Küche", "office");
        hall.connect(Direction.SOUTH, kitchen);

        assertEquals(Direction.NORTH, kitchen.directionTo(hall));
    }

    @Test
    void exitsAreListedInFixedOrder() {
        Room hall = new Room("Halle", "in der Halle", "campus");
        hall.connect(Direction.WEST, new Room("A", "a", "campus"));
        hall.connect(Direction.NORTH, new Room("B", "b", "campus"));

        assertEquals("north, west", hall.exitsAsText());
    }

    @Test
    void findItemIgnoresCase() {
        Room hall = new Room("Halle", "in der Halle", "campus");
        hall.addItem(new Item("Lampe", "Eine Öllampe.", 0.5));

        assertNotNull(hall.findItem("lampe"));
        assertNull(hall.findItem("Schwert"));
    }
}
