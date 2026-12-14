package zork;


public class Command {

    private final CommandWord commandWord;
    private final String argument;
    private final String line;   // Tag 8: for the message of UnknownCommandException

    /** Splits a line like "go north" into command word and argument. */
    public Command(String line) {
        this.line = line;
        String[] words = line.trim().split("\\s+");
        commandWord = findCommandWord(words[0]);
        if (words.length > 1) {
            argument = words[1];
        } else {
            argument = null;
        }
    }

    public CommandWord getCommandWord() {
        return commandWord;
    }

    public String getArgument() {
        return argument;
    }

    public boolean hasArgument() {
        return argument != null;
    }

    /** The direction named in the argument, e.g. EAST for "go east". Returns null if there is no such direction. */
    public Direction getDirection() {
        for (Direction direction : Direction.values()) {
            if (direction.getWord().equalsIgnoreCase(argument)) {
                return direction;
            }
        }
        return null;
    }

    /** Tag 8, Dokument 04: throws an exception if the game does not know the command word. */
    public void checkKnown() throws UnknownCommandException {
        if (commandWord == CommandWord.UNKNOWN) {
            throw new UnknownCommandException("Das verstehe ich nicht: " + line.trim());
        }
    }

    /** Finds the command word for an input like "go". Returns UNKNOWN if the game does not know the word. */
    private CommandWord findCommandWord(String word) {
        for (CommandWord candidate : CommandWord.values()) {
            if (candidate != CommandWord.UNKNOWN && candidate.getWord().equalsIgnoreCase(word)) {
                return candidate;
            }
        }
        return CommandWord.UNKNOWN;
    }
}
