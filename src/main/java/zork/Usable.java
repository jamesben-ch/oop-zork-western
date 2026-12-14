package zork;

/** Contract: everything that is Usable can be used with "use <name>". */
public interface Usable {

    /** Uses the item and returns the text for the player. */
    String use();
}
