package zork;

import engine.Figure;

import java.util.ArrayList;


public class Player extends Figure {

    private final double maxWeight = 1.0;   // kg, Aufgabe 7.2

    String name = "Alex";
    Room currentRoom;
    ArrayList<Room> previousRooms = new ArrayList<>();   // Aufgabe 4: the last room is at the end
    ArrayList<Item> backpack = new ArrayList<>();        // Aufgabe 7.1
    int energy = 50;                                     // Tag 8, Dokument 02

    /** Starts the game in this room: picture of the room appears. */
    void startIn(Room room) {
        currentRoom = room;
        getWorld().setBackground(room.getBackground());
        room.showItems(getWorld());   // Aufgabe 6
        look();
    }

    /** Walks to the door in this direction and through it into the next room. */
    void go(Direction direction) {
        if (!currentRoom.hasExit(direction)) {
            say("Dort gibt es keine Tür.");
            return;
        }
        previousRooms.add(currentRoom);   // Aufgabe 4: remember where we come from
        walkThrough(direction);
    }

    void look() {
        String text = "Ich bin " + currentRoom.getDescription() + ". ";
        String items = currentRoom.itemsAsText();   // Aufgabe 6
        if (!items.isEmpty()) {
            text = text + "Hier liegt: " + items + ". ";
        }
        say(text + "Ausgänge: " + currentRoom.exitsAsText());
    }

    Room getCurrentRoom() {
        return currentRoom;
    }

    /** Walks field by field to the target: first horizontally, then vertically. */
    void walkTo(int targetX, int targetY) {
        while (getX() < targetX) {
            moveRight();
        }
        while (getX() > targetX) {
            moveLeft();
        }
        while (getY() < targetY) {
            moveDown();
        }
        while (getY() > targetY) {
            moveUp();
        }
    }

    // ---- Aufgabe 4: back ----

    /** Goes back into the room you came from. */
    void goBack() {
        if (previousRooms.isEmpty()) {
            say("Ich war noch nirgends.");
            return;
        }
        Room previous = previousRooms.remove(previousRooms.size() - 1);   // take the last one out
        Direction direction = currentRoom.directionTo(previous);
        walkThrough(direction);
    }

    // ---- Aufgabe 7.1: Rucksack ----

    /** Walks to the item, picks it up and puts it into the backpack. */
    void take(Item item) {
        if (backpackWeight() + item.getWeight() > maxWeight) {   // Aufgabe 7.2
            say(item.getName() + " ist zu schwer. Ich trage schon " + backpackWeight()
                + " kg, mehr als " + maxWeight + " kg geht nicht.");
            return;
        }
        walkTo(item.getX(), item.getY());
        currentRoom.removeItem(item);
        getWorld().remove(item);
        backpack.add(item);
        say(item.getName() + " ist jetzt im Rucksack.");
    }

    /** Puts the item with this name down where the player stands. */
    void drop(String itemName) {
        Item item = findInBackpack(itemName);
        if (item == null) {
            say("Das habe ich nicht im Rucksack.");
            return;
        }
        backpack.remove(item);
        getWorld().add(item, getX(), getY());
        currentRoom.addItem(item);
        say(item.getName() + " liegt jetzt hier.");
    }

    void showBackpack() {
        if (backpack.isEmpty()) {
            say("Mein Rucksack ist leer.");
            return;
        }
        String text = "Im Rucksack:";
        for (Item item : backpack) {
            text = text + " " + item.getName() + " (" + item.getWeight() + " kg)";
        }
        say(text + " – zusammen " + backpackWeight() + " kg");
    }

    /** Aufgabe 7.2: total weight of all items in the backpack. */
    double backpackWeight() {
        double sum = 0;
        for (Item item : backpack) {
            sum = sum + item.getWeight();
        }
        return sum;
    }

    // ---- Tag 8, Dokument 02: Interfaces Edible und Usable ----

    /** Eats the item with this name from the backpack, if it is Edible. */
    void eat(String itemName) {
        Item item = findInBackpack(itemName);
        if (item == null) {
            say("Das habe ich nicht im Rucksack.");
            return;
        }
        if (item instanceof Edible food) {
            backpack.remove(item);
            energy = energy + food.getEnergy();
            say(food.eat() + " Energie: " + energy);
        } else {
            say(item.getName() + " kann man nicht essen.");
        }
    }

    /** Uses the item with this name from the backpack, if it is Usable. */
    void use(String itemName) {
        Item item = findInBackpack(itemName);
        if (item == null) {
            say("Das habe ich nicht im Rucksack.");
            return;
        }
        if (item instanceof Usable usable) {
            say(usable.use());
        } else {
            say("Mit " + item.getName() + " kann ich nichts anfangen.");
        }
    }

    // private: helper methods, they do not appear as buttons in the inspector

    private Item findInBackpack(String itemName) {
        for (Item item : backpack) {
            if (item.isCalled(itemName)) {
                return item;
            }
        }
        return null;
    }

    private void walkThrough(Direction direction) {
        walkTo(direction.getDoorX(), direction.getDoorY());
        Room next = currentRoom.getExit(direction);
        currentRoom.hideItems(getWorld());   // Aufgabe 6
        currentRoom = next;
        getWorld().setBackground(next.getBackground());
        Direction entrance = direction.opposite();   // you come in through the opposite door
        jumpTo(entrance.getDoorX(), entrance.getDoorY());
        next.showItems(getWorld());          // Aufgabe 6
        if (next.isGoal()) {                 // Aufgabe 3
            say("Ich habe " + next.getName() + " erreicht. Gewonnen!");
        } else {
            look();
        }
    }
}
