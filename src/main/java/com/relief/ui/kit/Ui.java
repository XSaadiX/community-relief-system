package com.relief.ui.kit;

import com.relief.shared.exceptions.AccessDeniedException;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small building blocks shared by every screen, so all pages look and behave the same. */
public final class Ui {

    private Ui() {
    }

    // ------------------------------------------------------------------ page structure

    /** Title, one-line description and optional action buttons on the right. */
    public static HBox pageHeader(String title, String subtitle, Node... actions) {
        Label t = new Label(title);
        t.getStyleClass().add("page-title");
        Label s = new Label(subtitle);
        s.getStyleClass().add("page-subtitle");
        s.setWrapText(true);
        VBox text = new VBox(4, t, s);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(12, text);
        row.getChildren().addAll(actions);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("page-header");
        return row;
    }

    /** A page: header on top, the rest scrolls. */
    public static VBox page(HBox header, Node... sections) {
        VBox body = new VBox(18);
        body.getChildren().addAll(sections);
        body.getStyleClass().add("page-body");
        ScrollPane scroll = new ScrollPane(body);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("page-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox page = new VBox(header, scroll);
        page.getStyleClass().add("page");
        return page;
    }

    public static VBox card(String title, String subtitle, Node... content) {
        VBox card = new VBox(12);
        card.getStyleClass().add("card");
        if (title != null) {
            card.getChildren().add(cardHeader(title, subtitle));
        }
        card.getChildren().addAll(content);
        return card;
    }

    public static VBox cardHeader(String title, String subtitle, Node... right) {
        Label t = new Label(title);
        t.getStyleClass().add("card-title");
        VBox box = new VBox(2, t);
        if (subtitle != null && !subtitle.isBlank()) {
            Label s = new Label(subtitle);
            s.getStyleClass().add("card-subtitle");
            s.setWrapText(true);
            box.getChildren().add(s);
        }
        if (right.length == 0) {
            return box;
        }
        HBox.setHgrow(box, Priority.ALWAYS);
        HBox row = new HBox(10, box);
        row.getChildren().addAll(right);
        row.setAlignment(Pos.CENTER_LEFT);
        return new VBox(row);
    }

    /** Two or more cards side by side that share the width. */
    public static HBox columns(double gap, Node... nodes) {
        HBox row = new HBox(gap, nodes);
        for (Node n : nodes) {
            HBox.setHgrow(n, Priority.ALWAYS);
            if (n instanceof Region r) {
                r.setMaxWidth(Double.MAX_VALUE);
                r.setMinWidth(0);
                r.setPrefWidth(10);
            }
        }
        return row;
    }

    /**
     * Main content with a side panel: side by side on wide windows, side panel underneath on narrow ones.
     */
    public static VBox adaptiveRow(double breakpoint, Region main, Region side, double sideWidth) {
        VBox host = new VBox(16);
        HBox wide = new HBox(16);
        side.setMinWidth(0);
        Runnable layout = () -> {
            boolean narrow = host.getWidth() > 0 && host.getWidth() < breakpoint;
            if (narrow && !host.getChildren().contains(main)) {
                wide.getChildren().clear();
                side.setMaxWidth(Double.MAX_VALUE);
                side.setPrefWidth(Region.USE_COMPUTED_SIZE);
                host.getChildren().setAll(main, side);
            } else if (!narrow && !host.getChildren().contains(wide)) {
                side.setMinWidth(sideWidth);
                side.setPrefWidth(sideWidth);
                side.setMaxWidth(sideWidth);
                HBox.setHgrow(main, Priority.ALWAYS);
                wide.getChildren().setAll(main, side);
                host.getChildren().setAll(wide);
            }
        };
        host.widthProperty().addListener((o, a, b) -> layout.run());
        layout.run();
        return host;
    }

    /** A label stacked above its input. */
    public static VBox field(String label, Node control) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        if (control instanceof Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
        }
        VBox box = new VBox(6, l, control);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    /** A row of fields that share the width equally. */
    public static HBox fieldRow(Node... fields) {
        HBox row = new HBox(12, fields);
        for (Node f : fields) {
            HBox.setHgrow(f, Priority.ALWAYS);
            if (f instanceof Region r) {
                r.setPrefWidth(10);
                r.setMaxWidth(Double.MAX_VALUE);
            }
        }
        return row;
    }

    public static Label hint(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("hint");
        l.setWrapText(true);
        return l;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    // ------------------------------------------------------------------ buttons, pills, icons

    public static Button button(String text, String variant, Runnable onClick) {
        Button b = new Button(text);
        if (variant != null && !variant.isBlank()) {
            b.getStyleClass().add(variant);
        }
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> onClick.run());
        return b;
    }

    public static Button button(String text, String variant, String iconPath, Runnable onClick) {
        Button b = button(text, variant, onClick);
        if (iconPath != null) {
            b.setGraphic(icon(iconPath, 14, "btn-icon"));
            b.setContentDisplay(ContentDisplay.LEFT);
            b.setGraphicTextGap(8);
        }
        return b;
    }

    /** A coloured status chip. Tones: green, amber, red, blue, slate, violet. */
    public static Label pill(String text, String tone) {
        Label l = new Label(text);
        l.getStyleClass().addAll("pill", "pill-" + tone);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    /** A vector icon drawn from an SVG path (24x24 viewBox), coloured by CSS. */
    public static Region icon(String svgPath, double size, String styleClass) {
        Region r = new Region();
        r.setStyle("-fx-shape: \"" + svgPath + "\";");
        r.getStyleClass().addAll("icon", styleClass);
        r.setMinSize(size, size);
        r.setPrefSize(size, size);
        r.setMaxSize(size, size);
        return r;
    }

    /** A big number with a label underneath. */
    public static VBox statTile(String label, Label value, Label hint, String tone, String iconPath) {
        Region ic = icon(iconPath, 18, "stat-icon");
        StackPaneBadge badge = new StackPaneBadge(ic, tone);
        Label l = new Label(label);
        l.getStyleClass().add("stat-label");
        value.getStyleClass().add("stat-value");
        hint.getStyleClass().add("stat-hint");
        hint.setWrapText(true);
        HBox top = new HBox(10, badge, l);
        top.setAlignment(Pos.CENTER_LEFT);
        VBox tile = new VBox(10, top, value, hint);
        tile.getStyleClass().addAll("stat-tile");
        HBox.setHgrow(tile, Priority.ALWAYS);
        tile.setMaxWidth(Double.MAX_VALUE);
        tile.setPrefWidth(10);
        return tile;
    }

    /** Rounded square behind an icon, tinted by tone. */
    public static final class StackPaneBadge extends javafx.scene.layout.StackPane {
        public StackPaneBadge(Node icon, String tone) {
            super(icon);
            getStyleClass().addAll("icon-badge", "badge-" + tone);
            setMinSize(34, 34);
            setMaxSize(34, 34);
        }
    }

    // ------------------------------------------------------------------ tables

    public static <S> TableColumn<S, String> column(String title, double width, Function<S, String> value) {
        TableColumn<S, String> c = new TableColumn<>(title);
        c.setPrefWidth(width);
        c.setCellValueFactory(cd -> new ReadOnlyStringWrapper(value.apply(cd.getValue())));
        return c;
    }

    /** A column that shows its value as a coloured pill; toneFor picks the colour from the text. */
    public static <S> TableColumn<S, String> pillColumn(String title, double width, Function<S, String> value,
                                                        Function<String, String> toneFor) {
        TableColumn<S, String> c = column(title, width, value);
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                setGraphic(empty || item == null ? null : pill(item, toneFor.apply(item)));
            }
        });
        return c;
    }

    /**
     * Fills the table width: fixed columns keep their preferred width, the "flex" columns share what is left
     * (and shrink first when space is short). Works with the standard constrained resize policy.
     */
    public static void fit(javafx.scene.control.TableView<?> table, int... flex) {
        table.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY);
        java.util.Set<Integer> f = new java.util.HashSet<>();
        for (int i : flex) {
            f.add(i);
        }
        for (int i = 0; i < table.getColumns().size(); i++) {
            TableColumn<?, ?> c = table.getColumns().get(i);
            if (f.contains(i)) {
                c.setMinWidth(c.getPrefWidth() * 0.5);
                c.setMaxWidth(5000);
            } else {
                c.setMinWidth(c.getPrefWidth());
                c.setMaxWidth(c.getPrefWidth() * 1.2);
            }
        }
    }

    // ------------------------------------------------------------------ words

    /** WAREHOUSE_STAFF -> "Warehouse staff". */
    public static String humanize(String constant) {
        if (constant == null || constant.isBlank()) {
            return "—";
        }
        String s = constant.replace('_', ' ').toLowerCase(Locale.ROOT).trim();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static String humanize(Enum<?> e) {
        return e == null ? "—" : humanize(e.name());
    }

    public static String orDash(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }

    private static final Pattern LACKS = Pattern.compile("'([^']+)' \\(([A-Z_]+)\\) lacks permission ([A-Z_]+)");

    /** Turns the system's technical error text into a sentence anyone can read. */
    public static String friendly(RuntimeException ex) {
        String msg = ex.getMessage() == null ? "Something went wrong." : ex.getMessage();
        if (ex instanceof AccessDeniedException) {
            Matcher m = LACKS.matcher(msg);
            if (m.find()) {
                return humanize(m.group(2)) + " accounts can't do this. It needs the \""
                        + humanize(m.group(3)).toLowerCase(Locale.ROOT)
                        + "\" permission. Switch user at the bottom of the menu.";
            }
        }
        if (ex instanceof NumberFormatException) {
            return "Please enter whole numbers only.";
        }
        return msg;
    }

    /** Runs an action; any error becomes a friendly toast instead of a crash or a popup. */
    public static void guard(Runnable action) {
        try {
            action.run();
        } catch (AccessDeniedException ex) {
            Toasts.warning("Not allowed for this user", friendly(ex));
        } catch (NumberFormatException ex) {
            Toasts.error("Check the numbers", friendly(ex));
        } catch (RuntimeException ex) {
            Toasts.error("That didn't work", friendly(ex));
        }
    }

    // ------------------------------------------------------------------ dialogs

    /** Asks for a short piece of text. Returns empty if the user cancels. */
    public static Optional<String> ask(String title, String question, String placeholder, String okText) {
        TextInputDialog d = new TextInputDialog();
        d.setTitle(title);
        d.setHeaderText(question);
        d.setGraphic(null);
        d.setContentText(null);
        d.getEditor().setPromptText(placeholder);
        d.getEditor().setPrefWidth(360);
        ((Button) d.getDialogPane().lookupButton(ButtonType.OK)).setText(okText);
        URL css = Ui.class.getResource("/styles/app.css");
        if (css != null) {
            d.getDialogPane().getStylesheets().add(css.toExternalForm());
        }
        d.getDialogPane().getStyleClass().add("app-dialog");
        d.getDialogPane().setPadding(new Insets(4));
        return d.showAndWait().map(String::trim);
    }
}
