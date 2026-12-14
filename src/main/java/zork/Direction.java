package zork;

public enum Direction {

    NORTH("north", 6, 5),
    EAST("east", 11, 6),
    SOUTH("south", 6, 7),
    WEST("west", 1, 6);

    private final String word;   // what the player types
    private final int doorX;
    private final int doorY;

    Direction(String word, int doorX, int doorY) {
        this.word = word;
        this.doorX = doorX;
        this.doorY = doorY;
    }

    public String getWord() {
        return word;
    }

    public int getDoorX() {
        return doorX;
    }

    public int getDoorY() {
        return doorY;
    }

    public Direction opposite() {
        return switch (this) {
            case NORTH -> SOUTH;
            case EAST -> WEST;
            case SOUTH -> NORTH;
            case WEST -> EAST;
        };
    }
}
