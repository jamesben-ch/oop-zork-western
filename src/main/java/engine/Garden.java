package engine;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.util.Random;

/**
 * Zeichnet den Hintergrund der Welt als Gartenlandschaft:
 * Rasen-Tiles, Wege, Blumen und ein Rand aus Bäumen und Büschen.
 * Rein dekorativ – Figuren können überall hin.
 */
final class Garden {

    private Garden() { }

    /**
     * @param breite Anzahl Felder horizontal
     * @param hoehe  Anzahl Felder vertikal
     * @param zelle  Grösse eines Feldes in Pixeln
     * @param rand   Breite des Baumrands rund um das Spielfeld in Pixeln
     */
    static Canvas draw(int width, int height, int cell, int border) {
        double w = width * cell + 2.0 * border;
        double h = height * cell + 2.0 * border;
        Canvas canvas = new Canvas(w, h);
        GraphicsContext g = canvas.getGraphicsContext2D();
        Random random = new Random(width * 31L + height);   // gleiche Grösse → gleicher Garten

        // 1) Dunklerer Rasen im Randbereich
        g.setFill(Color.web("#5E8F3A"));
        g.fillRect(0, 0, w, h);
        for (int i = 0; i < w * h / 180; i++) {
            grassBlade(g, random, random.nextDouble() * w, random.nextDouble() * h,
                Color.web("#4F7D2F"), Color.web("#6FA046"));
        }

        // 2) Rasen-Tiles im Spielfeld (leicht unterschiedliche Grüntöne)
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double px = border + x * cell;
                double py = border + y * cell;
                double hue = 94 + random.nextDouble() * 6;
                double sat = 0.50 + random.nextDouble() * 0.05;
                double light = 0.71 + random.nextDouble() * 0.03;
                g.setFill(Color.hsb(hue, sat, light));
                g.fillRect(px, py, cell, cell);
                for (int i = 0; i < cell / 5; i++) {
                    grassBlade(g, random, px + 3 + random.nextDouble() * (cell - 6),
                        py + 5 + random.nextDouble() * (cell - 8),
                        Color.hsb(hue, sat + 0.15, light - 0.12), Color.hsb(hue - 5, sat - 0.1, light + 0.12));
                }
            }
        }

        // 3) Wege: ein Hauptweg quer durch, ein Seitenweg von oben nach unten
        double ox = border, oy = border;
        int pathRow = height / 2;
        int pathColumn = Math.max(0, width / 3);
        double pathWidth = cell * 0.72;
        double pathY = oy + (pathRow + 0.5) * cell;
        double sx = ox + (pathColumn + 0.5) * cell;
        double sx2 = ox + (width - 3 + 0.5) * cell;
        boolean branch = width >= 6 && height >= 4;   // kleiner Weg nach unten weiter rechts
        double[][][] paths = {
            {{ox - border, ox + width * cell + border}, {pathY, pathY}, {pathWidth}},
            {{sx, sx}, {oy - border, pathY}, {pathWidth * 0.8}},
            {{sx2, sx2}, {pathY, oy + height * cell + border}, {branch ? pathWidth * 0.8 : 0}},
        };
        // zuerst alle Kanten, dann alle Kiesflächen – so verschmelzen die Kreuzungen
        for (double[][] pathDef : paths) pathEdge(g, pathDef[0], pathDef[1], pathDef[2][0]);
        for (double[][] pathDef : paths) path(g, random, pathDef[0], pathDef[1], pathDef[2][0]);

        // 4) Blumen und Steine auf dem Rasen (nicht auf dem Weg)
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (y == pathRow || (x == pathColumn && y < pathRow)) continue;
                double px = ox + x * cell;
                double py = oy + y * cell;
                double r = random.nextDouble();
                if (r < 0.18) {
                    int count = 1 + random.nextInt(3);
                    for (int i = 0; i < count; i++) {
                        flower(g, random, px + 8 + random.nextDouble() * (cell - 16),
                            py + 8 + random.nextDouble() * (cell - 16), cell / 12.0);
                    }
                } else if (r < 0.23) {
                    stone(g, px + 10 + random.nextDouble() * (cell - 20),
                        py + 10 + random.nextDouble() * (cell - 20), cell / 9.0);
                } else if (r < 0.30) {
                    clover(g, px + 10 + random.nextDouble() * (cell - 20),
                        py + 10 + random.nextDouble() * (cell - 20), cell / 14.0);
                }
            }
        }

        // 5) Feines Raster, damit die Felder zählbar bleiben
        g.setStroke(Color.color(1, 1, 1, 0.14));
        g.setLineWidth(1);
        for (int x = 0; x <= width; x++) {
            g.strokeLine(ox + x * cell + 0.5, oy, ox + x * cell + 0.5, oy + height * cell);
        }
        for (int y = 0; y <= height; y++) {
            g.strokeLine(ox, oy + y * cell + 0.5, ox + width * cell, oy + y * cell + 0.5);
        }

        // 6) Bäume und Büsche im Rand
        plantBorder(g, random, w, h, border, pathRow, pathColumn, width, height, cell);

        return canvas;
    }

    // ---------------------------------------------------------------
    // Einzelne Elemente
    // ---------------------------------------------------------------

    private static void grassBlade(GraphicsContext g, Random z, double x, double y, Color dark, Color light) {
        g.setStroke(z.nextBoolean() ? dark : light);
        g.setLineWidth(1);
        double segmentLength = 3 + z.nextDouble() * 4;
        double tilt = (z.nextDouble() - 0.5) * 3;
        g.strokeLine(x, y, x + tilt, y - segmentLength);
    }

    private static void pathEdge(GraphicsContext g, double[] xs, double[] ys, double width) {
        if (width <= 0) return;
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.setStroke(Color.web("#A88B5C"));
        g.setLineWidth(width + 4);
        g.strokePolyline(xs, ys, xs.length);
        g.setLineCap(StrokeLineCap.SQUARE);
    }

    private static void path(GraphicsContext g, Random z, double[] xs, double[] ys, double width) {
        if (width <= 0) return;
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        // Kies
        g.setStroke(Color.web("#DCC796"));
        g.setLineWidth(width);
        g.strokePolyline(xs, ys, xs.length);
        // Kieselsteine
        for (int i = 0; i + 1 < xs.length; i++) {
            double dx = xs[i + 1] - xs[i];
            double dy = ys[i + 1] - ys[i];
            double segmentLength = Math.hypot(dx, dy);
            int count = (int) (segmentLength * width / 45);
            for (int k = 0; k < count; k++) {
                double t = z.nextDouble();
                double across = (z.nextDouble() - 0.5) * (width - 6);
                double px = xs[i] + dx * t - dy / segmentLength * across;
                double py = ys[i] + dy * t + dx / segmentLength * across;
                double r = 1 + z.nextDouble() * 1.8;
                g.setFill(z.nextBoolean() ? Color.web("#C2AA78") : Color.web("#EADBB4"));
                g.fillOval(px - r, py - r * 0.8, r * 2, r * 1.6);
            }
        }
        g.setLineCap(StrokeLineCap.SQUARE);
    }

    private static void flower(GraphicsContext g, Random z, double x, double y, double r) {
        Color[] colors = {Color.web("#F4F1EA"), Color.web("#F7C948"), Color.web("#E86A7A"),
                          Color.web("#B48EE0"), Color.web("#F29E4C")};
        g.setFill(colors[z.nextInt(colors.length)]);
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2 / 5;
            g.fillOval(x + Math.cos(a) * r - r * 0.7, y + Math.sin(a) * r - r * 0.7, r * 1.4, r * 1.4);
        }
        g.setFill(Color.web("#F2B705"));
        g.fillOval(x - r * 0.55, y - r * 0.55, r * 1.1, r * 1.1);
    }

    private static void stone(GraphicsContext g, double x, double y, double r) {
        g.setFill(Color.color(0, 0, 0, 0.18));
        g.fillOval(x - r + 1.5, y - r * 0.6 + 2, r * 2, r * 1.3);
        g.setFill(Color.web("#A7A59C"));
        g.fillOval(x - r, y - r * 0.65, r * 2, r * 1.3);
        g.setFill(Color.web("#C9C7BE"));
        g.fillOval(x - r * 0.6, y - r * 0.55, r * 0.9, r * 0.6);
    }

    private static void clover(GraphicsContext g, double x, double y, double r) {
        g.setFill(Color.web("#4E8A2C"));
        g.fillOval(x - r, y - r * 1.6, r * 1.6, r * 1.6);
        g.fillOval(x - r * 1.7, y - r * 0.5, r * 1.6, r * 1.6);
        g.fillOval(x - r * 0.2, y - r * 0.5, r * 1.6, r * 1.6);
    }

    private static void tree(GraphicsContext g, Random z, double x, double y, double r) {
        // Schatten
        g.setFill(Color.color(0, 0, 0, 0.22));
        g.fillOval(x - r * 0.9 + r * 0.25, y - r * 0.55 + r * 0.45, r * 1.9, r * 1.2);
        // Stamm
        g.setFill(Color.web("#6B4A2B"));
        g.fillRect(x - r * 0.12, y, r * 0.24, r * 0.55);
        // Krone aus mehreren Kreisen
        Color dark = Color.hsb(105 + z.nextDouble() * 20, 0.62, 0.42 + z.nextDouble() * 0.06);
        Color medium = dark.deriveColor(0, 1, 1.22, 1);
        Color light = dark.deriveColor(-8, 0.85, 1.5, 1);
        g.setFill(dark);
        g.fillOval(x - r, y - r * 1.2, r * 2, r * 1.8);
        g.setFill(medium);
        g.fillOval(x - r * 0.85, y - r * 1.25, r * 1.2, r * 1.2);
        g.fillOval(x - r * 0.25, y - r * 1.1, r * 1.1, r * 1.1);
        g.setFill(light);
        g.fillOval(x - r * 0.6, y - r * 1.1, r * 0.6, r * 0.5);
    }

    private static void bush(GraphicsContext g, Random z, double x, double y, double r) {
        g.setFill(Color.color(0, 0, 0, 0.2));
        g.fillOval(x - r + 2, y - r * 0.4 + 3, r * 2, r * 1.1);
        Color green = Color.hsb(95 + z.nextDouble() * 25, 0.6, 0.48);
        g.setFill(green);
        g.fillOval(x - r, y - r * 0.8, r * 1.3, r * 1.3);
        g.fillOval(x - r * 0.3, y - r * 0.9, r * 1.3, r * 1.3);
        g.setFill(green.deriveColor(0, 0.9, 1.3, 1));
        g.fillOval(x - r * 0.7, y - r * 0.75, r * 0.6, r * 0.5);
        if (z.nextDouble() < 0.4) {   // Beeren
            g.setFill(Color.web("#D8434E"));
            for (int i = 0; i < 3; i++) {
                g.fillOval(x - r * 0.6 + z.nextDouble() * r, y - r * 0.4 + z.nextDouble() * r * 0.6, 3, 3);
            }
        }
    }

    /** Bäume und Büsche rund um das Spielfeld, mit Lücken dort, wo Wege hinausführen. */
    private static void plantBorder(GraphicsContext g, Random z, double w, double h, int border,
                                       int pathRow, int pathColumn, int width, int height, int cell) {
        double middle = border / 2.0;
        double step = cell * 0.9;
        double pathY = border + (pathRow + 0.5) * cell;
        double topPathX = border + (pathColumn + 0.5) * cell;
        double bottomPathX = border + (width - 3 + 0.5) * cell;
        boolean bottomPath = width >= 6 && height >= 4;

        // oben und unten (von hinten nach vorne zeichnen)
        for (double x = middle; x < w; x += step) {
            if (Math.abs(x - topPathX) > cell * 0.75) plant(g, z, x + jitter(z), middle + jitter(z), border);
        }
        for (double y = middle + step; y < h - step; y += step) {
            if (Math.abs(y - pathY) > cell * 0.8) {
                plant(g, z, middle + jitter(z), y + jitter(z), border);
                plant(g, z, w - middle + jitter(z), y + jitter(z), border);
            }
        }
        for (double x = middle; x < w; x += step) {
            if (!bottomPath || Math.abs(x - bottomPathX) > cell * 0.75) {
                plant(g, z, x + jitter(z), h - middle + jitter(z), border);
            }
        }
    }

    private static void plant(GraphicsContext g, Random z, double x, double y, int border) {
        if (z.nextDouble() < 0.55) {
            tree(g, z, x, y + border * 0.15, border * (0.42 + z.nextDouble() * 0.12));
        } else {
            bush(g, z, x, y + border * 0.1, border * (0.32 + z.nextDouble() * 0.08));
        }
    }

    private static double jitter(Random z) {
        return (z.nextDouble() - 0.5) * 6;
    }
}
