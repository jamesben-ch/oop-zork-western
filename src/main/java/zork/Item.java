package zork;

import engine.Figure;

public class Item extends Figure {

    private String name;
    private String description;
    private double weight;   // kg, Aufgabe 7

    public Item(String name, String description, double weight) {
        this.name = name;
        this.description = description;
        this.weight = weight;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public double getWeight() {
        return weight;
    }

    /** True if the item has this name. Upper and lower case do not matter: "hammer" finds "Hammer". */
    public boolean isCalled(String wantedName) {
        return name.equalsIgnoreCase(wantedName);
    }
}
