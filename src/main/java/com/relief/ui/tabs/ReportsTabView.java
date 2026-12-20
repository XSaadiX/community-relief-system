package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.notifications.DefaultNotificationReportService;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.ShortageSeverity;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.ShortageIncident;
import com.relief.ui.kit.Events;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Toasts;
import com.relief.ui.kit.Ui;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Activity & alerts: a live feed of everything that happens, low-stock alerts, what partners have been told,
 * shortage escalation up the chain of responsibility, and shareable text reports.
 */
public class ReportsTabView extends VBox {
    private static final String[] TIERS = {"WarehouseSupervisor", "RegionalCoordinator", "NetworkDirector"};
    private static final String[] TIER_NAMES = {"Warehouse supervisor", "Regional coordinator", "Network director"};
    private static final String[] TIER_SCOPE = {"Low", "Medium & high", "Critical"};

    private final ReliefCoordinatorFacade facade;
    private final DefaultNotificationReportService notificationService;

    private final VBox feed = new VBox();
    private final ToggleGroup feedFilter = new ToggleGroup();
    private final VBox alerts = new VBox();
    private final Label alertCount = new Label();
    private final VBox partnerUpdates = new VBox();
    private final TextArea reportArea = new TextArea();
    private final ToggleGroup reportGroup = new ToggleGroup();
    private final VBox escalationResult = new VBox(12);

    public ReportsTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;
        this.notificationService = (DefaultNotificationReportService) facade.getNotificationReportService();

        HBox header = Ui.pageHeader("Activity & alerts",
                "Everything that happens, as it happens — plus alerts, partner updates and reports you can share.");

        VBox feedCard = feedCard();
        HBox.setHgrow(feedCard, Priority.ALWAYS);
        VBox side = new VBox(16, alertsCard(), partnersCard());
        side.setMinWidth(340);
        side.setMaxWidth(380);
        HBox top = new HBox(16, feedCard, side);

        getChildren().add(Ui.page(header, top, escalationCard(), reportsCard()));
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);

        refresh();
        // Internal observers receive each event before this screen does.
        facade.getEventPublisher().subscribe(event -> Platform.runLater(() -> {
            refresh();
            if (event.type() == ReliefEventType.STOCK_LOW) {
                Toasts.warning("Low stock", event.message());
            }
        }));
    }

    // ------------------------------------------------------------------ live feed

    private VBox feedCard() {
        HBox chips = new HBox(6);
        for (String f : new String[]{"All", "Stock", "Requests", "Deliveries", "Access"}) {
            ToggleButton t = new ToggleButton(f);
            t.getStyleClass().add("filter-chip");
            t.setUserData(f);
            t.setToggleGroup(feedFilter);
            chips.getChildren().add(t);
        }
        feedFilter.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null) {
                old.setSelected(true);
            } else {
                refreshFeed();
            }
        });
        feedFilter.getToggles().get(0).setSelected(true);

        ScrollPane scroll = new ScrollPane(feed);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("page-scroll");
        scroll.setPrefHeight(460);
        VBox card = Ui.card(null, null);
        card.getChildren().addAll(Ui.cardHeader("Live activity", "Newest first. Updates by itself — no need to refresh."), chips, scroll);
        return card;
    }

    private Predicate<ReliefEvent> feedPredicate() {
        String f = feedFilter.getSelectedToggle() == null ? "All" : (String) feedFilter.getSelectedToggle().getUserData();
        return switch (f) {
            case "Stock" -> e -> e.type() == ReliefEventType.DONATION_RECORDED || e.type() == ReliefEventType.KIT_ASSEMBLED
                    || e.type() == ReliefEventType.STOCK_LOW || e.type().name().contains("SHORTAGE");
            case "Requests" -> e -> e.type().name().startsWith("REQUEST") || e.type().name().startsWith("ALLOCATION");
            case "Deliveries" -> e -> e.type() == ReliefEventType.DISPATCH_UPDATED;
            case "Access" -> e -> e.type() == ReliefEventType.ACCOUNT_UPDATED;
            default -> e -> true;
        };
    }

    private void refreshFeed() {
        feed.getChildren().clear();
        List<ReliefEvent> events = facade.getEventHistory();
        Predicate<ReliefEvent> keep = feedPredicate();
        int shown = 0;
        for (int i = events.size() - 1; i >= 0 && shown < 60; i--) {
            if (keep.test(events.get(i))) {
                feed.getChildren().add(Events.feedRow(events.get(i)));
                shown++;
            }
        }
        if (shown == 0) {
            feed.getChildren().add(empty("Nothing here yet."));
        }
    }

    // ------------------------------------------------------------------ alerts & partners

    private VBox alertsCard() {
        alertCount.getStyleClass().addAll("pill", "pill-amber");
        VBox card = Ui.card(null, null);
        card.getChildren().addAll(Ui.cardHeader("Low-stock alerts", "Raised automatically when stock runs low.", alertCount), alerts);
        return card;
    }

    private VBox partnersCard() {
        ScrollPane scroll = new ScrollPane(partnerUpdates);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("page-scroll");
        scroll.setPrefHeight(230);
        return Ui.card("Partner updates", "What each partner organisation has been told about their requests.", scroll);
    }

    private void refreshSide() {
        List<ReliefEvent> shortage = notificationService.getShortageEvents();
        alertCount.setText(String.valueOf(shortage.size()));
        alertCount.getStyleClass().removeAll("pill-amber", "pill-green");
        alertCount.getStyleClass().add(shortage.isEmpty() ? "pill-green" : "pill-amber");
        alerts.getChildren().clear();
        if (shortage.isEmpty()) {
            alerts.getChildren().add(empty("All good — nothing is running low."));
        }
        for (int i = shortage.size() - 1, n = 0; i >= 0 && n < 4; i--, n++) {
            alerts.getChildren().add(Events.feedRow(shortage.get(i)));
        }

        partnerUpdates.getChildren().clear();
        List<String> notes = facade.getPartnerNotifications();
        if (notes.isEmpty()) {
            partnerUpdates.getChildren().add(empty("No partner updates yet."));
        }
        for (int i = notes.size() - 1, n = 0; i >= 0 && n < 25; i--, n++) {
            partnerUpdates.getChildren().add(partnerRow(notes.get(i)));
        }
    }

    private static HBox partnerRow(String note) {
        // Format: "[PART-01] REQUEST_APPROVED: message"
        String partner = "";
        String type = "";
        String message = note;
        int close = note.indexOf(']');
        int colon = note.indexOf(':', Math.max(close, 0));
        if (note.startsWith("[") && close > 0 && colon > close) {
            partner = note.substring(1, close);
            type = note.substring(close + 1, colon).trim();
            message = note.substring(colon + 1).trim();
        }
        Label who = new Label(partner);
        who.getStyleClass().add("feed-title");
        Label what = new Label(Events.plain(message));
        what.getStyleClass().add("feed-text");
        what.setWrapText(true);
        HBox top = new HBox(8, who, Ui.spacer(), Ui.pill(Ui.humanize(type), type.contains("REJECT") ? "red"
                : type.contains("APPROV") || type.contains("ALLOC") ? "green" : "blue"));
        top.setAlignment(Pos.CENTER_LEFT);
        HBox row = new HBox(new VBox(3, top, what));
        HBox.setHgrow(row.getChildren().get(0), Priority.ALWAYS);
        row.getStyleClass().add("feed-item");
        return row;
    }

    // ------------------------------------------------------------------ escalation

    private VBox escalationCard() {
        TextField incidentIdField = new TextField();
        incidentIdField.setPromptText("e.g. INC-001");
        ComboBox<InventoryItemSummary> itemBox = new ComboBox<>();
        itemBox.setPromptText("Choose the item that's short");
        itemBox.setConverter(new StringConverter<>() {
            @Override public String toString(InventoryItemSummary s) {
                return s == null ? "" : s.name();
            }
            @Override public InventoryItemSummary fromString(String s) {
                return null;
            }
        });
        itemBox.setOnShowing(e -> itemBox.getItems().setAll(facade.listInventory()));
        itemBox.getItems().setAll(facade.listInventory());
        TextField deficitField = new TextField();
        deficitField.setPromptText("e.g. 50");
        ComboBox<ShortageSeverity> severityBox = new ComboBox<>();
        severityBox.getItems().addAll(ShortageSeverity.values());
        severityBox.setValue(ShortageSeverity.LOW);
        severityBox.setConverter(new StringConverter<>() {
            @Override public String toString(ShortageSeverity s) {
                return s == null ? "" : Ui.humanize(s);
            }
            @Override public ShortageSeverity fromString(String s) {
                return null;
            }
        });

        Button escalate = Ui.button("Escalate", null, Icons.ARROW, () -> Ui.guard(() -> {
            String id = incidentIdField.getText().trim();
            InventoryItemSummary item = itemBox.getValue();
            if (id.isEmpty()) throw new ValidationException("Give the incident an ID, for example INC-001.");
            if (item == null) throw new ValidationException("Choose the item that's short.");
            int deficit = Integer.parseInt(deficitField.getText().trim());
            if (deficit <= 0) throw new ValidationException("The missing quantity must be more than zero.");
            ShortageIncident result = facade.escalateShortage(
                    new ShortageIncident(id, item.id(), item.name(), deficit, severityBox.getValue()));
            showEscalation(result);
            incidentIdField.clear();
            deficitField.clear();
            Toasts.success("Escalated", "Handled by " + tierName(result.getHandledBy()) + ".");
        }));

        HBox form = Ui.fieldRow(Ui.field("Incident ID", incidentIdField), Ui.field("Item", itemBox),
                Ui.field("Missing quantity", deficitField), Ui.field("How serious?", severityBox));
        HBox actions = new HBox(Ui.spacer(), escalate);
        showEscalation(null);
        return Ui.card("Escalate a shortage",
                "Report a shortage and it's passed up the line until someone with the right authority takes it.",
                form, actions, escalationResult);
    }

    private void showEscalation(ShortageIncident result) {
        escalationResult.getChildren().clear();
        HBox chain = new HBox(8);
        chain.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < TIERS.length; i++) {
            if (i > 0) {
                chain.getChildren().add(Ui.icon(Icons.ARROW, 14, "chain-arrow"));
            }
            String state = "";
            if (result != null) {
                final String tier = TIERS[i];
                boolean handled = tier.equals(result.getHandledBy());
                boolean passed = result.getEscalationTrail().stream().anyMatch(t -> t.startsWith(tier + " escalated"));
                state = handled ? "handled" : passed ? "passed" : "";
            }
            chain.getChildren().add(tierBox(i, state));
        }
        escalationResult.getChildren().add(chain);
        if (result != null) {
            VBox trail = new VBox(4);
            for (String entry : result.getEscalationTrail()) {
                Label l = new Label("• " + friendlyTrail(entry));
                l.getStyleClass().add("feed-text");
                l.setWrapText(true);
                trail.getChildren().add(l);
            }
            Label head = new Label(result.getIncidentId() + " · " + result.getItemName() + " · " + Ui.humanize(result.getSeverity()));
            head.getStyleClass().add("feed-title");
            VBox box = new VBox(6, head, trail);
            box.getStyleClass().add("result-box");
            escalationResult.getChildren().add(box);
        }
    }

    private static VBox tierBox(int i, String state) {
        Label name = new Label(TIER_NAMES[i]);
        name.getStyleClass().add("feed-title");
        Label scope = new Label("Handles: " + TIER_SCOPE[i]);
        scope.getStyleClass().add("feed-time");
        VBox box = new VBox(4, name, scope);
        if (state.equals("handled")) {
            box.getChildren().add(Ui.pill("Handled it", "green"));
        } else if (state.equals("passed")) {
            box.getChildren().add(Ui.pill("Passed it on", "slate"));
        }
        box.getStyleClass().add("tier");
        if (!state.isEmpty()) {
            box.getStyleClass().add("tier-" + state);
        }
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setPrefWidth(10);
        box.setMinHeight(Region.USE_PREF_SIZE);
        return box;
    }

    private static String tierName(String handler) {
        for (int i = 0; i < TIERS.length; i++) {
            if (TIERS[i].equals(handler)) {
                return TIER_NAMES[i].toLowerCase();
            }
        }
        return handler == null ? "nobody" : handler;
    }

    private static String friendlyTrail(String entry) {
        String s = entry;
        for (int i = 0; i < TIERS.length; i++) {
            s = s.replace(TIERS[i], TIER_NAMES[i]);
        }
        return s.replace("RESOLVED by", "Resolved by");
    }

    // ------------------------------------------------------------------ reports

    private VBox reportsCard() {
        HBox chips = new HBox(6);
        addReport(chips, "Stock", facade::getInventoryReport);
        addReport(chips, "Pending needs", facade::getPendingNeedsReport);
        addReport(chips, "Delivery outcomes", facade::getDeliveryOutcomesReport);
        reportGroup.getToggles().get(0).setSelected(true);
        reloadReport();

        reportArea.setEditable(false);
        reportArea.setWrapText(false);
        reportArea.setPrefRowCount(14);
        reportArea.getStyleClass().add("mono");

        Button copy = Ui.button("Copy", "secondary", () -> {
            ClipboardContent c = new ClipboardContent();
            c.putString(reportArea.getText());
            Clipboard.getSystemClipboard().setContent(c);
            Toasts.success("Copied", "The report is on your clipboard, ready to paste into an email.");
        });
        Button reload = Ui.button("Refresh", "secondary", Icons.REFRESH, this::reloadReport);
        HBox bar = new HBox(8, chips, Ui.spacer(), reload, copy);
        bar.setAlignment(Pos.CENTER_LEFT);
        return Ui.card("Reports", "Plain-text summaries you can copy into an email or a message.", bar, reportArea);
    }

    private void addReport(HBox chips, String name, Supplier<String> source) {
        ToggleButton t = new ToggleButton(name);
        t.getStyleClass().add("filter-chip");
        t.setToggleGroup(reportGroup);
        t.setUserData(source);
        t.setOnAction(e -> {
            if (!t.isSelected()) {
                t.setSelected(true);
            }
            showReport(source);
        });
        chips.getChildren().add(t);
    }

    private void showReport(Supplier<String> source) {
        try {
            reportArea.setText(source.get());
        } catch (RuntimeException ex) {
            reportArea.setText("This report isn't available for the current user.\n\n" + Ui.friendly(ex));
        }
    }

    // ------------------------------------------------------------------ helpers

    private void refresh() {
        // Reports are protected actions, so they load only when asked for (not on every event).
        refreshFeed();
        refreshSide();
    }

    @SuppressWarnings("unchecked")
    private void reloadReport() {
        if (reportGroup.getSelectedToggle() != null) {
            showReport((Supplier<String>) reportGroup.getSelectedToggle().getUserData());
        }
    }

    private static Label empty(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("empty-state");
        l.setWrapText(true);
        return l;
    }
}
