package zork;

/** A lamp you can switch on and off with "use lampe". Dokument 02. */
public class Lamp extends Item implements Usable {

    private boolean on;

    public Lamp(String name, String description, double weight) {
        super(name, description, weight);
    }

    public boolean isOn() {
        return on;
    }

    @Override
    public String use() {
        on = !on;
        if (on) {
            return "Die " + getName() + " leuchtet.";
        }
        return "Die " + getName() + " ist aus.";
    }
}
