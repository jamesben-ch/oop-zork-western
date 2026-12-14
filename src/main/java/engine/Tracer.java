package engine;

import java.util.ArrayList;
import java.util.List;

/**
 * Intern: Die Engine baut Aufrufe dieser Klasse automatisch in Ihre Klassen ein,
 * damit jeder Methodenaufruf im Protokoll erscheint. Rufen Sie sie nicht selbst auf.
 */
public final class Tracer {

    static volatile World world;

    /** Objekte, die mit new erzeugt wurden, bevor es eine Welt gab. */
    private static final List<Object[]> pending = new ArrayList<>();

    /** Verhindert, dass die Engine sich beim Protokollieren selbst beobachtet. */
    private static final ThreadLocal<Boolean> busy = ThreadLocal.withInitial(() -> false);

    private Tracer() { }

    public static boolean enter(Object obj, String methodName, Object[] arguments) {
        World w = world;
        if (w == null || !(obj instanceof Figure f) || w.isFxThread() || busy.get()) return false;
        busy.set(true);
        try {
            w.methodEntered(f, methodName, arguments);
            return true;
        } finally {
            busy.set(false);
        }
    }

    public static void leave(Object obj, String methodName, boolean isVoid, Object result, Throwable error) {
        World w = world;
        if (w == null || !(obj instanceof Figure f)) return;
        busy.set(true);
        try {
            w.methodLeft(f, methodName, isVoid, result, error);
        } finally {
            busy.set(false);
        }
    }

    public static void created(Object obj, String type, Object[] arguments) {
        // nur der Konstruktor der eigentlichen Klasse zählt (nicht die der Oberklassen)
        if (!(obj instanceof Figure f) || !obj.getClass().getName().equals(type)) return;
        World w = world;
        if (w == null) {
            synchronized (pending) {
                pending.add(new Object[]{f, arguments});
            }
            return;
        }
        if (w.isFxThread() || busy.get()) return;
        busy.set(true);
        try {
            w.objectCreated(f, arguments);
        } finally {
            busy.set(false);
        }
    }

    /** Die Welt ist bereit: Objekte melden, die schon vorher erzeugt wurden. */
    static void connect(World w) {
        List<Object[]> earlier;
        synchronized (pending) {
            earlier = new ArrayList<>(pending);
            pending.clear();
        }
        world = w;
        for (Object[] e : earlier) {
            w.objectCreated((Figure) e[0], (Object[]) e[1]);
        }
    }
}
