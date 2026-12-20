package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Toasts;
import com.relief.ui.kit.Ui;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stock & kits: record donations, see what's on the shelves, pack ready-made or custom aid kits,
 * and look inside each kit (kits can contain other kits).
 */
public class InventoryTabView extends VBox {
    private static final int EXPIRING_SOON_DAYS = 30;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");

    private static final Pattern ITEM_LINE = Pattern.compile(
            "- \\[Item] (.+) \\((.+?)\\) \\| Qty: (-?\\d+) \\| Exp: (\\S+) \\| Bin: (\\S+)(?: \\[x(\\d+) per kit])?");
    private static final Pattern KIT_LINE = Pattern.compile(
            "\\+ \\[AidKit] (.+) \\((.+?)\\) \\| Households: (\\d+) \\| Max Buildable Kits: (-?\\d+) \\| Earliest Exp: (\\S+)(?: \\[x(\\d+) per kit])?");

    private final ReliefCoordinatorFacade facade;
    private final ObservableList<InventoryItemSummary> rows = FXCollections.observableArrayList();
    private final TableView<InventoryItemSummary> table = new TableView<>(rows);
    private final TreeView<String> tree = new TreeView<>();
    private final HBox summaryPills = new HBox(8);
    private final ComboBox<InventoryItemSummary> componentPicker = new ComboBox<>();
    private final Map<String, Integer> customComponents = new LinkedHashMap<>();
    private final ListView<String> customComponentList = new ListView<>();

    public InventoryTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;

        HBox header = Ui.pageHeader("Stock & kits",
                "Record donations as they arrive, keep an eye on expiry dates, and pack aid kits for families.");

        VBox donation = donationCard();
        donation.setMinWidth(320);
        donation.setMaxWidth(340);
        VBox inventory = inventoryCard();
        HBox.setHgrow(inventory, Priority.ALWAYS);
        HBox top = new HBox(16, donation, inventory);

        HBox kits = Ui.columns(16, presetCard(), customKitCard());

        getChildren().add(Ui.page(header, top, kits, treeCard()));
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);

        refresh();
        // Allocations and deliveries elsewhere change stock too, so refresh on every event.
        facade.getEventPublisher().subscribe(event -> Platform.runLater(this::refresh));
    }

    // ---------- Donation intake ----------

    private VBox donationCard() {
        TextField idField = new TextField();
        idField.setPromptText("e.g. ITM-RICE");
        TextField nameField = new TextField();
        nameField.setPromptText("e.g. Fortified Rice Pack (5kg)");
        ComboBox<String> categoryBox = new ComboBox<>(FXCollections.observableArrayList("FOOD", "HYGIENE", "SHELTER"));
        categoryBox.getSelectionModel().selectFirst();
        categoryBox.setConverter(humanConverter());
        Spinner<Integer> qtySpinner = new Spinner<>(1, 100_000, 10);
        qtySpinner.setEditable(true);
        DatePicker expiryPicker = new DatePicker(LocalDate.now().plusMonths(6));
        expiryPicker.setEditable(true);
        TextField binField = new TextField();
        binField.setPromptText("e.g. A-04");

        Button recordBtn = Ui.button("Record donation", "big", Icons.PLUS, () -> {
            commitEditors(qtySpinner, expiryPicker);
            run(() -> facade.recordDonation(
                            idField.getText().trim(), nameField.getText().trim(), categoryBox.getValue(),
                            qtySpinner.getValue(), expiryPicker.getValue(), binField.getText().trim()),
                    saved -> {
                        idField.clear();
                        nameField.clear();
                        binField.clear();
                        Toasts.success("Donation recorded", saved.name() + " now has "
                                + saved.availableQuantity() + " units in stock.");
                    });
        });
        recordBtn.setMaxWidth(Double.MAX_VALUE);

        return Ui.card("Record a donation", "Use an existing item ID to add to it, or a new ID for a new item.",
                Ui.field("Item ID", idField),
                Ui.field("Item name", nameField),
                Ui.fieldRow(Ui.field("Category", categoryBox), Ui.field("Quantity", qtySpinner)),
                Ui.fieldRow(Ui.field("Best before", expiryPicker), Ui.field("Shelf location", binField)),
                recordBtn);
    }

    /** Typed text in spinners and date pickers is only applied on Enter; apply it on click too. */
    private static void commitEditors(Spinner<Integer> spinner, DatePicker picker) {
        try {
            spinner.getValueFactory().setValue(Integer.parseInt(spinner.getEditor().getText().trim()));
        } catch (NumberFormatException ignored) {
            spinner.getEditor().setText(String.valueOf(spinner.getValue()));
        }
        try {
            LocalDate typed = picker.getConverter().fromString(picker.getEditor().getText());
            if (typed != null) {
                picker.setValue(typed);
            }
        } catch (RuntimeException ignored) {
            // keep the picked date
        }
    }

    // ---------- Inventory table ----------

    private VBox inventoryCard() {
        TableColumn<InventoryItemSummary, InventoryItemSummary> nameCol = new TableColumn<>("ITEM");
        nameCol.setPrefWidth(280);
        nameCol.setMinWidth(220);
        nameCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        nameCol.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(InventoryItemSummary s, boolean empty) {
                super.updateItem(s, empty);
                setText(null);
                if (empty || s == null) {
                    setGraphic(null);
                    return;
                }
                Label name = new Label(s.name());
                name.getStyleClass().add("feed-title");
                Label id = new Label(s.id());
                id.getStyleClass().add("feed-time");
                VBox box = new VBox(1, name, id);
                HBox row = new HBox(10, new Ui.StackPaneBadge(
                        Ui.icon(s.isKit() ? Icons.HEART : Icons.INVENTORY, 14, "row-icon"), s.isKit() ? "orange" : "teal"), box);
                row.setAlignment(Pos.CENTER_LEFT);
                setGraphic(row);
            }
        });
        TableColumn<InventoryItemSummary, String> catCol = Ui.pillColumn("CATEGORY", 100,
                s -> Ui.humanize(s.category()), InventoryTabView::categoryTone);
        TableColumn<InventoryItemSummary, InventoryItemSummary> qtyCol = new TableColumn<>("IN STOCK");
        qtyCol.setPrefWidth(150);
        qtyCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        qtyCol.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(InventoryItemSummary s, boolean empty) {
                super.updateItem(s, empty);
                setText(null);
                if (empty || s == null) {
                    setGraphic(null);
                    return;
                }
                int q = s.availableQuantity();
                HBox box = new HBox(8, new Label(s.isKit() ? q + (q == 1 ? " kit" : " kits") : String.format("%,d units", q)));
                box.setAlignment(Pos.CENTER_LEFT);
                if (q == 0) {
                    box.getChildren().add(Ui.pill(s.isKit() ? "Can't pack" : "Out", "red"));
                } else if (!s.isKit() && q < 30) {
                    box.getChildren().add(Ui.pill("Low", "amber"));
                }
                setGraphic(box);
            }
        });
        TableColumn<InventoryItemSummary, InventoryItemSummary> expCol = new TableColumn<>("BEST BEFORE");
        expCol.setPrefWidth(160);
        expCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        expCol.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(InventoryItemSummary s, boolean empty) {
                super.updateItem(s, empty);
                setText(null);
                if (empty || s == null || s.earliestExpirationDate() == null) {
                    setGraphic(empty ? null : new Label("—"));
                    return;
                }
                LocalDate d = s.earliestExpirationDate();
                HBox box = new HBox(8, new Label(DATE.format(d)));
                box.setAlignment(Pos.CENTER_LEFT);
                if (d.isBefore(LocalDate.now())) {
                    box.getChildren().add(Ui.pill("Expired", "red"));
                } else if (!d.isAfter(LocalDate.now().plusDays(EXPIRING_SOON_DAYS))) {
                    box.getChildren().add(Ui.pill("Soon", "amber"));
                }
                setGraphic(box);
            }
        });
        table.getColumns().setAll(List.of(nameCol, catCol, qtyCol, expCol));
        Ui.fit(table, 0);
        table.setPrefHeight(430);
        table.setFixedCellSize(52);
        table.setPlaceholder(new Label("No stock yet. Record the first donation on the left."));

        table.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(InventoryItemSummary item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("row-expired", "row-soon");
                if (!empty && item != null && item.earliestExpirationDate() != null) {
                    if (item.earliestExpirationDate().isBefore(LocalDate.now())) {
                        getStyleClass().add("row-expired");
                    } else if (!item.earliestExpirationDate().isAfter(LocalDate.now().plusDays(EXPIRING_SOON_DAYS))) {
                        getStyleClass().add("row-soon");
                    }
                }
            }
        });
        VBox.setVgrow(table, Priority.ALWAYS);

        VBox card = Ui.card(null, null);
        card.getChildren().addAll(Ui.cardHeader("On the shelves", "Items and the aid kits that can be packed from them",
                summaryPills), table);
        summaryPills.setAlignment(Pos.CENTER_RIGHT);
        return card;
    }

    // ---------- Ready-made kits ----------

    private VBox presetCard() {
        VBox list = new VBox(10,
                presetRow("Family food kit", "2 rice packs, 2 bean cartons, 2 water cases", "KIT-FOOD-FAM", "FAMILY_FOOD", "teal"),
                presetRow("Hygiene kit", "2 soap packs, 1 first-aid pouch", "KIT-HYGIENE-EMG", "EMERGENCY_HYGIENE", "blue"),
                presetRow("Winter shelter kit", "2 wool blankets, 1 weatherproof tarp", "KIT-WINTER", "WINTER_SHELTER", "violet"),
                presetRow("Household bundle", "1 food kit + 1 hygiene kit + 1 blanket", "KIT-FULL-HOUSEHOLD", "FULL_HOUSEHOLD_BUNDLE", "orange"));
        return Ui.card("Ready-made kits", "Standard kits with a fixed recipe. Each is checked before it's added.", list);
    }

    private HBox presetRow(String title, String contents, String kitId, String presetType, String tone) {
        Label t = new Label(title);
        t.getStyleClass().add("feed-title");
        Label c = new Label(contents);
        c.getStyleClass().add("feed-text");
        VBox text = new VBox(2, t, c);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button build = Ui.button("Pack", "secondary", () -> run(() -> facade.assemblePresetKit(kitId, presetType),
                kit -> Toasts.success(kit.name() + " is ready", "You can pack " + kit.availableQuantity()
                        + " of these with the stock on hand.")));
        HBox row = new HBox(12, new Ui.StackPaneBadge(Ui.icon(Icons.HEART, 15, "row-icon"), tone), text, build);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ---------- Custom kit ----------

    private VBox customKitCard() {
        TextField kitIdField = new TextField();
        kitIdField.setPromptText("e.g. KIT-BABY-CARE");
        TextField kitNameField = new TextField();
        kitNameField.setPromptText("e.g. Baby care kit");
        ComboBox<String> categoryBox = new ComboBox<>(
                FXCollections.observableArrayList("FOOD", "HYGIENE", "SHELTER", "MIXED"));
        categoryBox.getSelectionModel().select("MIXED");
        categoryBox.setConverter(humanConverter());
        Spinner<Integer> shelfSpinner = new Spinner<>(0, 3650, 90);
        shelfSpinner.setEditable(true);
        Spinner<Integer> perKitSpinner = new Spinner<>(1, 100, 1);
        perKitSpinner.setEditable(true);
        perKitSpinner.setPrefWidth(90);
        perKitSpinner.setMinWidth(90);
        componentPicker.setMaxWidth(Double.MAX_VALUE);
        componentPicker.setPromptText("Choose an item or kit");
        componentPicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(InventoryItemSummary s) {
                return s == null ? "" : s.name() + "  (" + s.id() + ")";
            }

            @Override
            public InventoryItemSummary fromString(String s) {
                return null;
            }
        });
        customComponentList.setPrefHeight(110);
        customComponentList.setPlaceholder(new Label("Nothing added yet."));
        customComponentList.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(String s, boolean empty) {
                super.updateItem(s, empty);
                setText(empty ? null : s);
            }
        });

        Button addBtn = Ui.button("Add", "secondary", Icons.PLUS, () -> {
            InventoryItemSummary picked = componentPicker.getValue();
            if (picked == null) {
                Toasts.warning("Pick something first", "Choose an item or kit to put in this kit.");
                return;
            }
            commitSpinner(perKitSpinner);
            customComponents.merge(picked.id(), perKitSpinner.getValue(), Integer::sum);
            refreshCustomList();
        });
        Button clearBtn = Ui.button("Clear", "ghost", () -> {
            customComponents.clear();
            refreshCustomList();
        });

        HBox addRow = new HBox(8, componentPicker, perKitSpinner, addBtn);
        HBox.setHgrow(componentPicker, Priority.ALWAYS);
        addRow.setAlignment(Pos.CENTER_LEFT);

        Button buildBtn = Ui.button("Create kit", null, Icons.CHECK, () -> {
            commitSpinner(shelfSpinner);
            run(() -> facade.assembleCustomKit(
                            kitIdField.getText().trim(), kitNameField.getText().trim(), categoryBox.getValue(),
                            Map.copyOf(customComponents), shelfSpinner.getValue()),
                    kit -> {
                        customComponents.clear();
                        refreshCustomList();
                        kitIdField.clear();
                        kitNameField.clear();
                        Toasts.success(kit.name() + " created", "You can pack " + kit.availableQuantity()
                                + " of these with the stock on hand.");
                    });
        });
        HBox actions = new HBox(8, Ui.spacer(), clearBtn, buildBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        return Ui.card("Design your own kit", "Combine items, or even other kits, into a new kit.",
                Ui.fieldRow(Ui.field("Kit ID", kitIdField), Ui.field("Kit name", kitNameField)),
                Ui.fieldRow(Ui.field("Category", categoryBox), Ui.field("Must stay fresh for (days)", shelfSpinner)),
                Ui.field("Add contents (amount per kit)", addRow),
                customComponentList,
                actions);
    }

    private static void commitSpinner(Spinner<Integer> spinner) {
        try {
            spinner.getValueFactory().setValue(Integer.parseInt(spinner.getEditor().getText().trim()));
        } catch (NumberFormatException ignored) {
            spinner.getEditor().setText(String.valueOf(spinner.getValue()));
        }
    }

    private void refreshCustomList() {
        Map<String, String> names = new LinkedHashMap<>();
        rows.forEach(r -> names.put(r.id(), r.name()));
        customComponentList.getItems().setAll(customComponents.entrySet().stream()
                .map(en -> en.getValue() + " × " + names.getOrDefault(en.getKey(), en.getKey()))
                .toList());
    }

    // ---------- Kit contents tree ----------

    private VBox treeCard() {
        tree.setShowRoot(false);
        tree.setPrefHeight(380);
        tree.setCellFactory(t -> new TreeCell<>() {
            @Override
            protected void updateItem(String line, boolean empty) {
                super.updateItem(line, empty);
                setText(null);
                setGraphic(empty || line == null ? null : treeRow(line));
            }
        });
        return Ui.card("What's inside each kit",
                "Every kit and item on hand. A kit can hold items and other kits — the bundle holds two whole kits.",
                tree);
    }

    private static HBox treeRow(String line) {
        Matcher kit = KIT_LINE.matcher(line);
        Matcher item = ITEM_LINE.matcher(line);
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        if (kit.matches()) {
            Label name = new Label(kit.group(1));
            name.getStyleClass().add("feed-title");
            row.getChildren().addAll(new Ui.StackPaneBadge(Ui.icon(Icons.HEART, 13, "row-icon"), "orange"), name);
            if (kit.group(6) != null) {
                row.getChildren().add(Ui.pill("× " + kit.group(6) + " per kit", "slate"));
            }
            row.getChildren().addAll(Ui.spacer(), Ui.pill(kit.group(4) + " can be packed", "violet"));
        } else if (item.matches()) {
            Label name = new Label(item.group(1));
            row.getChildren().addAll(new Ui.StackPaneBadge(Ui.icon(Icons.INVENTORY, 13, "row-icon"), "teal"), name);
            if (item.group(6) != null) {
                row.getChildren().add(Ui.pill("× " + item.group(6) + " per kit", "slate"));
            }
            Label qty = new Label(item.group(3) + " in stock");
            qty.getStyleClass().add("feed-time");
            row.getChildren().addAll(Ui.spacer(), qty);
        } else {
            row.getChildren().add(new Label(line));
        }
        return row;
    }

    /**
     * Turns the text from renderInventoryTree() into a TreeView. Each level in that text is indented
     * by two spaces, so the indent tells us which node is the parent of each line.
     */
    private TreeItem<String> buildTree(String rendered) {
        String[] lines = rendered.split("\n");
        TreeItem<String> root = new TreeItem<>("Inventory");
        root.setExpanded(true);
        Deque<TreeItem<String>> parents = new ArrayDeque<>();
        parents.push(root);
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            if (line.isBlank()) {
                continue;
            }
            int level = (line.length() - line.stripLeading().length()) / 2;
            while (parents.size() > level + 1) {
                parents.pop();
            }
            TreeItem<String> node = new TreeItem<>(line.strip());
            node.setExpanded(true);
            parents.peek().getChildren().add(node);
            parents.push(node);
        }
        // Kits first, so the interesting nesting is at the top.
        root.getChildren().sort((a, b) -> Boolean.compare(!a.getValue().startsWith("+"), !b.getValue().startsWith("+")));
        return root;
    }

    // ---------- Shared helpers ----------

    private void refresh() {
        List<InventoryItemSummary> inventory = facade.listInventory();
        rows.setAll(inventory);
        tree.setRoot(buildTree(facade.renderInventoryTree()));

        InventoryItemSummary picked = componentPicker.getValue();
        componentPicker.getItems().setAll(inventory);
        if (picked != null) {
            inventory.stream().filter(i -> i.id().equals(picked.id())).findFirst().ifPresent(componentPicker::setValue);
        }
        refreshCustomList();

        LocalDate today = LocalDate.now();
        long expired = inventory.stream().filter(s -> !s.isKit() && s.earliestExpirationDate() != null
                && s.earliestExpirationDate().isBefore(today)).count();
        long soon = inventory.stream().filter(s -> !s.isKit() && s.earliestExpirationDate() != null
                && !s.earliestExpirationDate().isBefore(today)
                && !s.earliestExpirationDate().isAfter(today.plusDays(EXPIRING_SOON_DAYS))).count();
        summaryPills.getChildren().clear();
        if (expired == 0 && soon == 0) {
            summaryPills.getChildren().add(Ui.pill("Nothing expires in the next " + EXPIRING_SOON_DAYS + " days", "green"));
        } else {
            if (expired > 0) {
                summaryPills.getChildren().add(Ui.pill(expired + " expired", "red"));
            }
            if (soon > 0) {
                summaryPills.getChildren().add(Ui.pill(soon + " expiring soon", "amber"));
            }
        }
    }

    /** Runs a facade call; on success refreshes and lets the caller show a message, on failure shows why. */
    private <T> void run(Supplier<T> call, java.util.function.Consumer<T> onSuccess) {
        Ui.guard(() -> {
            T result = call.get();
            refresh();
            onSuccess.accept(result);
        });
    }

    private static String categoryTone(String category) {
        return switch (category.toLowerCase()) {
            case "food" -> "green";
            case "hygiene" -> "blue";
            case "shelter" -> "violet";
            default -> "slate";
        };
    }

    private static StringConverter<String> humanConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(String s) {
                return s == null ? "" : Ui.humanize(s);
            }

            @Override
            public String fromString(String s) {
                return s == null ? null : s.trim().toUpperCase().replace(' ', '_');
            }
        };
    }
}
