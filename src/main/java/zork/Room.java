package zork;

import engine.World;

import java.util.ArrayList;
import java.util.HashMap;

public class Room {

    private final String name;          // e.g. "Hörsaal"
    private final String description;   // e.g. "im Hörsaal im A-Block"
    private final String background;    // picture images/backgrounds/<background>.png
    private final HashMap<Direction, Room> exits = new HashMap<>();
    private boolean goal;                                   // Aufgabe 3
    private final ArrayList<Item> items = new ArrayList<>();   // Aufgabe 6

    public Room(String name, String description, String background) {
        this.name = name;
        this.description = description;
        this.background = background;
    }

    /**
     * Connects this room with a neighbour in both directions.
     * Example: campus.connect(Direction.EAST, lectureHall) also sets lectureHall -> WEST -> campus.
     */
    public void connect(Direction direction, Room neighbour) {
        exits.put(direction, neighbour);
        neighbour.exits.put(direction.opposite(), this);
    }

    public boolean hasExit(Direction direction) {
        return exits.containsKey(direction);
    }

    public Room getExit(Direction direction) {
        return exits.get(direction);
    }

    /** The direction that leads to the neighbouring room, or null if it is not a neighbour. */
    public Direction directionTo(Room neighbour) {
        for (Direction direction : Direction.values()) {
            if (exits.get(direction) == neighbour) {
                return direction;
            }
        }
        return null;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getBackground() {
        return background;
    }

    public String exitsAsText() {
        StringBuilder text = new StringBuilder();
        for (Direction direction : Direction.values()) {
            if (exits.containsKey(direction)) {
                text.append(text.isEmpty() ? "" : ", ").append(direction.getWord());
            }
        }
        return text.toString();
    }

    @Override
    public String toString() {
        return name;
    }

    // ---- Aufgabe 3: Gewonnen ----

    public void markAsGoal() {
        goal = true;
    }

    public boolean isGoal() {
        return goal;
    }

    // ---- Aufgabe 6: Gegenstände in Räumen ----

    public void addItem(Item item) {
        if (!items.contains(item)) {
            items.add(item);
        }
    }

    public void removeItem(Item item) {
        items.remove(item);
    }

    /** The item with this name, or null if it does not lie here. */
    public Item findItem(String itemName) {
        for (Item item : items) {
            if (item.isCalled(itemName)) {
                return item;
            }
        }
        return null;
    }

    /** The names of all items, e.g. "Hammer, Schlüssel" (empty text if there are none). */
    public String itemsAsText() {
        String text = "";
        for (Item item : items) {
            if (!text.isEmpty()) {
                text = text + ", ";
            }
            text = text + item.getName();
        }
        return text;
    }

    /** Shows the items of this room in the world (when the player comes in). Given in the task. */
    public void showItems(World world) {
        for (Item item : items) {
            world.add(item, item.getX(), item.getY());
        }
    }

    /** Hides the items of this room (when the player leaves). They keep their place. Given in the task. */
    public void hideItems(World world) {
        for (Item item : items) {
            world.remove(item);
        }
    }
}
