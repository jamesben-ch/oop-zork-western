package zork;

/** A note with a text you can read with "use zettel". Dokument 02. */
public class Note extends Item implements Usable {

    private final String text;

    public Note(String name, String description, double weight, String text) {
        super(name, description, weight);
        this.text = text;
    }

    @Override
    public String use() {
        return "Auf dem " + getName() + " steht: «" + text + "»";
    }
}
