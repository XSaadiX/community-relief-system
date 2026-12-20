package com.relief.ui.tabs;

import com.relief.allocation.DefaultAllocationService;
import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.exceptions.OverAllocationException;
import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Toasts;
import com.relief.ui.kit.Ui;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Distribution: when there isn't enough stock for every approved request, compare three fair ways
 * of sharing it out, confirm one, and undo it if needed (each confirmation saves a restore point).
 */
public class AllocationTabView extends VBox {

    /** Events after which the demand, stock or restore points on screen may be out of date. */
    private static final Set<ReliefEventType> LIVE_EVENTS = EnumSet.of(
            ReliefEventType.REQUEST_SUBMITTED, ReliefEventType.REQUEST_APPROVED, ReliefEventType.REQUEST_REJECTED,
            ReliefEventType.DONATION_RECORDED, ReliefEventType.STOCK_LOW, ReliefEventType.DISPATCH_UPDATED,
            ReliefEventType.ALLOCATION_COMMITTED, ReliefEventType.ALLOCATION_ROLLED_BACK, ReliefEventType.KIT_ASSEMBLED);

    private record DemandRow(String itemOrKitId, String name, int requestCount, int unitsRequested, int unitsAvailable) {
        boolean scarce() {
            return unitsRequested > unitsAvailable;
        }
    }

    private final ReliefCoordinatorFacade facade;

    private final Label restorePill = new Label();
    private final TableView<DemandRow> demandTable = new TableView<>();
    private final HBox optionCards = new HBox(14);
    private final ToggleGroup optionGroup = new ToggleGroup();
    private final TableView<AllocationEntry> breakdownTable = new TableView<>();
    private final VBox restorePoints = new VBox(8);
    private final Label breakdownTitle = new Label("Who gets what");
    private final Label breakdownSub = new Label("Pick an option above to see each request's share.");
    private final HBox insight = new HBox(10);
    private final Label insightText = new Label();
    private final HBox staleNote = callout("warn", Icons.WARNING,
            "Requests or stock changed since you compared. Compare again to see up-to-date options.");
    private final Button confirmBtn = Ui.button("Confirm this plan", "big", Icons.CHECK,
            () -> Ui.guard(this::commitSelected));

    private Map<String, String> partnerNames = Map.of();
    private Map<String, String> itemNames = Map.of();
    private List<AllocationPlan> plans = List.of();

    public AllocationTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;

        restorePill.getStyleClass().addAll("pill", "pill-slate");
        HBox header = Ui.pageHeader("Distribution",
                "Share stock between approved requests. Try each approach first — nothing is reserved until you confirm.",
                restorePill);

        VBox demand = demandCard();
        VBox options = optionsCard();
        VBox breakdown = breakdownCard();
        VBox undo = undoCard();
        undo.setMinWidth(320);
        undo.setMaxWidth(360);
        HBox.setHgrow(breakdown, Priority.ALWAYS);
        HBox bottom = new HBox(16, breakdown, undo);

        getChildren().add(Ui.page(header, demand, options, bottom));
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);

        setStale(false);
        refreshLive();
        renderOptions();
        facade.getEventPublisher().subscribe(this::onEvent);
    }

    // ------------------------------------------------------------------ cards

    private VBox demandCard() {
        demandTable.setPlaceholder(new Label("No approved requests right now. Approve some on the Requests page."));
        demandTable.getColumns().add(Ui.column("ITEM", 240, DemandRow::name));
        demandTable.getColumns().add(Ui.column("REQUESTS", 90, r -> String.valueOf(r.requestCount())));
        demandTable.getColumns().add(Ui.column("ASKED FOR", 100, r -> String.format("%,d", r.unitsRequested())));
        demandTable.getColumns().add(Ui.column("IN STOCK", 100, r -> String.format("%,d", r.unitsAvailable())));
        demandTable.getColumns().add(Ui.pillColumn("SUPPLY", 140,
                r -> r.scarce() ? "Short by " + (r.unitsRequested() - r.unitsAvailable()) : "Enough",
                s -> s.equals("Enough") ? "green" : "amber"));
        Ui.fit(demandTable, 0);
        demandTable.setFixedCellSize(42);
        return Ui.card("1 · What's needed", "Approved requests compared with what's on the shelves.", demandTable);
    }

    private VBox optionsCard() {
        Button compare = Ui.button("Compare options", "secondary", Icons.REFRESH, () -> Ui.guard(this::runComparison));
        insight.getChildren().addAll(Ui.icon(Icons.INFO, 16, "callout-icon"), insightText);
        insight.getStyleClass().addAll("callout", "callout-info");
        insightText.setWrapText(true);
        HBox.setHgrow(insightText, Priority.ALWAYS);
        insight.setVisible(false);
        insight.setManaged(false);

        HBox actions = new HBox(10, Ui.hint("Nothing is reserved until you confirm. You can undo afterwards."),
                Ui.spacer(), confirmBtn);
        actions.setAlignment(Pos.CENTER_LEFT);
        confirmBtn.setDisable(true);
        optionGroup.selectedToggleProperty().addListener((obs, old, now) -> {
            confirmBtn.setDisable(now == null);
            if (now != null) {
                AllocationPlan p = (AllocationPlan) now.getUserData();
                showBreakdown(p, "Who gets what · " + friendlyName(p.strategyName()), "Preview — not reserved yet.");
            }
        });

        VBox card = Ui.card(null, null);
        card.getChildren().addAll(
                Ui.cardHeader("2 · Choose how to share", "Three approaches to the same stock. Pick the one that fits.", compare),
                optionCards, insight, staleNote, actions);
        return card;
    }

    private VBox breakdownCard() {
        breakdownTable.setPlaceholder(new Label("Nothing to show yet."));
        breakdownTable.getColumns().add(Ui.column("REQUEST", 90, AllocationEntry::requestId));
        breakdownTable.getColumns().add(Ui.column("PARTNER", 200, e -> partnerNames.getOrDefault(e.partnerId(), e.partnerId())));
        breakdownTable.getColumns().add(Ui.column("ITEM", 190, e -> itemNames.getOrDefault(e.itemOrKitId(), e.itemOrKitId())));
        breakdownTable.getColumns().add(Ui.column("ASKED", 70, e -> String.valueOf(e.requestedQuantity())));
        breakdownTable.getColumns().add(Ui.column("GETS", 70, e -> String.valueOf(e.allocatedQuantity())));
        TableColumn<AllocationEntry, AllocationEntry> resultCol = new TableColumn<>("RESULT");
        resultCol.setPrefWidth(130);
        resultCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        resultCol.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(AllocationEntry e, boolean empty) {
                super.updateItem(e, empty);
                setText(null);
                if (empty || e == null) {
                    setGraphic(null);
                } else if (e.shortfall() <= 0) {
                    setGraphic(Ui.pill("Fully covered", "green"));
                } else if (e.allocatedQuantity() == 0) {
                    setGraphic(Ui.pill("Nothing left", "red"));
                } else {
                    setGraphic(Ui.pill(e.shortfall() + " short", "amber"));
                }
            }
        });
        breakdownTable.getColumns().add(resultCol);
        Ui.fit(breakdownTable, 1, 2);
        breakdownTable.setFixedCellSize(42);
        breakdownTable.setPrefHeight(300);

        breakdownTitle.getStyleClass().add("card-title");
        breakdownSub.getStyleClass().add("card-subtitle");
        VBox card = Ui.card(null, null);
        card.getChildren().addAll(new VBox(2, breakdownTitle, breakdownSub), breakdownTable);
        return card;
    }

    private VBox undoCard() {
        Button undo = Ui.button("Undo last distribution", "danger", Icons.UNDO, () -> Ui.guard(this::rollbackLast));
        undo.setMaxWidth(Double.MAX_VALUE);
        return Ui.card("Restore points", "Each confirmed plan saves one. Undo puts stock and requests back exactly as they were.",
                restorePoints, undo);
    }

    // ------------------------------------------------------------------ options

    private void renderOptions() {
        optionCards.getChildren().clear();
        optionGroup.getToggles().clear();
        if (plans.isEmpty() || plans.stream().allMatch(p -> p.totalRequested() == 0)) {
            for (String name : facade.getAllocationStrategies()) {
                optionCards.getChildren().add(optionCard(name, null));
            }
            return;
        }
        for (AllocationPlan p : plans) {
            optionCards.getChildren().add(optionCard(p.strategyName(), p));
        }
    }

    private ToggleButton optionCard(String strategy, AllocationPlan plan) {
        Label title = new Label(friendlyName(strategy));
        title.getStyleClass().add("option-title");
        Label desc = new Label(describe(strategy));
        desc.getStyleClass().add("feed-text");
        desc.setWrapText(true);
        VBox box = new VBox(6, title, desc);
        if (plan != null) {
            Label pct = new Label(String.format("%.0f%%", plan.fulfillmentRatePercent()));
            pct.getStyleClass().add("option-value");
            Label of = new Label("of what was asked for");
            of.getStyleClass().add("feed-time");
            HBox big = new HBox(8, pct, of);
            big.setAlignment(Pos.BASELINE_LEFT);
            HBox chips = new HBox(6,
                    Ui.pill(plan.fullySatisfiedRequests() + " fully covered", "green"),
                    Ui.pill(plan.partiallyOrUnfulfilledRequests() + " short", plan.partiallyOrUnfulfilledRequests() > 0 ? "amber" : "slate"));
            Label units = new Label(String.format("%,d of %,d units", plan.totalAllocated(), plan.totalRequested()));
            units.getStyleClass().add("feed-time");
            box.getChildren().addAll(big, units, chips);
        } else {
            Label wait = new Label("Press Compare options to see the result.");
            wait.getStyleClass().add("feed-time");
            box.getChildren().add(wait);
        }
        ToggleButton t = new ToggleButton();
        t.setGraphic(box);
        t.getStyleClass().add("option-card");
        t.setMaxWidth(Double.MAX_VALUE);
        t.setPrefWidth(280);
        double h = plan == null ? 132 : 196;
        t.setMinHeight(h);
        t.setPrefHeight(h);
        t.setMaxHeight(h);
        box.prefWidthProperty().bind(t.widthProperty().subtract(36));
        HBox.setHgrow(t, Priority.ALWAYS);
        t.setUserData(plan);
        t.setDisable(plan == null);
        t.setToggleGroup(optionGroup);
        return t;
    }

    static String friendlyName(String strategy) {
        if (strategy == null) {
            return "";
        }
        return switch (strategy.toUpperCase()) {
            case "FIFO" -> "First come, first served";
            case "URGENCY_FIRST" -> "Most urgent first";
            case "FAIR_SHARE" -> "Fair share for all";
            default -> Ui.humanize(strategy);
        };
    }

    private static String describe(String strategy) {
        return switch (strategy.toUpperCase()) {
            case "FIFO" -> "Requests are filled in the order they arrived.";
            case "URGENCY_FIRST" -> "Critical and high-urgency requests are filled before routine ones.";
            case "FAIR_SHARE" -> "When there isn't enough, everyone gets a proportional share.";
            default -> "";
        };
    }

    // ------------------------------------------------------------------ actions

    private void runComparison() {
        plans = facade.compareAllocationStrategies();
        setStale(false);
        renderOptions();
        breakdownTable.getItems().clear();
        if (plans.stream().allMatch(p -> p.totalRequested() == 0)) {
            insight.setVisible(false);
            insight.setManaged(false);
            breakdownTitle.setText("Who gets what");
            breakdownSub.setText("There are no approved requests to share out yet.");
            Toasts.info("Nothing to distribute", "Approve some requests on the Requests page first.");
            return;
        }
        insightText.setText(insightFor(plans));
        insight.setVisible(true);
        insight.setManaged(true);
        if (!optionGroup.getToggles().isEmpty()) {
            optionGroup.getToggles().get(0).setSelected(true);
        }
    }

    private void commitSelected() {
        if (optionGroup.getSelectedToggle() == null) {
            Toasts.warning("Pick an option", "Choose one of the three approaches first.");
            return;
        }
        AllocationPlan chosen = (AllocationPlan) optionGroup.getSelectedToggle().getUserData();
        try {
            AllocationPlan plan = facade.commitAllocation(chosen.strategyName());
            plans = List.of();
            renderOptions();
            insight.setVisible(false);
            insight.setManaged(false);
            showBreakdown(plan, "Who gets what · " + friendlyName(plan.strategyName()), "Confirmed. Delivery missions were created.");
            if (plan.totalAllocated() == 0) {
                Toasts.warning("Nothing was reserved", "There was no stock for these requests, so no restore point was saved.");
            } else {
                Toasts.success("Plan confirmed", plan.totalAllocated() + " of " + plan.totalRequested()
                        + " units reserved. Deliveries are ready on the Deliveries page.");
            }
        } catch (OverAllocationException ex) {
            Toasts.error("Not enough stock", ex.getMessage() + " Nothing was reserved.");
        }
    }

    private void rollbackLast() {
        if (!facade.rollbackLastAllocation()) {
            Toasts.info("Nothing to undo", "Confirm a plan first — each one saves a restore point.");
            return;
        }
        breakdownTable.getItems().clear();
        breakdownTitle.setText("Who gets what");
        breakdownSub.setText("The last plan was undone.");
        plans = List.of();
        renderOptions();
        insight.setVisible(false);
        insight.setManaged(false);
        Toasts.success("Distribution undone", "Stock, requests and unstarted deliveries are back to how they were.");
        Platform.runLater(() -> setStale(false));
    }

    // ------------------------------------------------------------------ live refresh

    private void onEvent(ReliefEvent event) {
        if (LIVE_EVENTS.contains(event.type())) {
            Platform.runLater(() -> {
                refreshLive();
                setStale(!plans.isEmpty());
            });
        }
    }

    private void refreshLive() {
        partnerNames = facade.listPartners().stream()
                .collect(Collectors.toMap(PartnerOrganization::id, PartnerOrganization::name, (a, b) -> a));
        itemNames = facade.listInventory().stream()
                .collect(Collectors.toMap(InventoryItemSummary::id, InventoryItemSummary::name, (a, b) -> a));

        Map<String, int[]> demandByItem = new LinkedHashMap<>();
        for (RequestSummary request : facade.getRequestService().listApprovedRequests()) {
            int[] totals = demandByItem.computeIfAbsent(request.itemOrKitId(), k -> new int[2]);
            totals[0]++;
            totals[1] += request.requestedQuantity();
        }
        Map<String, Integer> stock = facade.getInventoryService().getAvailableStockMap();
        List<DemandRow> rows = new ArrayList<>();
        demandByItem.forEach((item, totals) -> rows.add(new DemandRow(item, itemNames.getOrDefault(item, item),
                totals[0], totals[1], stock.getOrDefault(item, 0))));
        demandTable.getItems().setAll(rows);
        demandTable.setPrefHeight(Math.max(2, rows.size()) * 42 + 44);

        int saved = facade.getSavedSnapshotCount();
        restorePill.setText(saved + " restore point" + (saved == 1 ? "" : "s") + " saved");
        restorePoints.getChildren().clear();
        List<String> points = checkpointDescriptions();
        if (points.isEmpty()) {
            Label none = new Label("None yet.");
            none.getStyleClass().add("empty-state");
            restorePoints.getChildren().add(none);
        }
        for (String s : points) {
            restorePoints.getChildren().add(restoreRow(s));
        }
        breakdownTable.refresh();
    }

    private HBox restoreRow(String summary) {
        String[] parts = summary.split("\\s*\\|\\s*");
        Label title = new Label(parts.length > 1 ? friendlyName(parts[1]) : summary);
        title.getStyleClass().add("feed-title");
        Label sub = new Label(parts.length > 3 ? parts[2] + " · " + parts[3] : "");
        sub.getStyleClass().add("feed-text");
        sub.setWrapText(true);
        VBox text = new VBox(2, title, sub);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(10, new Ui.StackPaneBadge(Ui.icon(Icons.CLOCK, 14, "row-icon"), "slate"), text);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private List<String> checkpointDescriptions() {
        if (facade.getAllocationService() instanceof DefaultAllocationService service) {
            return service.getSnapshotSummaries();
        }
        List<String> lines = new ArrayList<>();
        List<AllocationPlan> history = facade.getAllocationService().getCommittedHistory();
        for (int i = 0; i < history.size(); i++) {
            AllocationPlan p = history.get(i);
            lines.add("#" + (i + 1) + " | " + p.strategyName() + " | " + p.totalAllocated() + " units | saved");
        }
        Collections.reverse(lines);
        return lines;
    }

    // ------------------------------------------------------------------ helpers

    private void showBreakdown(AllocationPlan plan, String title, String sub) {
        breakdownTitle.setText(title);
        breakdownSub.setText(sub);
        breakdownTable.getItems().setAll(plan.entries());
    }

    private void setStale(boolean stale) {
        staleNote.setVisible(stale);
        staleNote.setManaged(stale);
    }

    private static HBox callout(String kind, String icon, String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        HBox.setHgrow(l, Priority.ALWAYS);
        HBox box = new HBox(10, Ui.icon(icon, 16, "callout-icon"), l);
        box.getStyleClass().addAll("callout", "callout-" + kind);
        return box;
    }

    /** Explains why the options can look the same even though they treat partners differently. */
    private static String insightFor(List<AllocationPlan> plans) {
        if (plans.size() < 2) {
            return "";
        }
        long distinctTotals = plans.stream().map(AllocationPlan::totalAllocated).distinct().count();
        long distinctOutcomes = plans.stream().map(AllocationTabView::allocationByRequest).distinct().count();
        if (distinctOutcomes == 1) {
            return "All three give the same result here — there's enough stock, or nothing competes for it.";
        }
        if (distinctTotals == 1) {
            return "Every option hands out the same number of units; they differ in who receives them. "
                    + "Click an option to see who gets what.";
        }
        return "Totals differ because kits and single items draw on the same shelves. Click an option to see who gets what.";
    }

    private static Map<String, Integer> allocationByRequest(AllocationPlan plan) {
        return plan.entries().stream().collect(Collectors.toMap(
                AllocationEntry::requestId, AllocationEntry::allocatedQuantity, Integer::sum));
    }
}
