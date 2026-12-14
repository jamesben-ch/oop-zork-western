package engine;

import net.bytebuddy.ByteBuddy;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.ClassFileLocator;
import net.bytebuddy.implementation.bytecode.assign.Assigner;
import net.bytebuddy.pool.TypePool;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.security.ProtectionDomain;
import java.util.Arrays;

import static net.bytebuddy.matcher.ElementMatchers.*;

/**
 * Damit jeder Methodenaufruf im Protokoll erscheint, muss die Engine in die Klassen der
 * Lernenden hineinschauen können. Dazu startet {@code new World()} das Programm einmal neu:
 * Die eigene main-Klasse wird mit einem eigenen ClassLoader nochmals geladen. Dieser baut
 * beim Laden in jede Klasse, die von Figure erbt, eine kleine Meldung am Anfang und am Ende
 * jeder Methode ein (mit ByteBuddy). Am Quelltext der Lernenden ändert sich nichts.
 *
 * Ohne diesen Neustart (z.B. mit -Dworld.noTracing=true) funktioniert die Welt wie
 * bisher, nur ohne Protokoll für Methoden, die keine Engine-Methode aufrufen.
 */
final class Relauncher {

    private static volatile boolean running;

    private Relauncher() { }

    /** true, wenn die Klasse mit Beobachtung geladen wurde. */
    static boolean isTraced(Class<?> cls) {
        return cls.getClassLoader() instanceof TracingClassLoader;
    }

    /**
     * Startet main beobachtet neu – falls nötig und möglich. Kehrt nur zurück, wenn kein
     * Neustart stattfindet; sonst läuft das ganze Programm hier drin und endet hier.
     */
    static void relaunchTracedIfNeeded() {
        if (running || Boolean.getBoolean("world.noTracing")) return;
        Class<?> mainClass = findMainClass();
        if (mainClass == null || isTraced(mainClass)) return;

        URL base;
        try {
            base = mainClass.getProtectionDomain().getCodeSource().getLocation();
        } catch (RuntimeException e) {
            return;
        }
        if (base == null) return;

        Method main;
        try {
            TracingClassLoader loader = new TracingClassLoader(base, mainClass.getClassLoader(), mainClass.getProtectionDomain());
            main = loader.loadClass(mainClass.getName()).getMethod("main", String[].class);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            System.err.println("Hinweis: Methodenaufrufe werden nicht protokolliert (" + e + ")");
            return;
        }

        running = true;
        Figure.resetCounter();   // Objekte aus dem ersten Anlauf nicht mitzählen
        try {
            main.invoke(null, (Object) arguments(mainClass.getName()));
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            trimStackTrace(cause, mainClass.getName());
            System.err.print("Exception in thread \"" + Thread.currentThread().getName() + "\" ");
            cause.printStackTrace();
        } catch (IllegalAccessException e) {
            System.err.println("main konnte nicht gestartet werden: " + e);
        }

        // Das Programm ist (beobachtet) vollständig gelaufen. Der ursprüngliche Ablauf darf
        // nicht weiterlaufen. Das Fenster bleibt offen, bis es geschlossen wird.
        if (Tracer.world == null) System.exit(1);   // es gibt kein Fenster, das offen bleiben könnte
        while (true) {
            try {
                Thread.sleep(Long.MAX_VALUE);
            } catch (InterruptedException e) {
                System.exit(0);
            }
        }
    }

    /** Die Klasse, deren main-Methode gerade läuft (z.B. zoo.Main). */
    private static Class<?> findMainClass() {
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
            .walk(frames -> frames
                .filter(f -> f.getMethodName().equals("main")
                          && !f.getDeclaringClass().getName().startsWith("engine."))
                .map(StackWalker.StackFrame::getDeclaringClass)
                .findFirst()
                .orElse(null));
    }

    /** Die Programmargumente, so gut es geht aus der Startzeile gelesen. */
    private static String[] arguments(String mainName) {
        String command = System.getProperty("sun.java.command", "");
        String[] parts = command.trim().split("\\s+");
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].equals(mainName)) return Arrays.copyOfRange(parts, i + 1, parts.length);
        }
        return new String[0];
    }

    /** Entfernt die Engine-Zeilen unterhalb der (neu gestarteten) main-Methode aus dem Stacktrace. */
    private static void trimStackTrace(Throwable t, String mainName) {
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < st.length; i++) {
            if (st[i].getClassName().equals(mainName) && st[i].getMethodName().equals("main")) {
                t.setStackTrace(Arrays.copyOf(st, i + 1));
                return;
            }
        }
    }

    // ---------------------------------------------------------------
    // ClassLoader, der die Klassen der Lernenden beim Laden ergänzt
    // ---------------------------------------------------------------

    static final class TracingClassLoader extends ClassLoader {

        static {
            registerAsParallelCapable();
        }

        private final ClassLoader parent;
        private final String base;
        private final ProtectionDomain protectionDomain;
        private final ClassFileLocator parentLocator;
        private final TypePool typePool;
        private boolean warningShown;

        TracingClassLoader(URL base, ClassLoader parent, ProtectionDomain protectionDomain) {
            super("oop-welt", parent);
            this.parent = parent;
            this.base = base.toString();
            this.protectionDomain = protectionDomain;
            this.parentLocator = ClassFileLocator.ForClassLoader.of(parent);
            this.typePool = TypePool.Default.of(parentLocator);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (isNotStudentClass(name)) return super.loadClass(name, resolve);
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    URL url = parent.getResource(name.replace('.', '/') + ".class");
                    if (url == null || !url.toString().startsWith(base) && !url.toString().contains(base)) {
                        return super.loadClass(name, resolve);
                    }
                    byte[] bytes;
                    try (InputStream in = url.openStream()) {
                        bytes = in.readAllBytes();
                    } catch (IOException e) {
                        throw new ClassNotFoundException(name, e);
                    }
                    bytes = instrument(name, bytes);
                    c = defineClass(name, bytes, 0, bytes.length, protectionDomain);
                }
                if (resolve) resolveClass(c);
                return c;
            }
        }

        private static boolean isNotStudentClass(String name) {
            return name.startsWith("engine.") || name.startsWith("java.") || name.startsWith("javax.")
                || name.startsWith("javafx.") || name.startsWith("jdk.") || name.startsWith("sun.")
                || name.startsWith("com.sun.") || name.startsWith("net.bytebuddy.");
        }

        /** Baut die Meldungen in Klassen ein, die von Figure erben. Andere Klassen bleiben unverändert. */
        private byte[] instrument(String name, byte[] bytes) {
            try {
                TypeDescription type = typePool.describe(name).resolve();
                if (type.isInterface() || !type.isAssignableTo(Figure.class)) return bytes;
                ClassFileLocator locator = new ClassFileLocator.Compound(
                    ClassFileLocator.Simple.of(name, bytes), parentLocator);
                return new ByteBuddy()
                    .redefine(type, locator)
                    .visit(Advice.to(MethodAdvice.class).on(isMethod()
                        .and(not(isStatic())).and(not(isAbstract())).and(not(isNative()))
                        .and(not(isSynthetic())).and(not(isBridge()))
                        .and(not(named("toString").or(named("equals")).or(named("hashCode"))))))
                    .visit(Advice.to(ConstructorAdvice.class).on(isConstructor()))
                    .make(typePool)
                    .getBytes();
            } catch (RuntimeException | LinkageError e) {
                if (!warningShown) {
                    warningShown = true;
                    System.err.println("Hinweis: " + name + " wird nicht beobachtet (" + e + ")");
                }
                return bytes;
            }
        }
    }

    // ---------------------------------------------------------------
    // Code, der in jede Methode / jeden Konstruktor eingebaut wird
    // ---------------------------------------------------------------

    static final class MethodAdvice {
        @Advice.OnMethodEnter
        static boolean previous(@Advice.This Object obj,
                              @Advice.Origin("#m") String methodName,
                              @Advice.AllArguments Object[] arguments) {
            return Tracer.enter(obj, methodName, arguments);
        }

        @Advice.OnMethodExit(onThrowable = Throwable.class)
        static void onExit(@Advice.Enter boolean traced,
                            @Advice.This Object obj,
                            @Advice.Origin("#m") String methodName,
                            @Advice.Origin("#r") String returnType,
                            @Advice.Return(typing = Assigner.Typing.DYNAMIC) Object result,
                            @Advice.Thrown Throwable error) {
            if (traced) Tracer.leave(obj, methodName, "void".equals(returnType), result, error);
        }
    }

    static final class ConstructorAdvice {
        @Advice.OnMethodExit
        static void onExit(@Advice.This Object obj,
                            @Advice.Origin("#t") String type,
                            @Advice.AllArguments Object[] arguments) {
            Tracer.created(obj, type, arguments);
        }
    }
}
