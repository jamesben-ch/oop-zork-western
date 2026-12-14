package zork;

/** Something to eat, e.g. an apple. Dokument 02 (Interfaces im Zork), Dokument 04 (Prüfung der Energie). */
public class Food extends Item implements Edible {

    private final int energy;

    public Food(String name, String description, double weight, int energy) {
        super(name, description, weight);
        if (energy < 0 || energy > 100) {   // Dokument 04: test first, then this check
            throw new IllegalArgumentException("Energie muss zwischen 0 und 100 liegen: " + energy);
        }
        this.energy = energy;
    }

    @Override
    public int getEnergy() {
        return energy;
    }

    @Override
    public String eat() {
        return "Mmh, " + getName() + "!";
    }
}
