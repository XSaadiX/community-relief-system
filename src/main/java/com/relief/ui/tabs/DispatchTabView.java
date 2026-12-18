package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.VolunteerProfile;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/** Tab 5: delivery lifecycle controls backed by State and Command. */
public class DispatchTabView extends VBox {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final ReliefCoordinatorFacade facade;
    private final TableView<DeliverySummary> missions = new TableView<>();
    private final ListView<String> audit = new ListView<>();
    private final ComboBox<VolunteerProfile> volunteers = new ComboBox<>();

    public DispatchTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;
        setSpacing(10); setPadding(new Insets(14));
        Label header = new Label("Volunteer Dispatch & Delivery");
        header.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        configureTable();
        volunteers.setPromptText("Select volunteer");
        volunteers.setItems(FXCollections.observableArrayList(facade.listVolunteers()));
        Button assign = action("Assign Volunteer", () -> withMission(m -> facade.assignVolunteer(m, selectedVolunteer())));
        Button schedule = action("Schedule Pickup (+2h)", () -> withMission(m -> facade.schedulePickup(m, LocalDateTime.now().plusHours(2))));
        Button transit = action("Start Transit", () -> withMission(facade::startTransit));
        Button handoff = action("Confirm Handoff", () -> withSignature((m, signature) -> facade.confirmHandoff(m, signature)));
        Button failure = action("Report Failure", () -> withReason((m, reason) -> facade.reportDeliveryFailure(m, reason)));
        Button retry = action("Retry Mission", () -> withReason((m, reason) -> facade.retryMission(m, reason)));
        Button cancel = action("Cancel Mission", () -> withReason((m, reason) -> facade.cancelMission(m, reason)));
        Button undo = new Button("Undo Last Action (Command)");
        undo.setOnAction(e -> runAction(() -> { if (!facade.undoLastDispatchAction()) info("Nothing to undo."); }));
        Button refresh = new Button("Refresh"); refresh.setOnAction(e -> refresh());
        FlowPane actions = new FlowPane(8, 8, volunteers, assign, schedule, transit, handoff, failure, retry, cancel, undo, refresh);
        actions.setPadding(new Insets(4, 0, 4, 0));
        Label missionsLabel = new Label("Delivery Missions"); missionsLabel.setStyle("-fx-font-weight: bold;");
        Label auditLabel = new Label("Command Audit Log"); auditLabel.setStyle("-fx-font-weight: bold;");
        audit.setPrefHeight(145);
        getChildren().addAll(header, actions, missionsLabel, missions, auditLabel, audit);
        VBox.setVgrow(missions, Priority.ALWAYS);
        missions.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        facade.getEventPublisher().subscribe(event -> {
            if (event.type() == ReliefEventType.DISPATCH_UPDATED || event.type() == ReliefEventType.ACCOUNT_UPDATED) {
                Platform.runLater(this::refresh);
            }
        });
        refresh();
    }

    private void configureTable() {
        addColumn("Mission ID", DeliverySummary::missionId);
        addColumn("Request ID", DeliverySummary::requestId);
        addColumn("Partner", DeliverySummary::partnerId);
        addColumn("Item / Kit", DeliverySummary::itemOrKitId);
        addColumn("Qty", d -> Integer.toString(d.quantity()));
        addColumn("Volunteer", d -> value(d.assignedVolunteerId()));
        addColumn("Status", d -> d.status().name());
        addColumn("Pickup Time", d -> d.scheduledPickupTime() == null ? "—" : TIME.format(d.scheduledPickupTime()));
        addColumn("Retries", d -> Integer.toString(d.retryCount()));
        addColumn("Last Note", d -> value(d.lastAuditNote()));
        missions.setPlaceholder(new Label("No delivery missions yet. Commit an allocation to create one."));
    }
    private void addColumn(String title, Function<DeliverySummary, String> getter) {
        TableColumn<DeliverySummary, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(getter.apply(cell.getValue())));
        missions.getColumns().add(column);
    }
    private Button action(String title, Runnable task) { Button b = new Button(title); b.setOnAction(e -> runAction(task)); return b; }
    private String selectedVolunteer() {
        VolunteerProfile v = volunteers.getValue();
        if (v == null) throw new IllegalArgumentException("Select a volunteer first.");
        return v.getId();
    }
    private String selectedMission() {
        DeliverySummary m = missions.getSelectionModel().getSelectedItem();
        if (m == null) throw new IllegalArgumentException("Select a mission in the table first.");
        return m.missionId();
    }
    private void withMission(Function<String, ?> operation) { String id = selectedMission(); operation.apply(id); }
    private void withReason(MissionReasonAction operation) {
        String id = selectedMission();
        TextInputDialog dialog = new TextInputDialog(); dialog.setTitle("Dispatch note"); dialog.setHeaderText("Enter a reason or note");
        dialog.showAndWait().ifPresent(reason -> {
            if (reason.isBlank()) showWarning("A reason is required before this action can continue.");
            else runAction(() -> operation.run(id, reason.trim()));
        });
    }
    private void withSignature(MissionSignatureAction operation) {
        String id = selectedMission();
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Confirm handoff");
        dialog.setHeaderText("Enter the recipient's signature");
        dialog.showAndWait().ifPresent(signature -> {
            if (signature.isBlank()) showWarning("A recipient signature is required to confirm handoff.");
            else runAction(() -> operation.run(id, signature.trim()));
        });
    }
    private void runAction(Runnable operation) {
        try { operation.run(); refresh(); }
        catch (RuntimeException ex) { Alert a = new Alert(Alert.AlertType.WARNING); a.setTitle("Dispatch action unavailable"); a.setHeaderText("The action could not be completed"); a.setContentText(ex.getMessage()); a.showAndWait(); refresh(); }
    }
    private void refresh() {
        String selectedMissionId = missions.getSelectionModel().getSelectedItem() == null
                ? null : missions.getSelectionModel().getSelectedItem().missionId();
        String selectedVolunteerId = volunteers.getValue() == null ? null : volunteers.getValue().getId();
        missions.setItems(FXCollections.observableArrayList(facade.listDeliveryMissions()));
        if (selectedMissionId != null) {
            missions.getItems().stream().filter(m -> m.missionId().equals(selectedMissionId)).findFirst()
                    .ifPresent(missions.getSelectionModel()::select);
        }
        audit.setItems(FXCollections.observableArrayList(facade.getDispatchAuditLog()));
        volunteers.setItems(FXCollections.observableArrayList(facade.listVolunteers()));
        if (selectedVolunteerId != null) {
            volunteers.getItems().stream().filter(v -> v.getId().equals(selectedVolunteerId)).findFirst()
                    .ifPresent(volunteers::setValue);
        }
    }
    private void info(String message) { new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK).showAndWait(); }
    private void showWarning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Missing information");
        alert.setHeaderText("Please complete the required field");
        alert.setContentText(message);
        alert.showAndWait();
    }
    private String value(String v) { return v == null || v.isBlank() ? "—" : v; }
    @FunctionalInterface private interface MissionReasonAction { Object run(String missionId, String reason); }
    @FunctionalInterface private interface MissionSignatureAction { Object run(String missionId, String signature); }
}
