package com.relief.ui.kit;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Small messages that slide in at the bottom-right and fade away by themselves (no blocking popups). */
public final class Toasts {

    private static VBox stack;

    private Toasts() {
    }

    /** Called once by the app shell: toasts are drawn on top of this layer. */
    public static void install(StackPane layer) {
        stack = new VBox(10);
        stack.setAlignment(Pos.BOTTOM_RIGHT);
        stack.setPadding(new Insets(20));
        stack.setPickOnBounds(false);
        stack.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE);
        StackPane.setAlignment(stack, Pos.BOTTOM_RIGHT);
        layer.getChildren().add(stack);
    }

    public static void success(String title, String message) {
        show("success", Icons.CHECK, title, message, 4);
    }

    public static void info(String title, String message) {
        show("info", Icons.INFO, title, message, 4.5);
    }

    public static void warning(String title, String message) {
        show("warning", Icons.WARNING, title, message, 6);
    }

    public static void error(String title, String message) {
        show("error", Icons.ERROR, title, message, 7);
    }

    private static void show(String kind, String iconPath, String title, String message, double seconds) {
        if (stack == null) {
            return; // no window yet (e.g. in tests)
        }
        Label t = new Label(title);
        t.getStyleClass().add("toast-title");
        Label m = new Label(message);
        m.getStyleClass().add("toast-message");
        m.setWrapText(true);
        VBox text = new VBox(2, t);
        if (message != null && !message.isBlank()) {
            text.getChildren().add(m);
        }
        HBox.setHgrow(text, Priority.ALWAYS);

        Button close = new Button();
        close.setGraphic(Ui.icon(Icons.CLOSE, 10, "toast-close-icon"));
        close.getStyleClass().add("toast-close");

        HBox toast = new HBox(12, new Ui.StackPaneBadge(Ui.icon(iconPath, 16, "toast-icon"), kind), text, close);
        toast.getStyleClass().addAll("toast", "toast-" + kind);
        toast.setAlignment(Pos.TOP_LEFT);
        toast.setMaxWidth(380);
        toast.setPrefWidth(380);
        toast.setMinHeight(HBox.USE_PREF_SIZE);

        stack.getChildren().add(toast);
        while (stack.getChildren().size() > 4) {
            stack.getChildren().remove(0);
        }

        toast.setOpacity(0);
        toast.setTranslateY(16);
        FadeTransition in = new FadeTransition(Duration.millis(180), toast);
        in.setToValue(1);
        TranslateTransition up = new TranslateTransition(Duration.millis(180), toast);
        up.setToY(0);
        new ParallelTransition(in, up).play();

        Runnable dismiss = () -> {
            FadeTransition out = new FadeTransition(Duration.millis(220), toast);
            out.setToValue(0);
            out.setOnFinished(e -> stack.getChildren().remove(toast));
            out.play();
        };
        close.setOnAction(e -> dismiss.run());
        PauseTransition wait = new PauseTransition(Duration.seconds(seconds));
        wait.setOnFinished(e -> dismiss.run());
        toast.setOnMouseEntered(e -> wait.pause());
        toast.setOnMouseExited(e -> wait.play());
        wait.play();
    }
}
