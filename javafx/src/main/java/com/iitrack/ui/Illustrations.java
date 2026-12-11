package com.iitrack.ui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.util.Map;

/** Custom vector illustrations: the default picture for any report without an uploaded photo. */
public final class Illustrations {
    private static final String DEFAULT_ART = "M3 7l9-4 9 4v10l-9 4-9-4z M3 7l9 4 9-4 M12 11v10";
    private static final Map<String, String> ART = Map.of(
            "IDs", "M5 6H19A2 2 0 0 1 21 8V16A2 2 0 0 1 19 18H5A2 2 0 0 1 3 16V8A2 2 0 0 1 5 6Z "
                    + "M7.2 11A1.8 1.8 0 1 0 10.8 11A1.8 1.8 0 1 0 7.2 11 M6.5 16C7.1 14.4 10.9 14.4 11.5 16 M14 10H18 M14 13H18",
            "Gadgets", "M4 15V12A8 8 0 0 1 20 12V15 "
                    + "M4.5 14H5.5A1.5 1.5 0 0 1 7 15.5V18.5A1.5 1.5 0 0 1 5.5 20H4.5A1.5 1.5 0 0 1 3 18.5V15.5A1.5 1.5 0 0 1 4.5 14Z "
                    + "M18.5 14H19.5A1.5 1.5 0 0 1 21 15.5V18.5A1.5 1.5 0 0 1 19.5 20H18.5A1.5 1.5 0 0 1 17 18.5V15.5A1.5 1.5 0 0 1 18.5 14Z",
            "Wallets", "M3 8A2 2 0 0 1 5 6H18V9 M5 8H19A2 2 0 0 1 21 10V17A2 2 0 0 1 19 19H5A2 2 0 0 1 3 17V10A2 2 0 0 1 5 8Z "
                    + "M15.3 13.5A1.2 1.2 0 1 0 17.7 13.5A1.2 1.2 0 1 0 15.3 13.5",
            "Keys", "M4.5 12A3.5 3.5 0 1 0 11.5 12A3.5 3.5 0 1 0 4.5 12 M11.5 12H21 M17 12V15 M20 12V14",
            "Tumblers", "M7 3H17L15.6 19.2A1.5 1.5 0 0 1 14.1 20.5H9.9A1.5 1.5 0 0 1 8.4 19.2Z M7.4 8H16.6 M12 3V1.5",
            "Umbrellas", "M3 12A9 9 0 0 1 21 12Z M12 12V18.5A2 2 0 0 1 8 18.5 M12 3V2",
            "Books", "M5 4.5A1.5 1.5 0 0 1 6.5 3H18V18H6.5A1.5 1.5 0 0 0 5 19.5Z M5 19.5A1.5 1.5 0 0 0 6.5 21H18V18 M9 7H14",
            "Bags", "M5 8H19L20 20H4Z M9 8V6.5A3 3 0 0 1 15 6.5V8");

    private Illustrations() {}

    static String pathFor(String category) { return ART.getOrDefault(category, DEFAULT_ART); }

    public static Node forCategory(String category, double width, double height) {
        SVGPath glyph = new SVGPath();
        glyph.setContent(pathFor(category));
        glyph.setFill(Color.TRANSPARENT);
        glyph.setStroke(Color.web("#59152a"));
        glyph.setStrokeWidth(1.4);
        glyph.setStrokeLineCap(StrokeLineCap.ROUND);
        glyph.setStrokeLineJoin(StrokeLineJoin.ROUND);
        double scale = Math.min(width, height) * 0.5 / 24.0;
        glyph.setScaleX(scale);
        glyph.setScaleY(scale);
        StackPane box = new StackPane(new Group(glyph));
        box.setPrefSize(width, height);
        box.setMinSize(width, height);
        box.getStyleClass().add("item-icon");
        return box;
    }
}
