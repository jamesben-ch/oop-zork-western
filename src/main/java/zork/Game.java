package zork;

import engine.World;

import java.util.ArrayList;

public class Game {

    private final World world;
    private final Player player = new Player();

    private final Room campus = new Room("Campus", "draussen vor dem G-Block", "campus");
    private final Room lectureHall = new Room("Hörsaal", "im Hörsaal im A-Block", "lecture-hall");
    private final Room tavern = new Room("Taverne", "in der Seepferdchen-Taverne", "tavern");
    private final Room gBlock = new Room("G-Block", "im G-Block", "g-block");
    private final Room office = new Room("Sekretariat", "im Sekretariat der Informatik", "office");

    private final ArrayList<Room> rooms = new ArrayList<>();   // Aufgabe 5: für die Karte

    public Game(World world) {
        this.world = world;
        connectRooms();
        tavern.markAsGoal();                                    // Aufgabe 3
        rooms.add(campus);                                      // Aufgabe 5
        rooms.add(lectureHall);
        rooms.add(tavern);
        rooms.add(gBlock);
        rooms.add(office);
        world.add(player, 6, 6);
        placeItem(new Item("Hammer", "Ein schwerer Hammer mit Holzgriff.", 1.0), lectureHall, 4, 7);    // Aufgabe 6/7
        placeItem(new Item("Schlüssel", "Ein kleiner Messingschlüssel.", 0.1), office, 9, 7);
        placeItem(new Food("Apfel", "Ein roter Apfel.", 0.2, 10), campus, 9, 4);                        // Tag 8
        placeItem(new Lamp("Lampe", "Eine alte Öllampe.", 0.5), gBlock, 3, 7);                          // Tag 8
        placeItem(new Note("Zettel", "Ein zerknitterter Zettel.", 0.01, "Die Taverne liegt im Westen."), lectureHall, 8, 4);   // Tag 8
    }

    /** Shows the welcome text, switches on the chat and puts the player into the first room. */
    public void start() {
        world.onCommand(this::execute);   // every line typed into the chat goes to execute(...)
        world.print("Willkommen bei Zork! Finde den Weg in die Taverne.");
        world.print("Tippe «help», wenn du nicht weiterweisst.");
        player.startIn(campus);
    }

    private void connectRooms() {
        campus.connect(Direction.EAST, lectureHall);
        campus.connect(Direction.WEST, tavern);
        campus.connect(Direction.SOUTH, gBlock);
        gBlock.connect(Direction.EAST, office);
    }

    /** Aufgabe 6: puts the item into the room on the field (x, y). It is only visible while the player is there. */
    private void placeItem(Item item, Room room, int x, int y) {
        world.add(item, x, y);
        world.remove(item);   // the item keeps its field, room.showItems(...) brings it back
        room.addItem(item);
    }

    /** Executes one line typed into the chat, e.g. "go north". */
    public void execute(String line) {
        Command command = new Command(line);
        try {                                         // Tag 8, Dokument 04
            command.checkKnown();
        } catch (UnknownCommandException e) {
            world.print(e.getMessage() + ". Tippe «help».");
            return;
        }
        switch (command.getCommandWord()) {
            case GO -> go(command);
            case LOOK -> player.look();
            case HELP -> showHelp();
            case BACK -> player.goBack();             // Aufgabe 4
            case MAP -> showMap();                    // Aufgabe 5
            case TAKE -> take(command);               // Aufgabe 7
            case DROP -> drop(command);               // Aufgabe 7
            case INVENTORY -> player.showBackpack();  // Aufgabe 7
            case EAT -> eat(command);                 // Tag 8
            case USE -> use(command);                 // Tag 8
            case UNKNOWN -> world.print("Das verstehe ich nicht. Tippe «help».");   // kommt dank checkKnown() nicht mehr vor
        }
    }

    private void go(Command command) {
        if (!command.hasArgument()) {
            world.print("Wohin? Zum Beispiel: go north");
            return;
        }
        Direction direction = command.getDirection();
        if (direction == null) {
            world.print("Diese Richtung kenne ich nicht: north, east, south, west");
            return;
        }
        player.go(direction);
    }

    private void showHelp() {
        String text = "Befehle:";
        for (CommandWord commandWord : CommandWord.values()) {
            if (commandWord != CommandWord.UNKNOWN) {
                text = text + " " + commandWord.getWord();
            }
        }
        world.print(text);
        world.print("Richtungen: north, east, south, west – z.B. go east");
    }

    /** Aufgabe 5: all rooms with their exits and items, the current room is marked. */
    private void showMap() {
        world.print("Karte:");
        for (Room room : rooms) {
            String line = "  " + room.getName() + " – Ausgänge: " + room.exitsAsText();
            if (!room.itemsAsText().isEmpty()) {
                line = line + " – Gegenstände: " + room.itemsAsText();
            }
            if (room == player.getCurrentRoom()) {
                line = line + "  ◀ Du bist hier";
            }
            world.print(line);
        }
    }

    /** Aufgabe 7.1 */
    private void take(Command command) {
        if (!command.hasArgument()) {
            world.print("Was möchtest du nehmen? Zum Beispiel: take hammer");
            return;
        }
        Item item = player.getCurrentRoom().findItem(command.getArgument());
        if (item == null) {
            world.print("«" + command.getArgument() + "» liegt hier nicht.");
            return;
        }
        player.take(item);
    }

    /** Tag 8 */
    private void eat(Command command) {
        if (!command.hasArgument()) {
            world.print("Was möchtest du essen? Zum Beispiel: eat apfel");
            return;
        }
        player.eat(command.getArgument());
    }

    /** Tag 8 */
    private void use(Command command) {
        if (!command.hasArgument()) {
            world.print("Was möchtest du benutzen? Zum Beispiel: use lampe");
            return;
        }
        player.use(command.getArgument());
    }

    /** Aufgabe 7.1 */
    private void drop(Command command) {
        if (!command.hasArgument()) {
            world.print("Was möchtest du ablegen? Zum Beispiel: drop hammer");
            return;
        }
        player.drop(command.getArgument());
    }
}
