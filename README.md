# OOP-Welt – Zork (Musterlösung Tag 8)

Musterlösung zu den Dokumenten von Tag 8 («Interfaces und JUnit»). Basis ist die Musterlösung von Tag 6.
Neu sind die folgenden Teile, im Code mit «Tag 8» markiert:

- **Interfaces im Zork (Dokument 02):** `Edible` und `Usable`, die Klassen `Food`, `Lamp` und `Note`, die Befehle `eat` und `use` in `Player` und `Game`.
- **JUnit (Dokumente 03 und 04):** die neuen Testklassen `ItemTest`, `InventoryTest`, `FoodTest` und `UsableTest` sowie die Erweiterung von `CommandTest`.
- **Exceptions (Dokument 04):** Die Prüfung der Energie in `Food` (0 bis 100) und `UnknownCommandException` mit `Command.checkKnown()`.

Ein kleines Textadventure auf der Engine der [OOP-Welt](https://github.com/bbwrl/oop-welt).
Das Fenster zeigt den Raum als Bild, darunter einen **Chat** für die Befehle
(«Du: go east» – «Game: Ich bin im Hörsaal …»).
Inspector und Protokoll der OOP-Welt sind ausgeblendet (in `Main`: `setInspectorVisible(false)`,
`setProtocolVisible(false)`) und lassen sich bei Bedarf wieder einschalten.

Ziel: vom Campus den Weg in die Taverne finden.

## Projekt öffnen und starten

1. IntelliJ: **File › Open** und den Ordner `oop-zork-welt` (bzw. die Datei `pom.xml`) wählen.
   Maven lädt JavaFX automatisch herunter.
2. Als SDK **Java 21** (oder neuer) wählen.
3. `src/main/java/zork/Main.java` öffnen und auf den grünen Pfeil neben `main` klicken.

Alternative im Terminal: `mvn javafx:run` · Tests: `mvn test`

> **Wichtig:** `new World(...)` muss die erste Zeile in `main` sein (siehe OOP-Welt).

## Befehle im Chat

| Befehl | Wirkung |
|---|---|
| `go north` / `east` / `south` / `west` | durch die Tür in den Nachbarraum |
| `back` | in den vorherigen Raum zurück |
| `take hammer` | Gegenstand aufheben und in den Rucksack packen |
| `drop hammer` | Gegenstand hier ablegen |
| `look` | Raum beschreiben |
| `inventory` | Inhalt des Rucksacks |
| `map` | alle Räume mit ihren Ausgängen |
| `help` | Hilfe |

## Räume und Richtungen

In jedem Bild schaut man nach **Norden**: Die Tür geradeaus führt nach Norden, die linke Wand nach
Westen, die rechte nach Osten, der Pfeil am unteren Rand nach Süden. Über jedem Durchgang steht ein Schild.

```
  Taverne ── Campus ── Hörsaal
               │
            G-Block ── Sekretariat
```

Jeder Raum kennt seine Nachbarn über eine `HashMap<Direction, Room>`.
`campus.connect(Direction.EAST, lectureHall)` setzt Hin- und Rückweg auf einmal.

Türfelder (13 x 8 Felder): Nord (6, 5), Ost (11, 6), Süd (6, 7), West (1, 6).

## Aufbau

```
src/main/java/
├── engine/          ← Die Engine der OOP-Welt (nicht verändern)
└── zork/            ← Hier arbeitest du
    ├── Main.java          Welt erzeugen, Inspector/Protokoll ausblenden, Chat einschalten, Spiel starten
    ├── Game.java          Räume, Gegenstände, Befehle aus dem Chat ausführen
    ├── Room.java          Raum mit HashMap<Direction, Room> exits und ArrayList<Item> items
    ├── Direction.java     enum: north, east, south, west – mit Gegenrichtung und Türfeld
    ├── Player.java        Spielfigur (extends Figure): go, goBack, take, drop, look, …
    ├── Item.java          Gegenstand (extends Figure): name, description, weight
    ├── Command.java       eine eingetippte Zeile, z.B. "go north"
    └── CommandWord.java   enum der bekannten Befehle
src/main/resources/images/
├── player.png, hammer.png, schluessel.png
└── backgrounds/   campus.png, lecture-hall.png, tavern.png, g-block.png, office.png
tools/             ← Python-Skript und SVG-Vorlagen, mit denen die Bilder erzeugt wurden
```

> **Konvention (wie in der OOP-Welt):** Alle Bezeichner im Code sind englisch, Befehle im Chat sind
> englisch wie im Original-Zork (`go west`), Antworten des Spiels deutsch.

## Ergänzungen der Engine gegenüber der OOP-Welt

Die Engine ist eine Kopie aus `oop-welt`, nur ergänzt (alles Bisherige funktioniert gleich):

| Neu | Wirkung |
|---|---|
| `new World(13, 8, "campus")` | Bild `images/backgrounds/campus.png` als Hintergrund |
| `world.setBackground("tavern")` | Hintergrundbild wechseln |
| `world.onCommand(text -> …)` | Chat unter dem Bild einschalten; jede Zeile geht an diese Methode |
| `world.print("…")` | Text im Chat ausgeben; `say(...)` erscheint dort ebenfalls |
| `world.setTitle("…")` | Fenstertitel |
| `world.setInspectorVisible(false)` | Inspector ausblenden |
| `world.setProtocolVisible(false)` | Protokoll ausblenden |
| `world.setLabelsVisible(false)` | Beschriftung und Auswahlrahmen unter den Figuren ausblenden |
| `world.setChatLabels("Du", "Game")` | Chat-Zeilen beschriften: «Du: go east», «Game: …» |
| `jumpTo(x, y)` in `Figure` | direkt auf ein Feld springen (z.B. nach einem Raumwechsel) |
| Enum-Parameter | Methoden-Knöpfe im Inspector fragen mit einer Auswahlliste nach dem Wert |
| Listen von Figuren | was in einer `ArrayList<Item>` steckt und nicht in der Welt steht, erscheint klein bei der Figur |
| Bild nach Namen | eine Figur mit `name = "Hammer"` bekommt `hammer.png` (sonst wie bisher nach Klassenname) |

## Geschichte

1. Commit: ursprüngliche Vorlage (Clean-Code-Übung)
2. Commit: bereinigte Konsolenversion
3. Commit: Umbau auf die Engine der OOP-Welt mit Raumbildern und Chat
4. Commit: Inspector und Protokoll ausgeblendet
5. Commit: Chat mit «Du» und «Game», keine Beschriftung unter der Figur
6. Commit: Befehle englisch wie im Original-Zork
7. Musterlösung Tag 6: Anrede «du», null statt Optional, ArrayList als Stapel für back, Maximalgewicht (Aufgabe 7.2)
