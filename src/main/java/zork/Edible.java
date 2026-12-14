package zork;

/** Contract: everything that is Edible can be eaten. It says WHAT, not HOW. */
public interface Edible {

    /** How much energy does eating give? */
    int getEnergy();

    /** What happens when you eat it? Returns the text for the player. */
    String eat();
}
