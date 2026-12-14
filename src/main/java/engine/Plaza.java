package engine;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.Random;

/**
 * Zeichnet den Hintergrund des Velo-Verleihs (Scenery.BIKE_RENTAL):
 * links ein Rasenstreifen mit Bäumen und einer Bank, in der Mitte ein gepflasterter Vorplatz,
 * oben rechts der begehbare Laden (rund ein Viertel des Spielfelds) mit Tür unten.
 * Rein dekorativ – Wände halten niemanden auf, Figuren können überall hin.
 *
 * Bei 14 x 8 Feldern:
 *   Laden        Spalten 8–13, Zeilen 0–3
 *   Tür          (10, 3)  – davor auf dem Platz (10, 4)
 *   Velo-Ständer (8, 0), (9, 0), (10, 0)
 *   Ladestation  (12, 0), (13, 0)
 *   Theke        (13, 2)
 */
final class Plaza {

    private Plaza() { }

    /** Erste Spalte des Ladens. */
    static int storeLeft(int width) {
        return Math.max(1, width - 6);
    }

    /** Anzahl Zeilen des Ladens (von oben). */
    static int storeRows(int height) {
        return Math.max(2, height / 2);
    }

    /** Spalte der Tür in der unteren Ladenwand. */
    static int doorColumn(int width) {
        return Math.min(width - 1, storeLeft(width) + 2);
    }

    /**
     * @param width  Anzahl Felder horizontal
     * @param height Anzahl Felder vertikal
     * @param cell   Grösse eines Feldes in Pixeln
     * @param border Breite des Rands rundherum in Pixeln
     */
    static Canvas draw(int width, int height, int cell, int border) {
        double fieldW = width * cell;
        double fieldH = height * cell;
        double w = fieldW + 2.0 * border;
        double h = fieldH + 2.0 * border;
        Canvas canvas = new Canvas(w, h);
        GraphicsContext g = canvas.getGraphicsContext2D();
        Random random = new Random(width * 17L + height);
        double ox = border, oy = border;
        int parkColumns = width >= 8 ? 2 : 1;
        double parkRight = ox + parkColumns * cell;

        int left = storeLeft(width);
        int rows = storeRows(height);
        int door = doorColumn(width);
        double sx = ox + left * cell;              // linke Innenkante des Ladens
        double sy = oy;                            // obere Innenkante
        double sw = (width - left) * cell;
        double sh = rows * cell;

        // 1) Strasse unten
        g.setFill(Color.web("#5B5E63"));
        g.fillRect(0, h - border, w, border);
        g.setStroke(Color.web("#E8E3D6"));
        g.setLineWidth(3);
        g.setLineDashes(18, 14);
        g.strokeLine(0, h - border / 2.0, w, h - border / 2.0);
        g.setLineDashes((double[]) null);
        g.setFill(Color.web("#B9B4A8"));
        g.fillRect(0, h - border - 6, w, 6);       // Randstein

        // 2) Pflaster für den ganzen Platz
        paving(g, random, 0, 0, w, h - border - 6, cell);

        // 3) Rasenstreifen links mit Bäumen und Bank
        g.setFill(Color.web("#8DBF5A"));
        g.fillRoundRect(-20, oy - 10, parkRight + 20 - 6, fieldH + 20, 30, 30);
        g.setStroke(Color.web("#A9A393"));
        g.setLineWidth(4);
        g.strokeRoundRect(-20, oy - 10, parkRight + 20 - 6, fieldH + 20, 30, 30);
        for (int i = 0; i < (parkRight * fieldH) / 120; i++) {
            double gx = random.nextDouble() * (parkRight - 12);
            double gy = oy + random.nextDouble() * fieldH;
            g.setStroke(random.nextBoolean() ? Color.web("#78AA48") : Color.web("#A3D070"));
            g.setLineWidth(1);
            g.strokeLine(gx, gy, gx + (random.nextDouble() - 0.5) * 3, gy - 3 - random.nextDouble() * 3);
        }
        if (height >= 4) bench(g, parkRight / 2.0 - cell * 0.7, oy + 3.35 * cell, cell);
        for (int y = 0; y < height; y += 2) {
            double tx = parkRight / 2.0 + (random.nextDouble() - 0.5) * cell * 0.5;
            double ty = oy + (y + 0.6) * cell + (random.nextDouble() - 0.5) * 6;
            tree(g, random, tx, ty, cell * 0.62);
        }

        // 4) Laden: Dach rundherum (im Rand), Holzboden innen
        g.setFill(Color.color(0, 0, 0, 0.18));
        g.fillRect(sx - 14, sy + sh, sw + border + 14, 10);              // Schatten auf dem Platz
        g.setFill(Color.web("#4A5560"));
        g.fillRect(sx - 8, 0, sw + border + 8, sh + border + 8);         // Mauer / Dachrand
        floor(g, sx, sy, sw, sh, cell);

        // Einrichtung
        for (int x = left; x < Math.min(left + 3, width); x++) {
            bikeStand(g, ox + x * cell, sy, cell);
        }
        if (width - left >= 5) chargingPad(g, ox + (width - 2) * cell, sy, cell, 2);
        counter(g, ox + (width - 1) * cell, sy + (rows - 2) * cell, cell);
        plant(g, sx + cell * 0.5, sy + (rows - 0.5) * cell, cell);

        // Tür in der unteren Wand: Lücke, Fussmatte innen, Markise aussen
        double dx = ox + door * cell;
        double wallY = sy + sh;
        g.setFill(Color.web("#C9A27A"));
        g.fillRect(dx, wallY - 2, cell, 10);
        g.setFill(Color.web("#7A3B2E"));
        g.fillRoundRect(dx + 6, wallY - cell * 0.45, cell - 12, cell * 0.38, 6, 6);
        for (int i = 0; i < 6; i++) {
            g.setFill(i % 2 == 0 ? Color.web("#D8434E") : Color.web("#F6F1E7"));
            g.fillRect(dx - 6 + i * (cell + 12) / 6.0, wallY + 8, (cell + 12) / 6.0, 8);
        }

        // Wände (über den Boden gezeichnet, damit sie klar sichtbar sind)
        g.setFill(Color.web("#E9E1CF"));
        g.fillRect(sx - 8, sy - 8, 8, sh + 16);                          // links
        g.fillRect(sx - 8, wallY, dx - (sx - 8), 8);                     // unten bis zur Tür
        g.fillRect(dx + cell, wallY, (ox + fieldW + 8) - (dx + cell), 8); // unten ab der Tür
        g.fillRect(sx - 8, sy - 8, sw + 16, 8);                          // oben
        g.fillRect(ox + fieldW, sy - 8, 8, sh + 16);                     // rechts
        // Fenster in der linken Wand
        g.setFill(Color.web("#8EC3E6"));
        for (int r = 0; r < rows; r++) g.fillRect(sx - 6, sy + r * cell + 10, 4, cell - 20);

        // Schild im oberen Rand über dem Laden
        double signW = Math.min(sw - 16, 260), signX = sx + (sw - signW) / 2, signY = 6;
        g.setFill(Color.web("#F6F1E7"));
        g.fillRoundRect(signX, signY, signW, border - 20, 10, 10);
        g.setStroke(Color.web("#D8434E"));
        g.setLineWidth(2);
        g.strokeRoundRect(signX, signY, signW, border - 20, 10, 10);
        g.setFill(Color.web("#D8434E"));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFont(Font.font("System", FontWeight.BOLD, 15));
        g.fillText("VELO BLITZ  ·  Velo-Verleih", signX + signW / 2, signY + (border - 20) / 2.0);

        // 5) Feines Raster, damit die Felder zählbar bleiben
        g.setStroke(Color.color(0, 0, 0, 0.10));
        g.setLineWidth(1);
        for (int x = 0; x <= width; x++) {
            g.strokeLine(ox + x * cell + 0.5, oy, ox + x * cell + 0.5, oy + fieldH);
        }
        for (int y = 0; y <= height; y++) {
            g.strokeLine(ox, oy + y * cell + 0.5, ox + fieldW, oy + y * cell + 0.5);
        }

        // 6) Laternen oben auf dem Trottoir (links vom Laden)
        for (double lx = parkRight + cell * 1.5; lx < sx - cell * 0.5; lx += cell * 3) {
            lamp(g, lx, border * 0.5);
        }
        return canvas;
    }

    // ---------------------------------------------------------------
    // Einzelne Elemente
    // ---------------------------------------------------------------

    private static void paving(GraphicsContext g, Random z, double x0, double y0, double x1, double y1, int cell) {
        g.setFill(Color.web("#D9D2C3"));
        g.fillRect(x0, y0, x1 - x0, y1 - y0);
        double stoneW = cell / 2.0;
        double stoneH = cell / 3.0;
        int row = 0;
        for (double y = y0; y < y1; y += stoneH, row++) {
            double shift = (row % 2) * stoneW / 2;
            for (double x = x0 - shift; x < x1; x += stoneW) {
                double tone = 0.80 + z.nextDouble() * 0.07;
                g.setFill(Color.hsb(40, 0.10, tone));
                g.fillRoundRect(x + 1, y + 1, stoneW - 2, stoneH - 2, 4, 4);
            }
        }
    }

    private static void floor(GraphicsContext g, double x, double y, double w, double h, int cell) {
        g.setFill(Color.web("#D8B48A"));
        g.fillRect(x, y, w, h);
        double plank = cell / 4.0;
        int row = 0;
        for (double py = y; py < y + h; py += plank, row++) {
            g.setFill(row % 2 == 0 ? Color.web("#D2AC80") : Color.web("#DDBB93"));
            g.fillRect(x, py, w, plank - 1);
            g.setFill(Color.web("#B98F63"));
            double offset = (row * 37) % cell;
            for (double px = x + offset; px < x + w; px += cell * 1.5) g.fillRect(px, py, 1, plank - 1);
        }
    }

    private static void tree(GraphicsContext g, Random z, double x, double y, double r) {
        g.setFill(Color.color(0, 0, 0, 0.20));
        g.fillOval(x - r * 0.8 + r * 0.3, y - r * 0.5 + r * 0.5, r * 1.8, r * 1.1);
        g.setFill(Color.web("#6B4A2B"));
        g.fillRect(x - r * 0.1, y, r * 0.2, r * 0.5);
        Color dark = Color.hsb(105 + z.nextDouble() * 20, 0.60, 0.45 + z.nextDouble() * 0.06);
        g.setFill(dark);
        g.fillOval(x - r, y - r * 1.15, r * 2, r * 1.7);
        g.setFill(dark.deriveColor(0, 1, 1.22, 1));
        g.fillOval(x - r * 0.8, y - r * 1.2, r * 1.15, r * 1.15);
        g.fillOval(x - r * 0.2, y - r * 1.05, r * 1.05, r * 1.05);
        g.setFill(dark.deriveColor(-8, 0.85, 1.5, 1));
        g.fillOval(x - r * 0.55, y - r * 1.05, r * 0.55, r * 0.45);
    }

    private static void bench(GraphicsContext g, double x, double y, int cell) {
        double bw = cell * 1.4, bh = cell * 0.32;
        g.setFill(Color.color(0, 0, 0, 0.18));
        g.fillRoundRect(x + 3, y + 4, bw, bh, 6, 6);
        g.setFill(Color.web("#9C6B3E"));
        g.fillRoundRect(x, y, bw, bh, 6, 6);
        g.setStroke(Color.web("#7A5230"));
        g.setLineWidth(1.5);
        for (int i = 1; i < 3; i++) g.strokeLine(x + 3, y + i * bh / 3, x + bw - 3, y + i * bh / 3);
        g.setFill(Color.web("#3E3E3E"));
        g.fillRect(x + 6, y + bh, 4, 6);
        g.fillRect(x + bw - 10, y + bh, 4, 6);
    }

    private static void bikeStand(GraphicsContext g, double x, double y, int cell) {
        g.setStroke(Color.web("#6F757D"));
        g.setLineWidth(3);
        g.setLineCap(StrokeLineCap.ROUND);
        double cx = x + cell / 2.0;
        g.strokeArc(cx - cell * 0.3, y + cell * 0.2, cell * 0.6, cell * 0.5, 0, 180, ArcType.OPEN);
        g.strokeLine(cx - cell * 0.3, y + cell * 0.45, cx - cell * 0.3, y + cell * 0.75);
        g.strokeLine(cx + cell * 0.3, y + cell * 0.45, cx + cell * 0.3, y + cell * 0.75);
        g.setLineCap(StrokeLineCap.SQUARE);
    }

    private static void chargingPad(GraphicsContext g, double x, double y, int cell, int columns) {
        double pw = columns * cell;
        g.setFill(Color.web("#2F7FB8", 0.22));
        g.fillRoundRect(x + 3, y + 3, pw - 6, cell - 6, 10, 10);
        g.setStroke(Color.web("#2F7FB8"));
        g.setLineWidth(2);
        g.setLineDashes(6, 4);
        g.strokeRoundRect(x + 3, y + 3, pw - 6, cell - 6, 10, 10);
        g.setLineDashes((double[]) null);
        // Ladesäule in der Mitte an der Wand, mit Blitz
        double px = x + pw / 2 - 4, py = y + 2;
        g.setFill(Color.web("#2E3A46"));
        g.fillRoundRect(px, py, 8, 20, 4, 4);
        g.setFill(Color.web("#F7C948"));
        g.fillPolygon(new double[]{px + 5, px + 2, px + 4, px + 3, px + 7, px + 5},
                      new double[]{py + 3, py + 11, py + 11, py + 18, py + 9, py + 9}, 6);
    }

    /** Teppich hinter der Theke – die Theke selbst ist die Figur Store. */
    private static void counter(GraphicsContext g, double x, double y, int cell) {
        g.setFill(Color.web("#2F6F6B", 0.35));
        g.fillRoundRect(x + 2, y + 2, cell - 4, 2 * cell - 4, 10, 10);
        g.setStroke(Color.web("#2F6F6B"));
        g.setLineWidth(1.5);
        g.strokeRoundRect(x + 2, y + 2, cell - 4, 2 * cell - 4, 10, 10);
    }

    private static void plant(GraphicsContext g, double cx, double cy, int cell) {
        double r = cell * 0.22;
        g.setFill(Color.web("#B5651D"));
        g.fillOval(cx - r * 0.8, cy - r * 0.2, r * 1.6, r * 1.4);
        g.setFill(Color.web("#3E8E41"));
        g.fillOval(cx - r, cy - r * 1.2, r * 1.2, r * 1.2);
        g.fillOval(cx - r * 0.2, cy - r * 1.3, r * 1.2, r * 1.2);
        g.setFill(Color.web("#5DB761"));
        g.fillOval(cx - r * 0.6, cy - r * 1.6, r * 1.1, r * 1.1);
    }

    private static void lamp(GraphicsContext g, double x, double y) {
        g.setFill(Color.color(0, 0, 0, 0.18));
        g.fillOval(x - 6, y + 4, 16, 8);
        g.setFill(Color.web("#3A3F45"));
        g.fillOval(x - 6, y - 6, 12, 12);
        g.setFill(Color.web("#FFE7A0"));
        g.fillOval(x - 3, y - 3, 6, 6);
    }
}
