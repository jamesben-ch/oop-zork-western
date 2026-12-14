package engine;

/**
 * Basisklasse für alles, was in der Welt sichtbar ist.
 *
 * Eigene Klassen erben davon, z.B.:  public class Dog extends Figure { ... }
 *
 * Methoden, die Sie in Ihren Klassen verwenden können:
 *   moveForward()     – ein Feld in Blickrichtung gehen
 *   turnAround()      – Blickrichtung wechseln (links/rechts)
 *   moveUp(), moveDown(), moveLeft(), moveRight()
 *                     – ein Feld in diese Richtung gehen
 *   jumpTo(x, y)      – direkt auf ein Feld springen (z.B. beim Wechsel in einen anderen Raum)
 *   say(text)         – Sprechblase anzeigen
 *   getWorld()        – die Welt, z.B. um ein neues Objekt hinzuzufügen
 *   getX(), getY()    – aktuelle Position abfragen
 */
public abstract class Figure {

    private volatile int x;
    private volatile int y;
    private volatile int direction = 1;          // 1 = nach rechts, -1 = nach links
    private volatile String speechBubble;
    private volatile long speechBubbleUntil;
    private volatile boolean jumped;             // true: Ansicht springt sofort statt zu gleiten

    World world;
    final int number;
    private static int counter = 0;

    protected Figure() {
        number = ++counter;
    }

    // ---------------------------------------------------------------
    // Methoden für die Lernenden
    // ---------------------------------------------------------------

    /** Geht ein Feld in Blickrichtung. Am Rand bleibt die Figur stehen. */
    protected void moveForward() {
        checkWorld();
        int newX = x + direction;
        if (newX < 0 || newX >= world.getWidth()) {
            world.log(this, "kann nicht weiter – hier ist die Welt zu Ende");
        } else {
            x = newX;
            world.log(this, "geht vorwärts nach x = " + x);
        }
        world.pause();
    }

    /** Geht ein Feld nach oben. */
    protected void moveUp() {
        step(0, -1, "nach oben");
    }

    /** Geht ein Feld nach unten. */
    protected void moveDown() {
        step(0, 1, "nach unten");
    }

    /** Geht ein Feld nach links (und schaut nach links). */
    protected void moveLeft() {
        direction = -1;
        step(-1, 0, "nach links");
    }

    /** Geht ein Feld nach rechts (und schaut nach rechts). */
    protected void moveRight() {
        direction = 1;
        step(1, 0, "nach rechts");
    }

    /** Dreht die Figur um (rechts ↔ links). */
    protected void turnAround() {
        checkWorld();
        direction = -direction;
        world.log(this, "dreht sich um");
        world.pause();
    }

    /** Springt direkt auf das Feld (x, y), ohne dazwischen zu gehen. */
    protected void jumpTo(int x, int y) {
        checkWorld();
        if (x < 0 || x >= world.getWidth() || y < 0 || y >= world.getHeight()) {
            throw new IllegalArgumentException("Das Feld (" + x + ", " + y + ") liegt ausserhalb der Welt.");
        }
        this.x = x;
        this.y = y;
        jumped = true;
        world.log(this, "springt auf Feld (" + x + ", " + y + ")");
        world.pause();
    }

    /** Zeigt eine Sprechblase über der Figur an. */
    protected void say(String text) {
        checkWorld();
        speechBubble = text;
        speechBubbleUntil = System.currentTimeMillis() + 2500;
        world.log(this, "sagt: \"" + text + "\"");
        world.chatSay(this, text);
        world.pause();
    }

    /** Die Welt, in der die Figur steht (null, solange sie noch nicht hinzugefügt wurde). */
    protected World getWorld() { return world; }

    public int getX() { return x; }

    public int getY() { return y; }

    // ---------------------------------------------------------------
    // Intern (für die Engine)
    // ---------------------------------------------------------------

    static void resetCounter() {
        counter = 0;
    }

    void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    int getDirection() { return direction; }

    /** Liefert einmal true nach jumpTo(...), damit die Ansicht nicht über das Feld gleitet. */
    boolean takeJump() {
        boolean j = jumped;
        jumped = false;
        return j;
    }

    String getSpeechBubble() {
        return System.currentTimeMillis() < speechBubbleUntil ? speechBubble : null;
    }

    private void step(int dx, int dy, String richtungText) {
        checkWorld();
        int newX = x + dx;
        int newY = y + dy;
        if (newX < 0 || newX >= world.getWidth() || newY < 0 || newY >= world.getHeight()) {
            world.log(this, "kann nicht " + richtungText + " – hier ist die Welt zu Ende");
        } else {
            x = newX;
            y = newY;
            world.log(this, "geht " + richtungText + " nach (" + x + ", " + y + ")");
        }
        world.pause();
    }

    private void checkWorld() {
        if (world == null) {
            throw new IllegalStateException(
                getClass().getSimpleName() + " ist noch nicht in der Welt. "
                + "Rufen Sie zuerst world.add(...) auf.");
        }
    }
}
