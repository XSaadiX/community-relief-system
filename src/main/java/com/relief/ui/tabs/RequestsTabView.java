package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Tab 3 UI - Owned exclusively by Member 3 (Assistance Requests & Partner Import - Factory Method & Adapter).
 * Sections: manual intake form (Factory Method demo), multi-format import (Adapter demo),
 * requests queue with Approve / Reject (mandatory reason) verification actions.
 */
public class RequestsTabView extends VBox {
    private final ReliefCoordinatorFacade facade;

    private final ComboBox<PartnerOrganization> partnerBox = new ComboBox<>();
    private final ComboBox<RequestCategory> categoryBox = new ComboBox<>();
    private final ComboBox<UrgencyLevel> urgencyBox = new ComboBox<>();
    private final TextField householdsField = new TextField();
    private final ComboBox<InventoryItemSummary> itemBox = new ComboBox<>();
    private final CheckBox showAllItems = new CheckBox("Show all items");
    private final TextField quantityField = new TextField();
    private final TextField notesField = new TextField();

    private final ComboBox<String> formatBox = new ComboBox<>();
    private final TextArea payloadArea = new TextArea();

    private final TableView<RequestSummary> table = new TableView<>();
    private final Label statusLabel = new Label("Ready.");

    public RequestsTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 3: Assistance Requests & Verification (Member 3 - Factory Method & Adapter)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        HBox top = new HBox(16, buildIntakePanel(), buildImportPanel());
        HBox.setHgrow(top.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(top.getChildren().get(1), Priority.ALWAYS);

        buildTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        getChildren().addAll(header, top, new Label("Requests Queue (select a row to review):"),
                table, buildReviewBar(), statusLabel);

        refreshAll();
        // Observer: refresh whenever any module publishes an event (allocation changes request statuses, etc.)
        facade.getEventPublisher().subscribe(event -> Platform.runLater(this::refreshAll));
    }

    // ---------------------------------------------------------------- manual intake (Factory Method demo)
    private VBox buildIntakePanel() {
        Label title = new Label("Manual Request Intake (Factory Method)");
        title.setStyle("-fx-font-weight: bold;");

        categoryBox.getItems().addAll(RequestCategory.values());
        categoryBox.setValue(RequestCategory.FOOD);
        urgencyBox.getItems().addAll(UrgencyLevel.values());
        urgencyBox.setValue(UrgencyLevel.MEDIUM);
        householdsField.setPromptText("e.g. 10");
        quantityField.setPromptText("e.g. 20");
        notesField.setPromptText("Dietary needs / hazard description (required for CRITICAL)");

        itemBox.setConverter(new StringConverter<>() {
            @Override public String toString(InventoryItemSummary i) {
                return i == null ? "" : i.id() + " - " + i.name() + " (" + i.availableQuantity() + " avail)";
            }
            @Override public InventoryItemSummary fromString(String s) { return null; }
        });
        itemBox.setPrefWidth(320);
        categoryBox.setOnAction(e -> refreshItems());
        showAllItems.setOnAction(e -> refreshItems());

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(6);
        int r = 0;
        form.addRow(r++, new Label("Partner:"), partnerBox);
        form.addRow(r++, new Label("Category:"), categoryBox);
        form.addRow(r++, new Label("Urgency:"), urgencyBox);
        form.addRow(r++, new Label("Households:"), householdsField);
        form.addRow(r++, new Label("Item / Kit:"), new HBox(8, itemBox, showAllItems));
        form.addRow(r++, new Label("Quantity:"), quantityField);
        form.addRow(r++, new Label("Notes:"), notesField);
        partnerBox.setPrefWidth(320);
        form.getChildren().forEach(n -> { if (n instanceof Label l) l.setMinWidth(Region.USE_PREF_SIZE); });
        showAllItems.setMinWidth(Region.USE_PREF_SIZE);
        itemBox.setPrefWidth(250);

        Button submit = new Button("Submit Request");
        submit.setOnAction(e -> run(this::submitManual));

        VBox box = new VBox(8, title, form, submit);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-border-color: #CBD5E1; -fx-border-radius: 6;");
        return box;
    }

    private void submitManual() {
        PartnerOrganization partner = partnerBox.getValue();
        InventoryItemSummary item = itemBox.getValue();
        if (partner == null) throw new ValidationException("Please choose a partner.");
        if (item == null) throw new ValidationException("Please choose an item or kit.");
        RequestIntakeDTO dto = new RequestIntakeDTO(
                partner.id(), categoryBox.getValue(), urgencyBox.getValue(),
                Integer.parseInt(householdsField.getText().trim()),
                item.id(),
                Integer.parseInt(quantityField.getText().trim()),
                notesField.getText() == null ? "" : notesField.getText().trim(),
                "MANUAL");
        RequestSummary created = facade.submitRequest(dto);
        status("Submitted " + created.requestId() + " (" + created.category() + ", " + created.urgency() + ").");
        quantityField.clear();
        notesField.clear();
        refreshAll();
    }

    // ---------------------------------------------------------------- partner import (Adapter demo)
    private VBox buildImportPanel() {
        Label title = new Label("Partner Batch Import (Adapter: CSV / JSON / PIPE)");
        title.setStyle("-fx-font-weight: bold;");

        Button csvBtn = new Button("Import CSV (Partner A)");
        csvBtn.setOnAction(e -> run(() -> importSample("partner_a.csv", "CSV")));
        Button jsonBtn = new Button("Import JSON (Partner B)");
        jsonBtn.setOnAction(e -> run(() -> importSample("partner_b.json", "JSON")));
        Button pipeBtn = new Button("Import Pipe-Delimited (Partner C)");
        pipeBtn.setOnAction(e -> run(() -> importSample("partner_c.txt", "PIPE")));

        formatBox.getItems().addAll("CSV", "JSON", "PIPE");
        formatBox.setValue("CSV");
        Button pastedBtn = new Button("Import Pasted Payload");
        pastedBtn.setOnAction(e -> run(() -> doImport(formatBox.getValue(), payloadArea.getText())));

        payloadArea.setPromptText("Paste custom CSV / JSON / PIPE here, pick the format, then click \"Import Pasted Payload\"");
        payloadArea.setPrefRowCount(7);
        payloadArea.setStyle("-fx-font-family: 'monospaced';");

        VBox box = new VBox(8, title, importButtons(csvBtn, jsonBtn, pipeBtn),
                payloadArea, new HBox(8, new Label("Format:"), formatBox, pastedBtn));
        box.setPadding(new Insets(10));
        box.setStyle("-fx-border-color: #CBD5E1; -fx-border-radius: 6;");
        return box;
    }

    private FlowPane importButtons(Button... buttons) {
        FlowPane pane = new FlowPane(8, 6, buttons);
        for (Button b : buttons) b.setMinWidth(Region.USE_PREF_SIZE);
        return pane;
    }

    private void importSample(String fileName, String format) {
        try (InputStream in = getClass().getResourceAsStream("/sample-data/" + fileName)) {
            if (in == null) throw new ValidationException("Sample file not found: " + fileName);
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            payloadArea.setText(text);
            formatBox.setValue(format);
            doImport(format, text);
        } catch (IOException ex) {
            throw new ValidationException("Could not read " + fileName + ": " + ex.getMessage());
        }
    }

    private void doImport(String format, String payload) {
        List<RequestSummary> created = facade.importPartnerBatch(format, payload);
        status("Imported " + created.size() + " request(s) from " + format + " feed: "
                + created.stream().map(RequestSummary::requestId).toList());
        refreshAll();
    }

    // ---------------------------------------------------------------- queue + verification
    private void buildTable() {
        table.getColumns().add(col("Request ID", RequestSummary::requestId, 90));
        table.getColumns().add(col("Partner", RequestSummary::partnerId, 80));
        table.getColumns().add(col("Category", r -> r.category().name(), 90));
        table.getColumns().add(col("Urgency", r -> r.urgency().name(), 90));
        table.getColumns().add(col("Item / Kit", RequestSummary::itemOrKitId, 130));
        table.getColumns().add(col("Qty", r -> String.valueOf(r.requestedQuantity()), 60));
        TableColumn<RequestSummary, String> statusCol = col("Status", r -> r.status().name(), 100);
        statusCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String s, boolean empty) {
                super.updateItem(s, empty);
                setText(empty ? null : s);
                String color = "-fx-text-fill: black;";
                if (!empty && s != null) {
                    switch (s) {
                        case "APPROVED", "FULFILLED" -> color = "-fx-text-fill: #15803D; -fx-font-weight: bold;";
                        case "REJECTED" -> color = "-fx-text-fill: #B91C1C; -fx-font-weight: bold;";
                        case "SUBMITTED" -> color = "-fx-text-fill: #B45309; -fx-font-weight: bold;";
                        default -> { }
                    }
                }
                setStyle(color);
            }
        });
        table.getColumns().add(statusCol);
        table.getColumns().add(col("Review Reason", RequestSummary::reviewReason, 300));
        table.setPrefHeight(240);
    }

    private HBox buildReviewBar() {
        Button approve = new Button("Approve Selected");
        approve.setOnAction(e -> run(this::approveSelected));
        Button reject = new Button("Reject Selected");
        reject.setOnAction(e -> run(this::rejectSelected));
        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> refreshAll());
        return new HBox(8, approve, reject, refresh);
    }

    private RequestSummary selectedOrThrow() {
        RequestSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) throw new ValidationException("Select a request in the table first.");
        return selected;
    }

    private void approveSelected() {
        RequestSummary selected = selectedOrThrow();
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Approve " + selected.requestId());
        dialog.setHeaderText("Optional reviewer note");
        dialog.setContentText("Note:");
        Optional<String> note = dialog.showAndWait();
        if (note.isEmpty()) return; // user cancelled
        RequestSummary updated = facade.approveRequest(selected.requestId(), note.get());
        status("Approved " + updated.requestId() + ".");
        refreshAll();
    }

    private void rejectSelected() {
        RequestSummary selected = selectedOrThrow();
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Reject " + selected.requestId());
        dialog.setHeaderText("A rejection reason is MANDATORY");
        dialog.setContentText("Reason:");
        Optional<String> reason = dialog.showAndWait();
        if (reason.isEmpty()) return; // user cancelled
        if (reason.get().isBlank()) throw new ValidationException("A rejection reason is mandatory.");
        RequestSummary updated = facade.rejectRequest(selected.requestId(), reason.get().trim());
        status("Rejected " + updated.requestId() + ": " + updated.reviewReason());
        refreshAll();
    }

    // ---------------------------------------------------------------- helpers
    private void refreshAll() {
        RequestSummary keep = table.getSelectionModel().getSelectedItem();
        table.setItems(FXCollections.observableArrayList(facade.listRequests()));
        if (keep != null) {
            table.getItems().stream().filter(r -> r.requestId().equals(keep.requestId()))
                    .findFirst().ifPresent(r -> table.getSelectionModel().select(r));
        }
        PartnerOrganization p = partnerBox.getValue();
        partnerBox.setItems(FXCollections.observableArrayList(facade.listPartners()));
        if (p != null) {
            partnerBox.getItems().stream().filter(x -> x.id().equals(p.id())).findFirst().ifPresent(partnerBox::setValue);
        } else if (!partnerBox.getItems().isEmpty()) {
            partnerBox.setValue(partnerBox.getItems().get(0));
        }
        refreshItems();
    }

    private void refreshItems() {
        InventoryItemSummary old = itemBox.getValue();
        RequestCategory cat = categoryBox.getValue();
        List<InventoryItemSummary> items = facade.listInventory().stream()
                .filter(i -> showAllItems.isSelected() || cat == null || cat.name().equalsIgnoreCase(i.category()))
                .toList();
        itemBox.setItems(FXCollections.observableArrayList(items));
        if (old != null) {
            items.stream().filter(i -> i.id().equals(old.id())).findFirst().ifPresent(itemBox::setValue);
        }
        if (itemBox.getValue() == null && !items.isEmpty()) itemBox.setValue(items.get(0));
    }

    private static TableColumn<RequestSummary, String> col(String title, Function<RequestSummary, String> getter, double width) {
        TableColumn<RequestSummary, String> c = new TableColumn<>(title);
        c.setCellValueFactory(cd -> new SimpleStringProperty(getter.apply(cd.getValue())));
        c.setPrefWidth(width);
        return c;
    }

    /** Runs a UI action and turns every expected exception into a friendly alert instead of a crash. */
    private void run(Runnable action) {
        try {
            action.run();
        } catch (AccessDeniedException ex) {
            alert(Alert.AlertType.WARNING, "Access Denied (Protection Proxy)", ex.getMessage());
        } catch (ValidationException | InvalidStateTransitionException ex) {
            alert(Alert.AlertType.WARNING, "Validation / State Error", ex.getMessage());
        } catch (NumberFormatException ex) {
            alert(Alert.AlertType.WARNING, "Invalid number", "Households and Quantity must be whole numbers.");
        }
    }

    private void alert(Alert.AlertType type, String title, String message) {
        Alert a = new Alert(type);
        a.setTitle(title);
        a.setHeaderText(title);
        a.setContentText(message);
        a.showAndWait();
        status("Blocked: " + message);
    }

    private void status(String message) {
        statusLabel.setText(message);
    }
}
