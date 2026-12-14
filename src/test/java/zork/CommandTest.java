package zork;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CommandTest {

    @Test
    void parsesCommandWithArgument() {
        Command command = new Command("go north");

        assertEquals(CommandWord.GO, command.getCommandWord());
        assertEquals("north", command.getArgument());
    }

    @Test
    void unknownWordGivesUnknownCommand() {
        assertEquals(CommandWord.UNKNOWN, new Command("tanze").getCommandWord());
    }

    @Test
    void emptyLineGivesUnknownCommandWithoutArgument() {
        Command command = new Command("   ");

        assertEquals(CommandWord.UNKNOWN, command.getCommandWord());
        assertFalse(command.hasArgument());
    }

    @Test
    void directionKnowsItsOpposite() {
        for (Direction direction : Direction.values()) {
            assertEquals(direction, direction.opposite().opposite());
        }
        assertEquals(Direction.WEST, new Command("go WEST").getDirection());
    }

    @Test
    void unknownDirectionGivesNull() {
        assertNull(new Command("go up").getDirection());
        assertNull(new Command("go").getDirection());
    }

    // ---- Tag 8, Dokument 04: Äquivalenzklassen für die Eingabe ----

    @Test
    void upperCaseCommandIsKnown() {
        assertEquals(CommandWord.GO, new Command("GO north").getCommandWord());
    }

    @Test
    void extraSpacesAreIgnored() {
        Command command = new Command("  take   hammer  ");

        assertEquals(CommandWord.TAKE, command.getCommandWord());
        assertEquals("hammer", command.getArgument());
    }

    @Test
    void knownCommandDoesNotThrow() {
        assertDoesNotThrow(() -> new Command("look").checkKnown());
    }

    @Test
    void unknownCommandThrows() {
        UnknownCommandException e = assertThrows(UnknownCommandException.class,
                () -> new Command("tanze").checkKnown());

        assertEquals("Das verstehe ich nicht: tanze", e.getMessage());
    }

    @Test
    void emptyLineThrows() {
        assertThrows(UnknownCommandException.class, () -> new Command("").checkKnown());
    }
}
