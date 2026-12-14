package zork;

import engine.World;

public class Main {

    public static void main(String[] args) {
        World world = new World(13, 8, "campus");   // Bild images/backgrounds/campus.png
        world.setTitle("Welt – Zork");
        world.setDelay(250);
        world.setInspectorVisible(false);            // nur Raumbild und Chat
        world.setProtocolVisible(false);
        world.setLabelsVisible(false);               // keine Beschriftung unter der Figur
        world.setChatLabels("Du", "Game");           // Du: go east  /  Game: Ich bin im Hörsaal ...

        // Aufgabe 1: Spiel erzeugen und starten
        Game game = new Game(world);
        game.start();
    }
}
