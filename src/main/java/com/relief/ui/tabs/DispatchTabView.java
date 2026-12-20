package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.VolunteerProfile;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Toasts;
import com.relief.ui.kit.Ui;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Deliveries: each confirmed share of stock becomes a delivery. Pick one, then move it step by step
 * from volunteer to doorstep. Every step is logged and the last one can be undone.
 */
public class DispatchTabView extends VBox {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMM, HH:mm");
    private static final DeliveryStatus[] STEPS = {DeliveryStatus.ASSIGNED, DeliveryStatus.PICKUP_SCHEDULED,
            DeliveryStatus.IN_TRANSIT, DeliveryStatus.DELIVERED};

    private final ReliefCoordinatorFacade facade;
    private final TableView<DeliverySummary> missions = new TableView<>();
    private final ListView<String> log = new ListView<>();
    private final ComboBox<VolunteerProfile> volunteers = new ComboBox<>();

    private final Label detailTitle = new Label("Pick a delivery");
    private final Label detailSub = new Label("Select a row on the left to see its progress and next step.");
    private final VBox steps = new VBox(6);
    private final VBox actionsBox = new VBox(8);

    private Button assignBtn, scheduleBtn, transitBtn, handoffBtn, failBtn, retryBtn, cancelBtn;

    private Map<String, String> partnerNames = Map.of();
    private Map<String, String> itemNames = Map.of();
    private Map<String, String> volunteerNames = Map.of();

    public DispatchTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;
        createButtons();

        Button undo = Ui.button("Undo last step", "secondary", Icons.UNDO, () -> Ui.guard(() -> {
            if (facade.undoLastDispatchAction()) {
                refresh();
                Toasts.success("Step undone", "The last delivery step was reversed.");
            } else {
                Toasts.info("Nothing to undo", "No delivery steps have been taken yet.");
            }
        }));
        HBox header = Ui.pageHeader("Deliveries",
                "Assign volunteers, schedule pickups and confirm each drop-off. Every step is logged and can be undone.",
                undo);

        VBox list = listCard();
        HBox.setHgrow(list, Priority.ALWAYS);
        VBox detail = detailCard();
        detail.setMinWidth(300);
        detail.setMaxWidth(320);
        HBox top = new HBox(16, list, detail);

        getChildren().add(Ui.page(header, top, logCard()));
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);

        facade.getEventPublisher().subscribe(event -> {
            ReliefEventType t = event.type();
            if (t == ReliefEventType.DISPATCH_UPDATED || t == ReliefEventType.ACCOUNT_UPDATED
                    || t == ReliefEventType.ALLOCATION_COMMITTED || t == ReliefEventType.ALLOCATION_ROLLED_BACK) {
                Platform.runLater(this::refresh);
            }
        });
        refresh();
    }

    private void createButtons() {
        assignBtn = Ui.button("Assign volunteer", null, Icons.PERSON,
                () -> act(m -> facade.assignVolunteer(m, selectedVolunteer()), "Volunteer assigned"));
        scheduleBtn = Ui.button("Schedule pickup in 2 hours", null, Icons.CLOCK,
                () -> act(m -> facade.schedulePickup(m, LocalDateTime.now().plusHours(2)), "Pickup scheduled"));
        transitBtn = Ui.button("Start the trip", null, Icons.TRUCK,
                () -> act(m -> facade.startTransit(m), "On the way"));
        handoffBtn = Ui.button("Confirm delivered", null, Icons.CHECK, this::confirmHandoff);
        failBtn = Ui.button("Report a problem", "secondary", Icons.WARNING,
                () -> withReason("What went wrong?", "e.g. Nobody at the address", "Report",
                        (m, r) -> facade.reportDeliveryFailure(m, r), "Problem reported"));
        retryBtn = Ui.button("Try again", null, Icons.REFRESH,
                () -> withReason("Why try again?", "e.g. Recipient called back", "Retry",
                        (m, r) -> facade.retryMission(m, r), "Delivery back on"));
        cancelBtn = Ui.button("Cancel delivery", "danger", Icons.CLOSE,
                () -> withReason("Why cancel this delivery?", "e.g. Family relocated", "Cancel delivery",
                        (m, r) -> facade.cancelMission(m, r), "Delivery cancelled"));
    }

    // ------------------------------------------------------------------ cards

    private VBox listCard() {
        missions.getColumns().add(Ui.column("ID", 82, DeliverySummary::missionId));
        missions.getColumns().add(Ui.column("FOR", 190, d -> partnerNames.getOrDefault(d.partnerId(), d.partnerId())));
        missions.getColumns().add(Ui.column("WHAT", 190, d -> d.quantity() + " × " + itemNames.getOrDefault(d.itemOrKitId(), d.itemOrKitId())));
        missions.getColumns().add(Ui.column("VOLUNTEER", 120, d -> volunteerNames.getOrDefault(d.assignedVolunteerId(), Ui.orDash(d.assignedVolunteerId()))));
        missions.getColumns().add(Ui.pillColumn("STATUS", 140, d -> statusText(d.status()), DispatchTabView::statusTone));
        missions.getColumns().add(Ui.column("PICKUP", 100, d -> d.scheduledPickupTime() == null ? "—" : TIME.format(d.scheduledPickupTime())));
        Ui.fit(missions, 1, 2);
        missions.setFixedCellSize(44);
        missions.setPrefHeight(420);
        missions.setPlaceholder(new Label("No deliveries yet. Confirm a plan on the Distribution page to create them."));
        missions.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showDetail(b));
        return Ui.card("All deliveries", "One delivery for each confirmed share of stock.", missions);
    }

    private VBox detailCard() {
        detailTitle.getStyleClass().add("card-title");
        detailSub.getStyleClass().add("card-subtitle");
        detailSub.setWrapText(true);

        volunteers.setPromptText("Choose a volunteer");
        volunteers.setMaxWidth(Double.MAX_VALUE);
        Function<VolunteerProfile, String> label = v -> v.getFullName() + " · " + Ui.orDash(v.getAssignedZone())
                + (v.isAvailable() ? "" : " (busy)");
        volunteers.setCellFactory(l -> new ListCell<>() {
            @Override protected void updateItem(VolunteerProfile v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : label.apply(v));
            }
        });
        volunteers.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(VolunteerProfile v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? "Choose a volunteer" : label.apply(v));
            }
        });
        for (Button b : new Button[]{assignBtn, scheduleBtn, transitBtn, handoffBtn, failBtn, retryBtn, cancelBtn}) {
            b.setMaxWidth(Double.MAX_VALUE);
        }

        VBox card = Ui.card(null, null);
        Label stepsLabel = new Label("PROGRESS");
        stepsLabel.getStyleClass().add("section-label");
        Label nextLabel = new Label("NEXT STEP");
        nextLabel.getStyleClass().add("section-label");
        card.getChildren().addAll(new VBox(2, detailTitle, detailSub), stepsLabel, steps, nextLabel, actionsBox);
        showDetail(null);
        return card;
    }

    private VBox logCard() {
        log.setPrefHeight(200);
        log.setPlaceholder(new Label("No steps taken yet."));
        return Ui.card("Delivery log", "Every step anyone takes, newest last. Undo reverses the most recent one.", log);
    }

    // ------------------------------------------------------------------ detail panel

    private void showDetail(DeliverySummary d) {
        steps.getChildren().clear();
        actionsBox.getChildren().clear();
        if (d == null) {
            detailTitle.setText("Pick a delivery");
            detailSub.setText("Select a row to see its progress and what to do next.");
            for (DeliveryStatus s : STEPS) {
                addStep(stepText(s), "");
            }
            Label none = new Label("Nothing selected.");
            none.getStyleClass().add("empty-state");
            actionsBox.getChildren().add(none);
            return;
        }
        detailTitle.setText(d.quantity() + " × " + itemNames.getOrDefault(d.itemOrKitId(), d.itemOrKitId()));
        detailSub.setText("For " + partnerNames.getOrDefault(d.partnerId(), d.partnerId()) + " · " + d.missionId()
                + (d.retryCount() > 0 ? " · tried " + (d.retryCount() + 1) + " times" : ""));

        int reached = switch (d.status()) {
            case PENDING_ASSIGNMENT, CANCELLED -> -1;
            case ASSIGNED -> 0;
            case PICKUP_SCHEDULED -> 1;
            case IN_TRANSIT, FAILED_RETRYABLE -> 2;
            case DELIVERED -> 3;
        };
        for (int i = 0; i < STEPS.length; i++) {
            String cls = i < reached || (i == reached && d.status() == DeliveryStatus.DELIVERED) ? "done"
                    : i == reached ? (d.status() == DeliveryStatus.FAILED_RETRYABLE ? "failed" : "current") : "";
            addStep(i == 2 && d.status() == DeliveryStatus.FAILED_RETRYABLE ? "Problem" : stepText(STEPS[i]), cls);
        }

        Set<String> allowed = allowedFor(d.status());
        if (allowed.contains("assign")) actionsBox.getChildren().addAll(volunteers, assignBtn);
        if (allowed.contains("schedule")) actionsBox.getChildren().add(scheduleBtn);
        if (allowed.contains("transit")) actionsBox.getChildren().add(transitBtn);
        if (allowed.contains("handoff")) actionsBox.getChildren().add(handoffBtn);
        if (allowed.contains("retry")) actionsBox.getChildren().add(retryBtn);
        if (allowed.contains("fail")) actionsBox.getChildren().add(failBtn);
        if (allowed.contains("cancel")) actionsBox.getChildren().add(cancelBtn);
        if (allowed.isEmpty()) {
            HBox done = new HBox(10, Ui.icon(d.status() == DeliveryStatus.DELIVERED ? Icons.CHECK : Icons.INFO, 16, "callout-icon"),
                    new Label(d.status() == DeliveryStatus.DELIVERED
                            ? "Delivered. " + Ui.orDash(d.lastAuditNote()) : "This delivery was cancelled."));
            done.getStyleClass().addAll("callout", d.status() == DeliveryStatus.DELIVERED ? "callout-ok" : "callout-warn");
            actionsBox.getChildren().add(done);
        }
    }

    private void addStep(String text, String cls) {
        int n = steps.getChildren().size() + 1;
        Label dot = new Label(cls.equals("done") ? "" : String.valueOf(n));
        if (cls.equals("done")) {
            dot.setGraphic(Ui.icon(Icons.CHECK, 11, "step-check"));
        }
        dot.getStyleClass().add("step-dot");
        Label l = new Label(text);
        l.getStyleClass().add("step-text");
        HBox row = new HBox(10, dot, l);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("step-row");
        if (!cls.isEmpty()) {
            row.getStyleClass().add(cls);
        }
        steps.getChildren().add(row);
    }

    private static Set<String> allowedFor(DeliveryStatus s) {
        return switch (s) {
            case PENDING_ASSIGNMENT -> Set.of("assign", "cancel");
            case ASSIGNED -> Set.of("schedule", "cancel");
            case PICKUP_SCHEDULED -> Set.of("transit", "cancel");
            case IN_TRANSIT -> Set.of("handoff", "fail", "cancel");
            case FAILED_RETRYABLE -> Set.of("retry", "cancel");
            case DELIVERED, CANCELLED -> Set.of();
        };
    }

    private static String stepText(DeliveryStatus s) {
        return switch (s) {
            case ASSIGNED -> "Volunteer";
            case PICKUP_SCHEDULED -> "Pickup";
            case IN_TRANSIT -> "On the way";
            case DELIVERED -> "Delivered";
            default -> Ui.humanize(s);
        };
    }

    // ------------------------------------------------------------------ actions

    private String selectedVolunteer() {
        VolunteerProfile v = volunteers.getValue();
        if (v == null) throw new IllegalArgumentException("Choose a volunteer first.");
        return v.getId();
    }

    private String selectedMission() {
        DeliverySummary m = missions.getSelectionModel().getSelectedItem();
        if (m == null) throw new IllegalArgumentException("Select a delivery in the list first.");
        return m.missionId();
    }

    private void act(Function<String, DeliverySummary> step, String doneTitle) {
        Ui.guard(() -> {
            DeliverySummary updated = step.apply(selectedMission());
            refresh();
            Toasts.success(doneTitle, updated.missionId() + " is now: " + statusText(updated.status()).toLowerCase() + ".");
        });
    }

    private void withReason(String question, String placeholder, String ok, ReasonStep step, String doneTitle) {
        Ui.guard(() -> {
            String id = selectedMission();
            Ui.ask(id, question, placeholder, ok).ifPresent(reason -> Ui.guard(() -> {
                if (reason.isBlank()) throw new IllegalArgumentException("Please give a short reason.");
                DeliverySummary updated = step.run(id, reason);
                refresh();
                Toasts.success(doneTitle, updated.missionId() + " is now: " + statusText(updated.status()).toLowerCase() + ".");
            }));
        });
    }

    private void confirmHandoff() {
        Ui.guard(() -> {
            String id = selectedMission();
            Ui.ask(id, "Who received the delivery?", "Recipient's name as signature", "Confirm delivered")
                    .ifPresent(sig -> Ui.guard(() -> {
                        if (sig.isBlank()) throw new IllegalArgumentException("A recipient signature is needed to confirm delivery.");
                        facade.confirmHandoff(id, sig);
                        refresh();
                        Toasts.success("Delivered", id + " was received by " + sig + ".");
                    }));
        });
    }

    // ------------------------------------------------------------------ refresh

    private void refresh() {
        partnerNames = facade.listPartners().stream()
                .collect(Collectors.toMap(PartnerOrganization::id, PartnerOrganization::name, (a, b) -> a));
        itemNames = facade.listInventory().stream()
                .collect(Collectors.toMap(InventoryItemSummary::id, InventoryItemSummary::name, (a, b) -> a));
        List<VolunteerProfile> vs = facade.listVolunteers();
        volunteerNames = vs.stream().collect(Collectors.toMap(VolunteerProfile::getId, VolunteerProfile::getFullName, (a, b) -> a));

        String selectedMissionId = missions.getSelectionModel().getSelectedItem() == null
                ? null : missions.getSelectionModel().getSelectedItem().missionId();
        String selectedVolunteerId = volunteers.getValue() == null ? null : volunteers.getValue().getId();
        missions.setItems(FXCollections.observableArrayList(facade.listDeliveryMissions()));
        if (selectedMissionId != null) {
            missions.getItems().stream().filter(m -> m.missionId().equals(selectedMissionId)).findFirst()
                    .ifPresent(missions.getSelectionModel()::select);
        }
        log.setItems(FXCollections.observableArrayList(facade.getDispatchAuditLog().stream()
                .map(DispatchTabView::friendlyLog).toList()));
        if (!log.getItems().isEmpty()) {
            log.scrollTo(log.getItems().size() - 1);
        }
        volunteers.setItems(FXCollections.observableArrayList(vs));
        if (selectedVolunteerId != null) {
            vs.stream().filter(v -> v.getId().equals(selectedVolunteerId)).findFirst().ifPresent(volunteers::setValue);
        }
        showDetail(missions.getSelectionModel().getSelectedItem());
    }

    private static final java.util.regex.Pattern LOG_TIME =
            java.util.regex.Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T(\\d{2}:\\d{2})[^|]*\\|\\s*(.*)$");

    /** "2026-12-20T18:21:02.63 | Created mission MSN-001 ..." -> "18:21  ·  Created mission MSN-001 ..." */
    private static String friendlyLog(String line) {
        java.util.regex.Matcher m = LOG_TIME.matcher(line);
        return m.matches() ? m.group(1) + "   " + com.relief.ui.kit.Events.plain(m.group(2)) : line;
    }

    static String statusText(DeliveryStatus s) {
        return switch (s) {
            case PENDING_ASSIGNMENT -> "Needs volunteer";
            case ASSIGNED -> "Volunteer assigned";
            case PICKUP_SCHEDULED -> "Pickup booked";
            case IN_TRANSIT -> "On the way";
            case DELIVERED -> "Delivered";
            case CANCELLED -> "Cancelled";
            case FAILED_RETRYABLE -> "Problem";
        };
    }

    private static String statusTone(String s) {
        return switch (s) {
            case "Needs volunteer" -> "amber";
            case "Volunteer assigned", "Pickup booked" -> "blue";
            case "On the way" -> "violet";
            case "Delivered" -> "green";
            case "Problem" -> "red";
            default -> "slate";
        };
    }

    @FunctionalInterface
    private interface ReasonStep {
        DeliverySummary run(String missionId, String reason);
    }
}
