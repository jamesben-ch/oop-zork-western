package engine;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Die Welt: ein Fenster mit Raster, Inspector und Protokoll.
 *
 *   World world = new World();       // 14 x 8 Felder
 *   World world = new World(10, 6);  // eigene Grösse
 *   world.add(rex);                  // Figur aufs nächste freie Feld setzen
 *   world.add(rex, 3, 2);            // Figur auf ein bestimmtes Feld setzen
 *   world.setDelay(300);             // Pause pro Schritt in Millisekunden
 *
 *   World world = new World(13, 8, "campus");   // Bild images/backgrounds/campus.png als Hintergrund
 *   world.setBackground("tavern");              // Hintergrundbild wechseln, z.B. beim Raumwechsel
 *   world.onCommand(text -> ...);               // Chat unter dem Bild: eingetippte Befehle verarbeiten
 *   world.print("Willkommen!");                 // Text im Chat ausgeben
 *   world.setInspectorVisible(false);           // Inspector ausblenden
 *   world.setProtocolVisible(false);            // Protokoll ausblenden
 */
public class World {

    private static final int CELL = 48;   // Grösse eines Feldes in Pixeln
    private static final int BORDER = 48;    // Baumrand rund um das Spielfeld

    private final int width;
    private final int height;
    private final Scenery scenery;
    private volatile String background;     // Name des Hintergrundbilds, null = Scenery zeichnen
    private volatile String title;
    private volatile int delay = 600;

    private static final long HIGHLIGHT_MS = 2500;   // so lange leuchtet ein geänderter Wert

    /** Hält den JavaFX-Logger fest, damit die Warnung «Unsupported JavaFX configuration» stumm bleibt. */
    private static final Logger JAVAFX_LOGGER = Logger.getLogger("javafx");

    private final List<Figure> figures = new CopyOnWriteArrayList<>();
    private volatile Figure selected;

    // Zustandsänderungen: zuletzt bekannte Werte und welche Attribute gerade leuchten
    private final Map<Figure, Map<String, String>> knownValues = new HashMap<>();   // nur in synchronized
    private final Map<Figure, Map<String, Long>> highlightUntil = new ConcurrentHashMap<>();
    private final Map<Figure, Map<String, String>> previousValues = new ConcurrentHashMap<>();

    // Methodenaufrufe per Klick laufen nacheinander in einem eigenen Thread
    private final ExecutorService clickExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Inspector-Aufrufe");
        t.setDaemon(true);
        return t;
    });
    private volatile String runningClick;   // z.B. "fressen()", solange ein Klick-Aufruf läuft

    // Methodenaufrufe verfolgen: pro Thread ein Stapel der laufenden Aufrufe
    private record Call(Figure figure, String methodName) { }

    private static final class CallState {
        final Deque<Call> stack = new ArrayDeque<>();
        int linesSincePause;
        boolean byClick;
        Throwable reportedError;
    }

    private final ThreadLocal<CallState> callState = ThreadLocal.withInitial(CallState::new);
    private final AtomicInteger activeCalls = new AtomicInteger();
    private final Set<Figure> reportedObjects = Collections.synchronizedSet(
        Collections.newSetFromMap(new IdentityHashMap<>()));

    // GUI (nur im JavaFX-Thread verwenden)
    private Pane board;
    private ImageView backgroundView;   // nur bei einem Hintergrundbild
    private VBox chatBox;               // Chat unter dem Spielfeld (erst sichtbar mit onCommand)
    private ListView<ChatLine> chatLines;
    private volatile String chatYou;     // z.B. "Du"   – vor den eigenen Eingaben (sonst "> ")
    private volatile String chatGame;    // z.B. "Game" – vor Antworten und Sprechblasen (sonst Name der Figur)
    private volatile boolean labelsVisible = true;

    /** Eine Zeile im Chat. input = vom Menschen eingetippt. */
    private record ChatLine(String text, boolean input) { }
    private javafx.scene.control.TextField chatInput;
    private volatile Consumer<String> commandHandler;
    private Stage stage;
    private BorderPane root;
    private ScrollPane inspectorScroll;
    private VBox inspector;
    private VBox fieldBox;
    private VBox methodBox;
    private Figure inspectedFigure;

    // Auswahlmodus: ein Objekt im Garten anklicken, um es als Parameter zu übergeben
    private Class<?> pickType;               // gesuchter Typ, null = kein Auswahlmodus
    private Consumer<Figure> pickAction;     // was mit dem angeklickten Objekt passiert
    private HBox pickBanner;
    private Label pickLabel;
    private Label pickHint;
    private ListView<LogEntry> protokoll;
    private final Map<Figure, FigureView> views = new HashMap<>();
    private final Map<Class<?>, Image> images = new HashMap<>();
    private final Map<String, Optional<Image>> imagesByName = new HashMap<>();
    private static final Map<Class<?>, List<Field>> fieldsByClass = new ConcurrentHashMap<>();
    private String lastInspectorContent = "";

    /** Eine Zeile im Protokoll. Die Art bestimmt die Farbe. */
    private record LogEntry(String text, Kind art) {
        @Override public String toString() { return text; }
    }

    private enum Kind { NORMAL, CALL, CREATED, CHANGE, CLICK, RETURN_VALUE, ERROR }

    private static final String TEXT = "#1C1C1A";       // Schrift im Inspector
    private static final String TEXT_LIGHT = "#4E4E48";  // Überschriften im Inspector

    public World() {
        this(14, 8);
    }

    public World(int width, int height) {
        this(width, height, Scenery.GARDEN);
    }

    /** Welt mit 14 x 8 Feldern und eigenem Hintergrund, z.B. new World(Scenery.BIKE_RENTAL). */
    public World(Scenery scenery) {
        this(14, 8, scenery);
    }

    public World(int width, int height, Scenery scenery) {
        this(width, height, scenery, null);
    }

    /**
     * Welt mit einem Bild als Hintergrund: images/backgrounds/<background>.png.
     * Das Bild wird auf das ganze Spielfeld gestreckt (inkl. Rand), z.B. new World(13, 8, "campus").
     */
    public World(int width, int height, String background) {
        this(width, height, Scenery.GARDEN, requireBackground(background));
    }

    private World(int width, int height, Scenery scenery, String background) {
        Relauncher.relaunchTracedIfNeeded();   // kehrt nur zurück, wenn wir schon beobachtet laufen
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("Die Welt muss mindestens 1 x 1 Felder gross sein.");
        }
        this.width = width;
        this.height = height;
        this.scenery = scenery == null ? Scenery.GARDEN : scenery;
        this.background = background;
        startWindow();
        log(null, "Welt erzeugt (" + width + " x " + height + " Felder)");
        pause();
        Tracer.connect(this);
    }

    // ---------------------------------------------------------------
    // Öffentliche Methoden
    // ---------------------------------------------------------------

    /** Setzt die Figur auf das nächste freie Feld (von links oben). */
    public void add(Figure figure) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (isFree(x, y)) {
                    add(figure, x, y);
                    return;
                }
            }
        }
        throw new IllegalStateException("Die Welt ist voll – es gibt kein freies Feld mehr.");
    }

    /** Setzt die Figur auf das Feld (x, y). Links oben ist (0, 0). */
    public void add(Figure figure, int x, int y) {
        if (figure == null) {
            throw new IllegalArgumentException("Die Figur ist null. Haben Sie sie mit new erzeugt?");
        }
        if (figure.world != null) {
            throw new IllegalStateException(displayName(figure) + " ist bereits in der Welt.");
        }
        if (x < 0 || x >= width || y < 0 || y >= height) {
            throw new IllegalArgumentException("Das Feld (" + x + ", " + y + ") liegt ausserhalb der Welt.");
        }
        figure.world = this;
        figure.setPosition(x, y);
        figures.add(figure);
        checkChanges();   // merkt sich die Startwerte der neuen Figur
        log(figure, "kommt in die Welt auf Feld (" + x + ", " + y + ")");
        pause();
    }

    /** Entfernt die Figur aus der Welt. Das Objekt existiert weiter, ist aber nicht mehr sichtbar. */
    public void remove(Figure figure) {
        if (figure == null || figure.world != this) {
            throw new IllegalArgumentException("Diese Figur ist nicht in der Welt.");
        }
        checkChanges();
        log(figure, "verlässt die Welt");
        figures.remove(figure);
        figure.world = null;
        if (selected == figure) selected = null;
        pause();
    }

    /**
     * Wechselt das Hintergrundbild, z.B. world.setBackground("tavern") für images/backgrounds/tavern.png.
     * Geht nur bei einer Welt, die mit einem Hintergrundbild erzeugt wurde.
     */
    public void setBackground(String name) {
        if (background == null) {
            throw new IllegalStateException("Diese Welt hat kein Hintergrundbild. "
                + "Erzeugen Sie sie z.B. mit new World(13, 8, \"campus\").");
        }
        Image picture = loadBackground(requireBackground(name));
        background = name;
        Platform.runLater(() -> backgroundView.setImage(picture));
    }

    /**
     * Schaltet den Chat unter dem Spielfeld ein. Jede eingetippte Zeile geht an den handler,
     * der Reihe nach in einem eigenen Thread (wie ein Klick auf einen Methoden-Knopf).
     * Sprechblasen von say(...) erscheinen ebenfalls im Chat.
     */
    public void onCommand(Consumer<String> handler) {
        this.commandHandler = handler;
        Platform.runLater(() -> {
            chatBox.setVisible(handler != null);
            chatBox.setManaged(handler != null);
            stage.sizeToScene();
            chatInput.requestFocus();
        });
    }

    /** Schreibt eine Zeile in den Chat unter dem Spielfeld. */
    public void print(String text) {
        for (String line : String.valueOf(text).split("\n", -1)) {
            // eingerückte Zeilen gehören zur vorherigen und bekommen kein "Game:"
            boolean continuation = line.startsWith(" ");
            addChatLine(new ChatLine(chatGame == null || continuation ? line : chatGame + ": " + line, false));
        }
    }

    /**
     * Beschriftung im Chat, z.B. setChatLabels("Du", "Game"):
     *   Du: go east
     *   Game: Ich bin im Hörsaal.
     * Ohne Aufruf: "> go east" und der Name der Figur vor ihren Sprechblasen.
     */
    public void setChatLabels(String you, String game) {
        this.chatYou = you;
        this.chatGame = game;
    }

    /** Beschriftung und Auswahlrahmen unter den Figuren ein- oder ausblenden (Standard: sichtbar). */
    public void setLabelsVisible(boolean visible) {
        this.labelsVisible = visible;
    }

    private void addChatLine(ChatLine line) {
        Platform.runLater(() -> {
            chatLines.getItems().add(line);
            chatLines.scrollTo(chatLines.getItems().size() - 1);
        });
    }

    /** Sprechblase einer Figur auch im Chat zeigen (nur wenn der Chat eingeschaltet ist). */
    void chatSay(Figure f, String text) {
        if (commandHandler == null) return;
        if (chatGame != null) {
            print(text);
            return;
        }
        String name = displayName(f);
        int separator = name.indexOf(" : ");
        print((separator < 0 ? name : name.substring(0, separator)) + ": " + text);
    }

    private void submitCommand() {
        String text = chatInput.getText().trim();
        chatInput.clear();
        Consumer<String> handler = commandHandler;
        if (text.isEmpty() || handler == null) return;
        addChatLine(new ChatLine((chatYou == null ? "> " : chatYou + ": ") + text, true));
        clickExecutor.submit(() -> {
            checkChanges();
            appendLog("Befehl  ›  " + text, Kind.CLICK);
            runningClick = "«" + text + "»";
            try {
                handler.accept(text);
            } catch (RuntimeException ex) {
                checkChanges();
                appendLog("Fehler bei «" + text + "»:  " + ex.getClass().getSimpleName()
                    + (ex.getMessage() != null ? " – " + ex.getMessage() : ""), Kind.ERROR);
            } finally {
                checkChanges();
                runningClick = null;
            }
        });
    }

    /** Inspector rechts ein- oder ausblenden (Standard: sichtbar). */
    public void setInspectorVisible(boolean visible) {
        Platform.runLater(() -> {
            root.setRight(visible ? inspectorScroll : null);
            stage.sizeToScene();
        });
    }

    /** Protokoll unten ein- oder ausblenden (Standard: sichtbar). */
    public void setProtocolVisible(boolean visible) {
        Platform.runLater(() -> {
            root.setBottom(visible ? protokoll : null);
            stage.sizeToScene();
        });
    }

    /** Titel des Fensters. */
    public void setTitle(String title) {
        this.title = title;
        Platform.runLater(() -> { if (stage != null) stage.setTitle(title); });
    }

    /** Pause pro Schritt in Millisekunden (Standard: 600). */
    public void setDelay(int millis) {
        this.delay = Math.max(0, millis);
    }

    public int getWidth() { return width; }

    public int getHeight() { return height; }

    // ---------------------------------------------------------------
    // Intern
    // ---------------------------------------------------------------

    private static String requireBackground(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bitte den Namen eines Hintergrundbilds angeben, z.B. \"campus\".");
        }
        if (World.class.getResource("/images/backgrounds/" + name + ".png") == null) {
            throw new IllegalArgumentException("Kein Hintergrundbild images/backgrounds/" + name + ".png gefunden.");
        }
        return name;
    }

    private static Image loadBackground(String name) {
        return new Image(World.class.getResource("/images/backgrounds/" + name + ".png").toExternalForm());
    }

    private boolean isFree(int x, int y) {
        for (Figure f : figures) {
            if (f.getX() == x && f.getY() == y) return false;
        }
        return true;
    }

    void pause() {
        if (Platform.isFxApplicationThread()) return;
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        callState.get().linesSincePause = 0;
    }

    boolean isFxThread() {
        return Platform.isFxApplicationThread();
    }

    // ---------------------------------------------------------------
    // Methodenaufrufe protokollieren (aufgerufen über Beobachtung)
    // ---------------------------------------------------------------

    private static String indent(int depth) {
        return "      ".repeat(depth);
    }

    private static String argsAsText(Object[] arguments) {
        List<String> texts = new ArrayList<>();
        if (arguments != null) for (Object a : arguments) texts.add(asText(a));
        return String.join(", ", texts);
    }

    /** z.B. "Rex : Dog  ›  move()" – darunter eingerückt alles, was die Methode bewirkt. */
    void methodEntered(Figure f, String methodName, Object[] arguments) {
        checkChanges();   // was vorher geschah, gehört nicht zu dieser Methode
        CallState a = callState.get();
        Call outer = a.stack.peek();
        boolean click = outer == null && a.byClick;
        String who = outer == null || outer.figure() != f ? displayName(f) + "  ›  " : "";
        appendLog(indent(a.stack.size()) + (click ? "Klick  ›  " : "") + who
            + methodName + "(" + argsAsText(arguments) + ")", click ? Kind.CLICK : Kind.CALL);
        if (outer == null) selected = f;
        a.stack.push(new Call(f, methodName));
        activeCalls.incrementAndGet();
    }

    void methodLeft(Figure f, String methodName, boolean isVoid, Object result, Throwable error) {
        CallState a = callState.get();
        if (a.stack.isEmpty() || a.stack.peek().figure() != f) return;   // gehört nicht zu uns
        checkChanges();   // Änderungen dieser Methode, eingerückt darunter
        String indent = indent(a.stack.size());
        if (error != null) {
            if (a.reportedError != error) {   // nur dort melden, wo der Fehler entstand
                a.reportedError = error;
                appendLog(indent + "bricht ab: " + error.getClass().getSimpleName()
                    + (error.getMessage() != null ? " – " + error.getMessage() : ""), Kind.ERROR);
            }
        } else if (!isVoid) {
            appendLog(indent + "liefert " + asText(result), Kind.RETURN_VALUE);
        }
        a.stack.pop();
        activeCalls.decrementAndGet();
        if (a.linesSincePause > 0) pause();   // kurz innehalten, damit man mitlesen kann
    }

    /** z.B. "Rex : Dog  ›  new Dog()  ›  neues Objekt" */
    void objectCreated(Figure f, Object[] arguments) {
        if (!reportedObjects.add(f)) return;
        CallState a = callState.get();
        appendLog(indent(a.stack.size()) + displayName(f) + "  ›  new " + f.getClass().getSimpleName()
            + "(" + argsAsText(arguments) + ")  ›  neues Objekt erzeugt", Kind.CREATED);
        if (a.stack.isEmpty()) pause();
    }

    /** Schreibt eine Zeile ins Protokoll, z.B. "Rex : Dog › move() › geht vorwärts". */
    void log(Figure figure, String text) {
        checkChanges();   // zuerst melden, was sich seit dem letzten Schritt verändert hat
        String line;
        Call outer = Platform.isFxApplicationThread() ? null : callState.get().stack.peek();
        if (figure == null) {
            line = text;
        } else if (outer != null) {
            // innerhalb einer beobachteten Methode: eingerückt unter dem Methodenaufruf
            line = indent(callState.get().stack.size())
                + (outer.figure() == figure ? "" : displayName(figure) + "  ›  ") + text;
        } else {
            selected = figure;
            String methodName = callingMethod();
            line = displayName(figure) + (methodName != null ? "  ›  " + methodName + "()" : "") + "  ›  " + text;
        }
        appendLog(line, Kind.NORMAL);
    }

    private void appendLog(String text, Kind art) {
        if (!Platform.isFxApplicationThread()) callState.get().linesSincePause++;
        LogEntry entry = new LogEntry(text, art);
        Platform.runLater(() -> {
            protokoll.getItems().add(entry);
            protokoll.scrollTo(protokoll.getItems().size() - 1);
        });
    }

    /**
     * Vergleicht alle Attribute aller Figuren mit den zuletzt bekannten Werten.
     * Jede Änderung erscheint im Protokoll ("energy: 100 → 90") und leuchtet im Inspector.
     */
    private synchronized void checkChanges() {
        boolean fx = Platform.isFxApplicationThread();
        // Während eine Methode läuft, meldet sie ihre Änderungen selbst (am Ende, richtig eingerückt).
        if (fx && activeCalls.get() > 0) return;
        Call outer = fx ? null : callState.get().stack.peek();
        int depth = fx ? 0 : callState.get().stack.size();
        for (Figure f : figures) {
            Map<String, String> known = knownValues.computeIfAbsent(f, k -> new HashMap<>());
            for (Field field : allFields(f)) {
                String newValue = fieldValueAsText(field, f);
                String oldValue = known.put(field.getName(), newValue);
                if (oldValue == null || oldValue.equals(newValue)) continue;

                highlightUntil.computeIfAbsent(f, k -> new ConcurrentHashMap<>())
                    .put(field.getName(), System.currentTimeMillis() + HIGHLIGHT_MS);
                previousValues.computeIfAbsent(f, k -> new ConcurrentHashMap<>()).put(field.getName(), oldValue);

                String change = field.getName() + ": " + oldValue + "  →  " + newValue;
                if (outer != null) {
                    appendLog(indent(depth) + (outer.figure() == f ? "" : displayName(f) + "  ›  ") + change,
                        Kind.CHANGE);
                } else {
                    String methodName = runningClick;
                    appendLog(displayName(f) + (methodName != null ? "  ›  " + methodName : "") + "  ›  " + change,
                        Kind.CHANGE);
                }
            }
        }
    }

    private static String fieldValueAsText(Field field, Object obj) {
        try {
            return asText(field.get(obj));
        } catch (IllegalAccessException e) {
            return "?";
        }
    }

    private static String asText(Object w) {
        if (w instanceof String) return "\"" + w + "\"";
        if (w instanceof Character) return "'" + w + "'";
        if (w instanceof Figure f) return displayName(f);
        if (w instanceof java.util.Collection<?> c) {   // z.B. ArrayList: [Bike #2, Bike #3]
            List<String> texts = new ArrayList<>();
            for (Object element : new ArrayList<>(c)) texts.add(asText(element));
            return "[" + String.join(", ", texts) + "]";
        }
        return String.valueOf(w);
    }

    /** Typ eines Attributs, mit Typparameter: "int", "Bike", "ArrayList<Bike>". */
    private static String typeName(Field field) {
        if (field.getGenericType() instanceof java.lang.reflect.ParameterizedType pt) {
            List<String> args = new ArrayList<>();
            for (java.lang.reflect.Type t : pt.getActualTypeArguments()) {
                args.add(t instanceof Class<?> c ? c.getSimpleName() : t.getTypeName());
            }
            return field.getType().getSimpleName() + "<" + String.join(", ", args) + ">";
        }
        return field.getType().getSimpleName();
    }

    /** Findet die Methode der Lernenden-Klasse (z.B. move), die gerade läuft. */
    private String callingMethod() {
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
            .walk(frames -> frames
                .filter(f -> f.getDeclaringClass() != Figure.class
                          && Figure.class.isAssignableFrom(f.getDeclaringClass())
                          && !f.getMethodName().startsWith("<"))
                .map(StackWalker.StackFrame::getMethodName)
                .findFirst()
                .orElse(null));
    }

    /** "Rex : Dog", falls es ein Attribut name gibt, sonst "Dog #1". */
    static String displayName(Figure f) {
        String cls = f.getClass().getSimpleName();
        for (Field field : allFields(f)) {
            if (field.getName().equals("name") && field.getType() == String.class) {
                try {
                    Object value = field.get(f);
                    if (value != null) return value + " : " + cls;
                } catch (IllegalAccessException ignored) { }
            }
        }
        return cls + " #" + f.number;
    }

    /** Alle eigenen Attribute der Figur (ohne die von Figure selbst). */
    private static List<Field> allFields(Figure f) {
        return fieldsByClass.computeIfAbsent(f.getClass(), World::findFields);
    }

    private static List<Field> findFields(Class<?> cls) {
        List<Field> fields = new ArrayList<>();
        Class<?> c = cls;
        while (c != null && c != Figure.class) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) continue;
                try {
                    field.setAccessible(true);
                    fields.add(field);
                } catch (RuntimeException ignored) { }
            }
            c = c.getSuperclass();
        }
        return fields;
    }

    // ---------------------------------------------------------------
    // Fenster aufbauen (JavaFX)
    // ---------------------------------------------------------------

    private void startWindow() {
        JAVAFX_LOGGER.setLevel(Level.SEVERE);
        CountDownLatch ready = new CountDownLatch(1);
        Runnable setup = () -> {
            buildWindow();
            ready.countDown();
        };
        try {
            Platform.startup(setup);
        } catch (IllegalStateException alreadyStarted) {
            Platform.runLater(setup);
        }
        try {
            ready.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void buildWindow() {
        // Spielfeld: Hintergrund je nach Scenery (Garten oder Vorplatz mit Velo-Laden)
        // oder ein Bild aus images/backgrounds/, das sich mit setBackground(...) wechseln lässt
        board = new Pane();
        double boardWidth = width * CELL + 2 * BORDER;
        double boardHeight = height * CELL + 2 * BORDER;
        board.setPrefSize(boardWidth, boardHeight);
        if (background != null) {
            backgroundView = new ImageView(loadBackground(background));
            backgroundView.setFitWidth(boardWidth);
            backgroundView.setFitHeight(boardHeight);
            backgroundView.setSmooth(true);
            board.getChildren().add(backgroundView);
        } else {
            board.getChildren().add(switch (scenery) {
                case GARDEN -> Garden.draw(width, height, CELL, BORDER);
                case BIKE_RENTAL -> Plaza.draw(width, height, CELL, BORDER);
            });
        }

        // Inspector: oben die Attribute (laufend aktualisiert), unten die Methoden-Knöpfe
        fieldBox = new VBox(6);
        methodBox = new VBox(5);
        inspector = new VBox(6, fieldBox, methodBox);
        inspector.setPadding(new Insets(12));
        inspector.setStyle("-fx-background-color: #FAFAF7;");
        inspectorScroll = new ScrollPane(inspector);
        inspectorScroll.setFitToWidth(true);
        inspectorScroll.setPrefWidth(280);
        inspectorScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        inspectorScroll.setStyle("-fx-background: #FAFAF7; -fx-background-color: #FAFAF7;"
            + "-fx-border-color: #DDDDD5; -fx-border-width: 0 0 0 1;");

        // Protokoll (Änderungen, Klicks und Fehler farbig)
        protokoll = new ListView<>();
        protokoll.setPrefHeight(160);
        protokoll.setStyle("-fx-font-family: 'Monospaced'; -fx-font-size: 12px;");
        protokoll.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(LogEntry e, boolean empty) {
                super.updateItem(e, empty);
                setText(empty || e == null ? null : e.text());
                setStyle(empty || e == null ? "" : switch (e.art()) {
                    case CALL -> "-fx-text-fill: #1C1C1A; -fx-font-weight: bold;";
                    case CREATED -> "-fx-text-fill: #6A3FA0; -fx-font-weight: bold;";
                    case CHANGE -> "-fx-text-fill: #A0560B;";
                    case CLICK -> "-fx-text-fill: #1F5FA8; -fx-font-weight: bold;";
                    case RETURN_VALUE -> "-fx-text-fill: #2E7D32;";
                    case ERROR -> "-fx-text-fill: #C62828; -fx-font-weight: bold;";
                    case NORMAL -> "-fx-text-fill: #3A3A36;";
                });
            }
        });

        // Hinweisband für den Auswahlmodus (liegt über dem Garten)
        pickLabel = new Label();
        pickLabel.setFont(Font.font("System", FontWeight.BOLD, 13));
        pickLabel.setTextFill(Color.web("#0B2E52"));
        pickHint = new Label();
        pickHint.setTextFill(Color.web("#C62828"));
        Button nullButton = new Button("null übergeben");
        nullButton.setOnAction(e -> finishPick(null));
        Button cancelButton = new Button("Abbrechen");
        cancelButton.setOnAction(e -> cancelPick());
        VBox pickTexts = new VBox(2, pickLabel, pickHint);
        pickBanner = new HBox(10, pickTexts, nullButton, cancelButton);
        pickBanner.setAlignment(Pos.CENTER_LEFT);
        pickBanner.setPadding(new Insets(8, 12, 8, 12));
        pickBanner.setStyle("-fx-background-color: #FFF6D6; -fx-border-color: #E0B84A; -fx-border-width: 2;"
            + "-fx-background-radius: 10; -fx-border-radius: 10;");
        pickBanner.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        pickBanner.setVisible(false);
        StackPane boardWithBanner = new StackPane(board, pickBanner);
        StackPane.setAlignment(pickBanner, Pos.TOP_CENTER);
        StackPane.setMargin(pickBanner, new Insets(6, 0, 0, 0));

        // Chat unter dem Spielfeld: Antworten oben, Eingabe unten (unsichtbar bis onCommand)
        chatLines = new ListView<>();
        chatLines.setPrefHeight(150);
        chatLines.setFocusTraversable(false);
        chatLines.setStyle("-fx-font-family: 'Monospaced'; -fx-font-size: 13px;"
            + "-fx-control-inner-background: #2F2A4F; -fx-control-inner-background-alt: #2F2A4F;"
            + "-fx-text-fill: #F4ECFF; -fx-background-color: #2F2A4F;");
        chatLines.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(ChatLine line, boolean empty) {
                super.updateItem(line, empty);
                setText(empty || line == null ? null : line.text());
                setStyle("-fx-background-color: #2F2A4F; -fx-padding: 1 10;" + (empty || line == null ? ""
                    : line.input() ? "-fx-text-fill: #7AF7E8; -fx-font-weight: bold;"
                    : "-fx-text-fill: #F4ECFF;"));
            }
        });
        chatInput = new javafx.scene.control.TextField();
        chatInput.setPromptText("Befehl eingeben und Enter drücken");
        chatInput.setFont(Font.font("Monospaced", 14));
        chatInput.setStyle("-fx-background-color: #FAFAF7; -fx-background-radius: 8; -fx-border-color: #7C6BC4;"
            + "-fx-border-radius: 8; -fx-border-width: 2;");
        chatInput.setOnAction(e -> submitCommand());
        chatBox = new VBox(6, chatLines, chatInput);
        chatBox.setPadding(new Insets(6, 8, 8, 8));
        chatBox.setStyle("-fx-background-color: #2F2A4F;");
        VBox.setVgrow(chatLines, javafx.scene.layout.Priority.ALWAYS);
        VBox.setVgrow(chatBox, javafx.scene.layout.Priority.ALWAYS);
        chatBox.setVisible(false);
        chatBox.setManaged(false);

        root = new BorderPane();
        root.setCenter(new VBox(boardWithBanner, chatBox));
        root.setRight(inspectorScroll);
        root.setBottom(protokoll);

        stage = new Stage();
        stage.setTitle(title != null ? title : scenery == Scenery.BIKE_RENTAL && background == null
            ? "Welt – Velo-Verleih" : "Welt");
        Scene scene = new Scene(root);
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) cancelPick();
        });
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            Platform.exit();
            System.exit(0);
        });
        stage.show();

        showInspector();

        new AnimationTimer() {
            @Override
            public void handle(long now) {
                update();
            }
        }.start();
    }

    /** Wird bei jedem Bild (ca. 60x pro Sekunde) aufgerufen. */
    private void update() {
        // Ansichten von Figuren entfernen, die nicht mehr in der Welt sind
        views.entrySet().removeIf(e -> {
            if (figures.contains(e.getKey())) return false;
            board.getChildren().remove(e.getValue().group);
            return true;
        });
        for (Figure f : figures) {
            FigureView a = views.computeIfAbsent(f, this::newView);
            List<Figure> carried = carriedFigures(f);
            List<Image> carriedPictures = new ArrayList<>();
            for (Figure c : carried) carriedPictures.add(imageFor(c));
            a.update(f, labelsVisible && f == selected, pickType != null && pickType.isInstance(f), carried, carriedPictures);
            a.label.setVisible(labelsVisible);
        }
        // die ausgewählte Figur liegt immer zuoberst
        Figure sel = selected;
        if (sel != null && views.containsKey(sel)) views.get(sel).group.toFront();
        checkChanges();   // fängt auch Änderungen am Ende von main ab
        showInspector();
    }

    private void showInspector() {
        Figure f = selected;
        if (f != inspectedFigure || methodBox.getChildren().isEmpty() != (f == null)) {
            inspectedFigure = f;
            buildMethodButtons(f);
        }

        long now = System.currentTimeMillis();
        Map<String, Long> highlights = f == null ? Map.of() : highlightUntil.getOrDefault(f, Map.of());
        Map<String, String> previous = f == null ? Map.of() : previousValues.getOrDefault(f, Map.of());

        StringBuilder content = new StringBuilder();
        List<String[]> rows = new ArrayList<>();
        if (f != null) {
            for (Field field : allFields(f)) {
                String value = fieldValueAsText(field, f);
                boolean highlighted = highlights.getOrDefault(field.getName(), 0L) > now;
                String oldValue = highlighted ? previous.get(field.getName()) : null;
                rows.add(new String[]{typeName(field), field.getName(), value, oldValue});
                content.append(field.getName()).append(value).append(highlighted).append(';');
            }
            content.append(displayName(f)).append(f.getX()).append(f.getY());
        }
        if (content.toString().equals(lastInspectorContent) && !fieldBox.getChildren().isEmpty()) return;
        lastInspectorContent = content.toString();

        fieldBox.getChildren().clear();
        Label title = new Label("Inspector");
        title.setFont(Font.font("System", FontWeight.BOLD, 14));
        title.setTextFill(Color.web(TEXT));
        fieldBox.getChildren().add(title);

        if (f == null) {
            Label empty = new Label("Klicken Sie auf eine Figur,\num ihre Eigenschaften zu sehen.");
            empty.setTextFill(Color.web(TEXT_LIGHT));
            fieldBox.getChildren().add(empty);
            return;
        }

        Label obj = new Label(displayName(f));
        obj.setFont(Font.font("Monospaced", FontWeight.BOLD, 13));
        obj.setUnderline(true);
        obj.setTextFill(Color.web(TEXT));
        fieldBox.getChildren().add(obj);

        fieldBox.getChildren().add(headingLabel("Eigenschaften (Attribute)"));
        if (rows.isEmpty()) {
            fieldBox.getChildren().add(headingLabel("(noch keine)"));
        }
        for (String[] z : rows) {
            Label line = monoLabel(z[0] + " " + z[1] + " = " + z[2]);
            if (z[3] != null) {
                // frisch geändert: gelb hinterlegt, alter Wert dahinter
                line.setText(line.getText() + "  (war " + z[3] + ")");
                line.setWrapText(true);
                line.setStyle("-fx-background-color: #FFE89A; -fx-background-radius: 4; -fx-padding: 1 4;");
            }
            fieldBox.getChildren().add(line);
        }

        fieldBox.getChildren().add(new Separator());
        fieldBox.getChildren().add(headingLabel("Position (von Figure geerbt)"));
        fieldBox.getChildren().add(monoLabel("x = " + f.getX() + ",  y = " + f.getY()));
    }

    // ---------------------------------------------------------------
    // Methoden-Knöpfe: Methoden direkt auf dem ausgewählten Objekt aufrufen
    // ---------------------------------------------------------------

    private void buildMethodButtons(Figure f) {
        methodBox.getChildren().clear();
        if (f == null) return;

        methodBox.getChildren().add(new Separator());
        List<Method> own = ownMethods(f.getClass());
        methodBox.getChildren().add(headingLabel("Methoden – Klick ruft sie auf"));
        if (own.isEmpty()) {
            methodBox.getChildren().add(headingLabel("(noch keine)"));
        }
        for (Method m : own) {
            methodBox.getChildren().add(methodButton(f, m, false));
        }

        methodBox.getChildren().add(new Separator());
        methodBox.getChildren().add(headingLabel("Methoden (von Figure geerbt)"));
        for (Method m : figureMethods()) {
            methodBox.getChildren().add(methodButton(f, m, true));
        }
    }

    /** Alle Methoden der eigenen Klassen (ohne Figure), ohne static und private. */
    private static List<Method> ownMethods(Class<?> cls) {
        List<Method> methods = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Class<?> c = cls; c != null && c != Figure.class && c != Object.class; c = c.getSuperclass()) {
            List<Method> thisClass = new ArrayList<>();
            for (Method m : c.getDeclaredMethods()) {
                int mod = m.getModifiers();
                if (Modifier.isStatic(mod) || Modifier.isPrivate(mod) || m.isSynthetic() || m.isBridge()) continue;
                String key = m.getName() + java.util.Arrays.toString(m.getParameterTypes());
                if (seen.add(key)) thisClass.add(m);   // überschriebene nur einmal
            }
            thisClass.sort(Comparator.comparing(Method::getName));
            methods.addAll(thisClass);
        }
        return methods;
    }

    private static List<Method> figureMethods() {
        try {
            return List.of(Figure.class.getDeclaredMethod("moveForward"),
                           Figure.class.getDeclaredMethod("turnAround"),
                           Figure.class.getDeclaredMethod("moveUp"),
                           Figure.class.getDeclaredMethod("moveDown"),
                           Figure.class.getDeclaredMethod("moveLeft"),
                           Figure.class.getDeclaredMethod("moveRight"),
                           Figure.class.getDeclaredMethod("jumpTo", int.class, int.class),
                           Figure.class.getDeclaredMethod("say", String.class));
        } catch (NoSuchMethodException e) {
            return List.of();
        }
    }

    private Button methodButton(Figure f, Method m, boolean inherited) {
        Button button = new Button(signature(m));
        button.setFont(Font.font("Monospaced", 12));
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setStyle(inherited
            ? "-fx-background-color: #E9E9E3; -fx-text-fill: #2E2E2A; -fx-background-radius: 6;"
            : "-fx-background-color: #D3E5F8; -fx-text-fill: #0B2E52; -fx-background-radius: 6;");
        for (Class<?> type : m.getParameterTypes()) {
            if (!isEditableType(type)) {
                button.setDisable(true);
                button.setTooltip(new Tooltip("Werte vom Typ " + type.getSimpleName()
                    + " können hier nicht eingegeben werden. Rufen Sie die Methode in main auf."));
            }
        }
        button.setOnAction(e -> invokeByClick(f, m));
        return button;
    }

    /** z.B. "void tanken(int liter)" oder "int getEnergie()" */
    private static String signature(Method m) {
        StringBuilder sb = new StringBuilder();
        if (m.getReturnType() != void.class) sb.append(m.getReturnType().getSimpleName()).append(' ');
        sb.append(m.getName()).append('(');
        Parameter[] ps = m.getParameters();
        for (int i = 0; i < ps.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(ps[i].getType().getSimpleName()).append(' ').append(ps[i].getName());
        }
        return sb.append(')').toString();
    }

    private static boolean isEditableType(Class<?> t) {
        return Figure.class.isAssignableFrom(t)   // Objekt: im Garten anklicken
            || t.isEnum()                         // Enum: aus einer Liste wählen
            || t == int.class || t == long.class || t == double.class || t == float.class
            || t == boolean.class || t == char.class || t == String.class;
    }

    /** Fragt die Parameter ab und ruft die Methode im Hintergrund auf (JavaFX-Thread bleibt frei). */
    private void invokeByClick(Figure f, Method m) {
        cancelPick();
        collectArguments(f, m, 0, new Object[m.getParameterCount()], arguments -> runClick(f, m, arguments));
    }

    /**
     * Sammelt die Parameter nacheinander: einfache Werte per Dialog, Objekte durch Anklicken im Garten.
     * Ist alles beisammen, wird done aufgerufen. Bei Abbruch passiert nichts.
     */
    private void collectArguments(Figure f, Method m, int i, Object[] arguments, Consumer<Object[]> done) {
        if (i == arguments.length) {
            done.accept(arguments);
            return;
        }
        Parameter p = m.getParameters()[i];
        if (Figure.class.isAssignableFrom(p.getType())) {
            startPick(f, m, p, chosen -> {
                arguments[i] = chosen;
                collectArguments(f, m, i + 1, arguments, done);
            });
        } else {
            Object value = askValue(f, m, p);
            if (value == null) return;   // abgebrochen
            arguments[i] = value;
            collectArguments(f, m, i + 1, arguments, done);
        }
    }

    private void startPick(Figure f, Method m, Parameter p, Consumer<Figure> action) {
        pickType = p.getType();
        pickAction = action;
        pickLabel.setText(displayName(f) + "  ›  " + signature(m) + "\nKlicken Sie in der Welt auf ein Objekt vom Typ "
            + p.getType().getSimpleName() + " für «" + p.getName() + "».");
        pickHint.setText("");
        pickBanner.setVisible(true);
    }

    private void finishPick(Figure chosen) {
        Consumer<Figure> action = pickAction;
        cancelPick();
        if (action != null) action.accept(chosen);
    }

    private void cancelPick() {
        pickType = null;
        pickAction = null;
        if (pickBanner != null) pickBanner.setVisible(false);
    }

    private void runClick(Figure f, Method m, Object[] arguments) {
        List<String> texts = new ArrayList<>();
        for (Object a : arguments) texts.add(asText(a));
        selected = f;
        String callText = m.getName() + "(" + String.join(", ", texts) + ")";
        boolean traced = Relauncher.isTraced(m.getDeclaringClass());
        clickExecutor.submit(() -> {
            callState.get().byClick = true;
            checkChanges();   // ältere Änderungen nicht diesem Klick zuschreiben
            if (!traced) appendLog("Klick  ›  " + displayName(f) + "  ›  " + callText, Kind.CLICK);
            runningClick = m.getName() + "()";
            try {
                m.setAccessible(true);
                Object result = m.invoke(f, arguments);
                checkChanges();
                if (!traced && m.getReturnType() != void.class) {
                    appendLog(displayName(f) + "  ›  " + m.getName() + "()  ›  liefert " + asText(result),
                        Kind.RETURN_VALUE);
                }
            } catch (InvocationTargetException ex) {
                checkChanges();
                if (traced) return;   // "bricht ab: ..." steht schon im Protokoll
                Throwable cause = ex.getCause();
                appendLog("Fehler in " + m.getName() + "():  " + cause.getClass().getSimpleName()
                    + (cause.getMessage() != null ? " – " + cause.getMessage() : ""), Kind.ERROR);
            } catch (ReflectiveOperationException | RuntimeException ex) {
                appendLog("Fehler beim Aufruf von " + m.getName() + "():  " + ex.getMessage(), Kind.ERROR);
            } finally {
                runningClick = null;
            }
        });
    }

    /** Dialog für einen Parameter. Gibt null zurück, wenn abgebrochen wurde. */
    private Object askValue(Figure f, Method m, Parameter p) {
        if (p.getType().isEnum()) {
            List<Object> constants = List.of(p.getType().getEnumConstants());
            javafx.scene.control.ChoiceDialog<Object> choice = new javafx.scene.control.ChoiceDialog<>(constants.get(0), constants);
            choice.setTitle("Methode aufrufen");
            choice.setHeaderText(displayName(f) + "  ›  " + signature(m));
            choice.setContentText(p.getType().getSimpleName() + " " + p.getName() + " =");
            return choice.showAndWait().orElse(null);
        }
        String message = null;
        while (true) {
            TextInputDialog dialog = new TextInputDialog(p.getType() == boolean.class ? "true" : "");
            dialog.setTitle("Methode aufrufen");
            dialog.setHeaderText(displayName(f) + "  ›  " + signature(m)
                + (message != null ? "\n\n" + message : ""));
            dialog.setContentText(p.getType().getSimpleName() + " " + p.getName() + " =");
            Optional<String> input = dialog.showAndWait();
            if (input.isEmpty()) return null;
            String t = input.get().trim();
            try {
                Class<?> type = p.getType();
                if (type == int.class) return Integer.parseInt(t);
                if (type == long.class) return Long.parseLong(t);
                if (type == double.class) return Double.parseDouble(t);
                if (type == float.class) return Float.parseFloat(t);
                if (type == boolean.class) {
                    if (t.equals("true") || t.equals("false")) return Boolean.parseBoolean(t);
                    throw new IllegalArgumentException();
                }
                if (type == char.class) {
                    if (t.length() == 1) return t.charAt(0);
                    throw new IllegalArgumentException();
                }
                return input.get();   // String: so wie eingegeben
            } catch (IllegalArgumentException ex) {
                message = "«" + t + "» ist kein gültiger Wert vom Typ " + p.getType().getSimpleName() + ".";
            }
        }
    }

    private static Label headingLabel(String text) {
        Label l = new Label(text);
        l.setTextFill(Color.web(TEXT_LIGHT));
        l.setFont(Font.font("System", FontWeight.SEMI_BOLD, 12));
        return l;
    }

    private static Label monoLabel(String text) {
        Label l = new Label(text);
        l.setFont(Font.font("Monospaced", 13));
        l.setTextFill(Color.web(TEXT));
        return l;
    }

    private FigureView newView(Figure f) {
        FigureView a = new FigureView(f, imageFor(f));
        a.group.setOnMouseClicked(e -> figureClicked(f));
        board.getChildren().add(1, a.group);   // neue Figuren liegen unter den bisherigen (z.B. ein Häufchen unter dem Hund)
        return a;
    }

    /** Klick auf eine Figur im Garten: auswählen – oder im Auswahlmodus als Parameter übergeben. */
    private void figureClicked(Figure f) {
        if (pickType == null) {
            selected = f;
        } else if (pickType.isInstance(f)) {
            finishPick(f);
        } else {
            pickHint.setText(displayName(f) + " ist kein " + pickType.getSimpleName() + ".");
        }
    }

    /**
     * Figuren, auf die f mit einem Attribut (oder einer Liste) verweist und die nicht (mehr) in der Welt
     * stehen – z.B. das Häufchen, das der ZooKeeper trägt, oder alles in ArrayList<Item> backpack.
     * Sie werden klein bei f angezeigt (höchstens vier).
     */
    private static List<Figure> carriedFigures(Figure f) {
        List<Figure> carried = new ArrayList<>();
        for (Field field : allFields(f)) {
            try {
                Object value = field.get(f);
                if (value instanceof Figure other && other.world == null) {
                    carried.add(other);
                } else if (value instanceof java.util.Collection<?> c) {
                    for (Object element : new ArrayList<>(c)) {
                        if (element instanceof Figure other && other.world == null) carried.add(other);
                    }
                }
            } catch (IllegalAccessException | RuntimeException ignored) { }
        }
        return carried.size() > 4 ? carried.subList(0, 4) : carried;
    }

    /**
     * Bild einer Figur: zuerst nach ihrem Attribut name (Hammer → hammer.png, Schlüssel → schluessel.png),
     * sonst nach dem Klassennamen (Dog → dog.png).
     */
    private Image imageFor(Figure f) {
        String name = nameOf(f);
        if (name != null) {
            String key = name.toLowerCase()
                .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace(' ', '-');
            Image byName = imagesByName.computeIfAbsent(key, k -> {
                URL url = World.class.getResource("/images/" + k + ".png");
                return Optional.ofNullable(url == null ? null : new Image(url.toExternalForm()));
            }).orElse(null);
            if (byName != null) return byName;
        }
        return imageFor(f.getClass());
    }

    private static String nameOf(Figure f) {
        for (Field field : allFields(f)) {
            if (field.getName().equals("name") && field.getType() == String.class) {
                try {
                    return (String) field.get(f);
                } catch (IllegalAccessException ignored) { }
            }
        }
        return null;
    }

    /** Sucht ein Bild unter /images/<klassenname>.png, z.B. /images/dog.png */
    private Image imageFor(Class<?> cls) {
        return images.computeIfAbsent(cls, k -> {
            Class<?> c = k;
            while (c != null && c != Figure.class) {
                URL url = World.class.getResource("/images/" + c.getSimpleName().toLowerCase() + ".png");
                if (url != null) return new Image(url.toExternalForm());
                c = c.getSuperclass();
            }
            return null;
        });
    }

    /** Die grafische Darstellung einer Figur. */
    private static class FigureView {
        final Group group = new Group();
        final Node body;
        final Rectangle selectionFrame;
        final Rectangle candidateFrame;   // im Auswahlmodus: dieses Objekt passt
        final Group carriedIcon = new Group();
        List<Figure> carriedShown = List.of();
        final Label label;
        final Label bubble;
        double px, py;

        FigureView(Figure f, Image picture) {
            px = BORDER + f.getX() * CELL;
            py = BORDER + f.getY() * CELL;

            selectionFrame = new Rectangle(1, 1, CELL - 2, CELL - 2);
            selectionFrame.setFill(Color.color(1, 1, 1, 0.25));
            selectionFrame.setStroke(Color.web("#378ADD"));
            selectionFrame.setStrokeWidth(2);
            selectionFrame.setArcWidth(8);
            selectionFrame.setArcHeight(8);

            candidateFrame = new Rectangle(1, 1, CELL - 2, CELL - 2);
            candidateFrame.setFill(Color.color(1, 0.85, 0.3, 0.25));
            candidateFrame.setStroke(Color.web("#E0A100"));
            candidateFrame.setStrokeWidth(2.5);
            candidateFrame.getStrokeDashArray().addAll(6.0, 4.0);
            candidateFrame.setArcWidth(8);
            candidateFrame.setArcHeight(8);
            candidateFrame.setVisible(false);

            // weicher Schatten unter der Figur
            Ellipse shadow = new Ellipse(CELL / 2.0, CELL - 9, CELL * 0.32, CELL * 0.1);
            shadow.setFill(Color.color(0, 0, 0, 0.22));

            if (picture != null) {
                ImageView iv = new ImageView(picture);
                iv.setFitWidth(CELL - 4);
                iv.setFitHeight(CELL - 4);
                iv.setPreserveRatio(true);
                iv.setSmooth(true);
                iv.setLayoutX(2);
                iv.setLayoutY(-4);
                body = iv;
            } else {
                // Ersatz-Darstellung: farbiger Kreis mit Anfangsbuchstaben
                String name = f.getClass().getSimpleName();
                Color tint = Color.hsb(Math.abs(name.hashCode()) % 360, 0.45, 0.85);
                Circle circle = new Circle(CELL / 2.0, CELL / 2.0 - 4, CELL / 2.0 - 8, tint);
                circle.setStroke(Color.WHITE);
                circle.setStrokeWidth(2);
                Text letter = new Text(name.substring(0, 1));
                letter.setFont(Font.font("System", FontWeight.BOLD, 18));
                letter.setFill(Color.WHITE);
                letter.setX(CELL / 2.0 - 6);
                letter.setY(CELL / 2.0 + 2);
                body = new Group(circle, letter);
            }

            label = new Label();
            label.setFont(Font.font("Monospaced", 10));
            label.setStyle("-fx-background-color: rgba(255,255,255,0.8); -fx-background-radius: 6; -fx-padding: 0 4;");
            label.setLayoutY(CELL - 8);

            bubble = new Label();
            bubble.setStyle("-fx-background-color: white; -fx-border-color: #888780;"
                + "-fx-background-radius: 8; -fx-border-radius: 8; -fx-padding: 3 8; -fx-font-size: 12px;");
            bubble.setLayoutX(CELL / 2.0);
            bubble.setLayoutY(-26);
            bubble.setVisible(false);

            carriedIcon.setLayoutX(CELL - 20);
            carriedIcon.setLayoutY(CELL - 30);

            group.getChildren().addAll(selectionFrame, candidateFrame, shadow, body, carriedIcon, label, bubble);
        }

        /** Kleine Abbilder der getragenen Objekte unten rechts an der Figur (nebeneinander nach links). */
        private void showCarried(List<Figure> carried, List<Image> pictures) {
            if (carried.equals(carriedShown)) return;
            carriedShown = List.copyOf(carried);
            carriedIcon.getChildren().clear();
            for (int i = 0; i < carried.size(); i++) {
                Group icon = new Group();
                icon.setLayoutX(-i * 18);
                Circle back = new Circle(11, 11, 12, Color.WHITE);
                back.setStroke(Color.web("#E0A100"));
                back.setStrokeWidth(1.5);
                icon.getChildren().add(back);
                Image picture = pictures.get(i);
                if (picture != null) {
                    ImageView iv = new ImageView(picture);
                    iv.setFitWidth(20);
                    iv.setFitHeight(20);
                    iv.setPreserveRatio(true);
                    iv.setLayoutX(1);
                    iv.setLayoutY(1);
                    icon.getChildren().add(iv);
                } else {
                    Text letter = new Text(carried.get(i).getClass().getSimpleName().substring(0, 1));
                    letter.setFont(Font.font("System", FontWeight.BOLD, 12));
                    letter.setX(7);
                    letter.setY(16);
                    icon.getChildren().add(letter);
                }
                carriedIcon.getChildren().add(icon);
            }
        }

        void update(Figure f, boolean isSelected, boolean isCandidate, List<Figure> carried, List<Image> carriedPictures) {
            double targetX = BORDER + f.getX() * CELL;
            double targetY = BORDER + f.getY() * CELL;
            if (f.takeJump()) {            // nach jumpTo(...): sofort dort, ohne zu gleiten
                px = targetX;
                py = targetY;
            }
            px += (targetX - px) * 0.15;   // weiche Bewegung
            py += (targetY - py) * 0.15;
            group.setLayoutX(px);
            group.setLayoutY(py);

            if (body instanceof ImageView) body.setScaleX(f.getDirection());
            selectionFrame.setVisible(isSelected);
            candidateFrame.setVisible(isCandidate);
            showCarried(carried, carriedPictures);
            // Volle Beschriftung "Rex : Dog" nur für die ausgewählte Figur oder unter der Maus,
            // sonst nur "Rex" – so überlappen sich benachbarte Figuren nicht.
            String fullName = displayName(f);
            boolean full = isSelected || group.isHover();
            int separatorIndex = fullName.indexOf(" : ");
            label.setText(full || separatorIndex < 0 ? fullName : fullName.substring(0, separatorIndex));
            label.setLayoutX((CELL - label.getWidth()) / 2);   // zentriert unter der Figur

            String text = f.getSpeechBubble();
            bubble.setVisible(text != null);
            if (text != null) bubble.setText(text);
        }
    }
}
