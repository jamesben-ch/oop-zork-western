package zork;

/** Thrown when the game does not know a command word. Dokument 04. */
public class UnknownCommandException extends Exception {

    public UnknownCommandException(String message) {
        super(message);
    }
}
