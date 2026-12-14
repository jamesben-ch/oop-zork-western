package zork;

public enum CommandWord {

    GO("go"),
    LOOK("look"),
    HELP("help"),
    BACK("back"),             // Aufgabe 4
    MAP("map"),               // Aufgabe 5
    TAKE("take"),             // Aufgabe 7
    DROP("drop"),             // Aufgabe 7
    INVENTORY("inventory"),   // Aufgabe 7
    EAT("eat"),               // Tag 8, Dokument 02
    USE("use"),               // Tag 8, Dokument 02
    UNKNOWN("");

    private final String word;

    CommandWord(String word) {
        this.word = word;
    }

    public String getWord() {
        return word;
    }
}
