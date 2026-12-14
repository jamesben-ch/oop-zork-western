package engine;

/**
 * Der Hintergrund der Welt. Rein dekorativ – Figuren können überall hin.
 *
 *   new World()                               // Garten (Standard)
 *   new World(14, 8, Scenery.BIKE_RENTAL)     // Vorplatz mit Bäumen und Velo-Laden
 */
public enum Scenery {
    /** Rasen, Wege und ein Rand aus Bäumen (Zoo). */
    GARDEN,
    /** Gepflasterter Vorplatz: links Bäume, rechts der Laden des Velo-Verleihs. */
    BIKE_RENTAL
}
