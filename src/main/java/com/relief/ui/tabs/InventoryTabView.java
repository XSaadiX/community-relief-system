package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.model.InventoryItemSummary;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Tab 2 UI — Owned exclusively by Member 2 (Donations, Inventory & Aid Kits — Composite & Builder).
 *
 * Left: donation intake form and the kit builder (4 Director presets + a custom kit made with the Builder).
 * Right: inventory table with expiry highlights and the Composite tree of items and nested kits.
 */
public class InventoryTabView extends VBox {
    private static final int EXPIRING_SOON_DAYS = 30;

    private final ReliefCoordinatorFacade facade;
    private final ObservableList<InventoryItemSummary> rows = FXCollections.observableArrayList();
    private final TableView<InventoryItemSummary> table = new TableView<>(rows);
    private final TreeView<String> tree = new TreeView<>();
    private final Label expiryLabel = new Label();
    private final ComboBox<String> componentPicker = new ComboBox<>();
    private final Map<String, Integer> customComponents = new LinkedHashMap<>();
    private final ListView<String> customComponentList = new ListView<>();

    public InventoryTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 2: Donations, Inventory & Aid Kits (Member 2 — Composite & Builder)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        VBox left = new VBox(10, donationForm(), presetPanel(), customKitPanel());
        left.setPrefWidth(400);
        ScrollPane leftScroll = new ScrollPane(left);
        leftScroll.setFitToWidth(true);
        leftScroll.setMinWidth(420);

        VBox right = new VBox(8, inventoryTable(), treePanel());
        HBox.setHgrow(right, Priority.ALWAYS);

        HBox body = new HBox(12, leftScroll, right);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().addAll(header, body);

        refresh();
        // Allocations and dispatches in other tabs change stock too, so refresh on every event.
        facade.getEventPublisher().subscribe(event -> Platform.runLater(this::refresh));
    }

    // ---------- Donation intake ----------

    private TitledPane donationForm() {
        TextField idField = new TextField();
        idField.setPromptText("e.g. ITM-RICE");
        TextField nameField = new TextField();
        ComboBox<String> categoryBox = new ComboBox<>(FXCollections.observableArrayList("FOOD", "HYGIENE", "SHELTER"));
        categoryBox.getSelectionModel().selectFirst();
        Spinner<Integer> qtySpinner = new Spinner<>(1, 100_000, 10);
        qtySpinner.setEditable(true);
        DatePicker expiryPicker = new DatePicker(LocalDate.now().plusMonths(6));
        TextField binField = new TextField();
        binField.setPromptText("e.g. A-04");

        GridPane grid = formGrid();
        grid.addRow(0, new Label("Item ID"), idField);
        grid.addRow(1, new Label("Name"), nameField);
        grid.addRow(2, new Label("Category"), categoryBox);
        grid.addRow(3, new Label("Quantity"), qtySpinner);
        grid.addRow(4, new Label("Expiration"), expiryPicker);
        grid.addRow(5, new Label("Warehouse bin"), binField);

        Button recordBtn = new Button("Record Donation");
        recordBtn.setOnAction(e -> run("Record donation", () -> facade.recordDonation(
                idField.getText().trim(), nameField.getText().trim(), categoryBox.getValue(),
                qtySpinner.getValue(), expiryPicker.getValue(), binField.getText().trim()),
                saved -> "Recorded donation. " + saved.id() + " now has " + saved.availableQuantity() + " units."));

        VBox box = new VBox(8, grid, recordBtn);
        return section("Donation Intake", box);
    }

    // ---------- Builder: Director presets ----------

    private TitledPane presetPanel() {
        Button food = presetButton("Build Family Food Kit", "KIT-FOOD-FAM", "FAMILY_FOOD");
        Button hygiene = presetButton("Build Hygiene Kit", "KIT-HYGIENE-EMG", "EMERGENCY_HYGIENE");
        Button winter = presetButton("Build Winter Shelter Kit", "KIT-WINTER", "WINTER_SHELTER");
        Button bundle = presetButton("Build Nested Household Bundle", "KIT-FULL-HOUSEHOLD", "FULL_HOUSEHOLD_BUNDLE");
        Label hint = new Label("Each button runs one AidKitDirector recipe on the StandardAidKitBuilder.");
        hint.setWrapText(true);
        hint.setStyle("-fx-text-fill: #555;");
        return section("Preset Kits (Director)", new VBox(6, hint, food, hygiene, winter, bundle));
    }

    private Button presetButton(String text, String kitId, String presetType) {
        Button btn = new Button(text);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setOnAction(e -> run(text, () -> facade.assemblePresetKit(kitId, presetType),
                kit -> kit.name() + " (" + kit.id() + ") is ready. Buildable now: " + kit.availableQuantity()));
        return btn;
    }

    // ---------- Builder: custom kit ----------

    private TitledPane customKitPanel() {
        TextField kitIdField = new TextField();
        kitIdField.setPromptText("e.g. KIT-BABY-CARE");
        TextField kitNameField = new TextField();
        ComboBox<String> categoryBox = new ComboBox<>(
                FXCollections.observableArrayList("FOOD", "HYGIENE", "SHELTER", "MIXED"));
        categoryBox.getSelectionModel().select("MIXED");
        Spinner<Integer> shelfSpinner = new Spinner<>(0, 3650, 90);
        shelfSpinner.setEditable(true);
        Spinner<Integer> perKitSpinner = new Spinner<>(1, 100, 1);
        perKitSpinner.setEditable(true);
        perKitSpinner.setPrefWidth(80);
        componentPicker.setMaxWidth(Double.MAX_VALUE);
        customComponentList.setPrefHeight(90);

        Button addBtn = new Button("Add");
        addBtn.setOnAction(e -> {
            String id = componentPicker.getValue();
            if (id == null) {
                showError("Add component", "Pick an item or kit first.");
                return;
            }
            customComponents.merge(id, perKitSpinner.getValue(), Integer::sum);
            refreshCustomList();
        });
        GridPane grid = formGrid();
        grid.addRow(0, new Label("Kit ID"), kitIdField);
        grid.addRow(1, new Label("Kit name"), kitNameField);
        grid.addRow(2, new Label("Category"), categoryBox);
        grid.addRow(3, new Label("Shelf life (days)"), shelfSpinner);
        grid.addRow(4, new Label("Component"), componentPicker);
        grid.addRow(5, new Label("Units per kit"), new HBox(6, perKitSpinner, addBtn));

        Button buildBtn = new Button("Build Custom Kit");
        buildBtn.setOnAction(e -> run("Build custom kit", () -> facade.assembleCustomKit(
                kitIdField.getText().trim(), kitNameField.getText().trim(), categoryBox.getValue(),
                Map.copyOf(customComponents), shelfSpinner.getValue()),
                kit -> {
                    customComponents.clear();
                    refreshCustomList();
                    return kit.name() + " (" + kit.id() + ") built. Buildable now: " + kit.availableQuantity();
                }));

        return section("Custom Kit (Builder)", new VBox(8, grid, new Label("Components in this kit:"),
                customComponentList, buildBtn));
    }

    private void refreshCustomList() {
        customComponentList.getItems().setAll(customComponents.entrySet().stream()
                .map(en -> en.getValue() + " x " + en.getKey())
                .toList());
    }

    // ---------- Inventory table ----------

    private VBox inventoryTable() {
        TableColumn<InventoryItemSummary, String> idCol = column("ID", 150, s -> s.id());
        TableColumn<InventoryItemSummary, String> nameCol = column("Name", 210, s -> s.name());
        TableColumn<InventoryItemSummary, String> typeCol = column("Type", 60, s -> s.isKit() ? "KIT" : "ITEM");
        TableColumn<InventoryItemSummary, Integer> qtyCol = new TableColumn<>("Available Qty");
        qtyCol.setPrefWidth(110);
        qtyCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().availableQuantity()));
        TableColumn<InventoryItemSummary, String> expCol = column("Earliest Expiration", 150,
                s -> s.earliestExpirationDate() == null ? "-" : s.earliestExpirationDate().toString());
        table.getColumns().setAll(List.of(idCol, nameCol, typeCol, qtyCol, expCol));
        table.setPrefHeight(300);
        table.setPlaceholder(new Label("No inventory yet."));

        // Expired rows are red, rows expiring within 30 days are amber.
        table.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(InventoryItemSummary item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.earliestExpirationDate() == null) {
                    setStyle("");
                } else if (item.earliestExpirationDate().isBefore(LocalDate.now())) {
                    setStyle("-fx-background-color: #f8d7da;");
                } else if (!item.earliestExpirationDate().isAfter(LocalDate.now().plusDays(EXPIRING_SOON_DAYS))) {
                    setStyle("-fx-background-color: #fff3cd;");
                } else {
                    setStyle("");
                }
            }
        });

        Label title = new Label("Inventory (items and kits)");
        title.setStyle("-fx-font-weight: bold;");
        return new VBox(4, title, expiryLabel, table);
    }

    private static TableColumn<InventoryItemSummary, String> column(
            String title, double width, Function<InventoryItemSummary, String> value) {
        TableColumn<InventoryItemSummary, String> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(c -> new ReadOnlyStringWrapper(value.apply(c.getValue())));
        return col;
    }

    // ---------- Composite tree ----------

    private VBox treePanel() {
        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> refresh());
        tree.setShowRoot(true);
        VBox.setVgrow(tree, Priority.ALWAYS);

        Label title = new Label("Composite tree (nested kits are shown inside their parent)");
        title.setStyle("-fx-font-weight: bold;");
        return new VBox(4, new HBox(8, title, refreshBtn), tree);
    }

    /**
     * Turns the text from renderInventoryTree() into a TreeView. Each level in that text is indented
     * by two spaces, so the indent tells us which node is the parent of each line.
     */
    private TreeItem<String> buildTree(String rendered) {
        String[] lines = rendered.split("\n");
        TreeItem<String> root = new TreeItem<>(lines.length > 0 ? lines[0].replace("=", "").trim() : "Inventory");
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
        return root;
    }

    // ---------- Shared helpers ----------

    private void refresh() {
        List<InventoryItemSummary> inventory = facade.listInventory();
        rows.setAll(inventory);
        tree.setRoot(buildTree(facade.renderInventoryTree()));

        String picked = componentPicker.getValue();
        componentPicker.getItems().setAll(inventory.stream().map(InventoryItemSummary::id).toList());
        componentPicker.setValue(picked);

        LocalDate today = LocalDate.now();
        long expired = inventory.stream().filter(s -> !s.isKit() && s.earliestExpirationDate() != null
                && s.earliestExpirationDate().isBefore(today)).count();
        long soon = inventory.stream().filter(s -> !s.isKit() && s.earliestExpirationDate() != null
                && !s.earliestExpirationDate().isBefore(today)
                && !s.earliestExpirationDate().isAfter(today.plusDays(EXPIRING_SOON_DAYS))).count();
        expiryLabel.setText(expired == 0 && soon == 0
                ? "No items expire in the next " + EXPIRING_SOON_DAYS + " days."
                : expired + " expired item(s), " + soon + " item(s) expiring within " + EXPIRING_SOON_DAYS + " days.");
        expiryLabel.setStyle(expired > 0 ? "-fx-text-fill: #b02a37;" : soon > 0 ? "-fx-text-fill: #8a6d00;" : "-fx-text-fill: #2e7d32;");
    }

    /** Runs a facade call, shows the result or the error, then refreshes the table and tree. */
    private <T> void run(String action, Supplier<T> call, Function<T, String> successMessage) {
        try {
            T result = call.get();
            refresh();
            Alert ok = new Alert(Alert.AlertType.INFORMATION, successMessage.apply(result));
            ok.setHeaderText(action);
            ok.showAndWait();
        } catch (AccessDeniedException ex) {
            showError(action + " — access denied", ex.getMessage());
        } catch (RuntimeException ex) {
            showError(action, ex.getMessage());
        }
    }

    private static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message == null ? "Unexpected error." : message);
        alert.setHeaderText(title);
        alert.showAndWait();
    }

    private static GridPane formGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        return grid;
    }

    private static TitledPane section(String title, VBox content) {
        content.setPadding(new Insets(8));
        TitledPane pane = new TitledPane(title, content);
        pane.setCollapsible(false);
        return pane;
    }
}
