package com.relief.ui.tabs;

import com.relief.allocation.DefaultAllocationService;
import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.exceptions.OverAllocationException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.AllocationEntry;
import com.relief.shared.model.AllocationPlan;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Tab 4 UI — Owned exclusively by Member 4 (Allocation & Reservation Policies — Strategy & Memento).
 *
 * <ul>
 *   <li><b>Strategy demo:</b> one click dry-runs FIFO, Urgency-First and Fair-Share side by side; selecting a row
 *       shows exactly who would receive what. Nothing is reserved until a policy is committed.</li>
 *   <li><b>Memento demo:</b> every commit saves a checkpoint; "Rollback" restores the exact prior stock, and the
 *       checkpoint list shows what the Caretaker is holding.</li>
 * </ul>
 * All actions go through {@link ReliefCoordinatorFacade}, so the Protection Proxy still guards commit and rollback.
 */
public class AllocationTabView extends VBox {
    private static final String INK = "#0F172A";
    private static final String MUTED = "#475569";
    private static final String OK = "#047857";
    private static final String WARN = "#B45309";
    private static final String BAD = "#B91C1C";
    private static final String HIGHLIGHT_TEXT = "-fx-text-fill: " + BAD + "; -fx-font-weight: bold;";

    /** Events after which the approved demand, stock or checkpoint list on screen may be out of date. */
    private static final Set<ReliefEventType> LIVE_EVENTS = EnumSet.of(
            ReliefEventType.REQUEST_SUBMITTED, ReliefEventType.REQUEST_APPROVED, ReliefEventType.REQUEST_REJECTED,
            ReliefEventType.DONATION_RECORDED, ReliefEventType.STOCK_LOW, ReliefEventType.DISPATCH_UPDATED,
            ReliefEventType.ALLOCATION_COMMITTED, ReliefEventType.ALLOCATION_ROLLED_BACK);

    private record DemandRow(String itemOrKitId, int requestCount, int unitsRequested, int unitsAvailable) {
        boolean scarce() {
            return unitsRequested > unitsAvailable;
        }
    }

    private final ReliefCoordinatorFacade facade;

    private final Label checkpointLabel = new Label();
    private final ComboBox<String> strategyBox = new ComboBox<>();
    private final TableView<DemandRow> demandTable = new TableView<>();
    private final TableView<AllocationPlan> comparisonTable = new TableView<>();
    private final TableView<AllocationEntry> breakdownTable = new TableView<>();
    private final ListView<String> checkpointList = new ListView<>();
    private final Label breakdownTitle = styledLabel("Line items", "-fx-font-weight: bold; -fx-text-fill: " + INK + ";");
    private final Label insightLabel = styledLabel("", "-fx-text-fill: " + MUTED + ";");
    private final Label staleLabel = styledLabel(
            "Requests or stock changed since this comparison. Run the dry run again to refresh it.",
            "-fx-text-fill: " + WARN + "; -fx-font-weight: bold;");
    private final Label statusLabel = new Label();

    private Map<String, String> partnerNames = Map.of();
    private boolean syncingSelection;

    public AllocationTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;
        setSpacing(10);
        setPadding(new Insets(14));

        SplitPane workspace = buildWorkspace();
        VBox.setVgrow(workspace, Priority.ALWAYS);
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(Double.MAX_VALUE);
        statusLabel.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(buildHeader(), buildControlBar(), workspace, statusLabel);

        setStale(false);
        refreshLive();
        setStatus("Run the dry run to compare the three policies. Nothing is reserved until you commit.", MUTED);

        // Observer pattern in action: changes made in Tabs 1-5 refresh this tab without a manual click.
        facade.getEventPublisher().subscribe(this::onEvent);
    }

    // ------------------------------------------------------------------ layout

    private HBox buildHeader() {
        Label title = styledLabel("Allocation & reservation policies — Strategy and Memento",
                "-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + INK + ";");
        Label subtitle = styledLabel("Compare how each policy shares out scarce stock, commit one, "
                + "and roll it back if the plan turns out wrong.", "-fx-text-fill: " + MUTED + ";");
        VBox titles = new VBox(2, title, subtitle);

        checkpointLabel.setStyle("-fx-background-color: #E0F2FE; -fx-text-fill: #075985; -fx-font-weight: bold;"
                + " -fx-padding: 5 12 5 12; -fx-background-radius: 6;");
        checkpointLabel.setMinWidth(Region.USE_PREF_SIZE);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(12, titles, spacer, checkpointLabel);
        row.setAlignment(Pos.TOP_LEFT);
        return row;
    }

    private FlowPane buildControlBar() {
        Button compareBtn = new Button("Compare All 3 Policies (Dry Run)");
        compareBtn.setTooltip(new Tooltip("Runs FIFO, Urgency-First and Fair-Share on the approved requests. Reserves nothing."));
        compareBtn.setOnAction(e -> runGuarded("compare policies", this::runComparison));

        strategyBox.getItems().setAll(facade.getAllocationStrategies());
        if (!strategyBox.getItems().isEmpty()) {
            strategyBox.setValue(strategyBox.getItems().get(0));
        }
        strategyBox.setOnAction(e -> {
            if (!syncingSelection) {
                selectComparisonRow(strategyBox.getValue());
            }
        });

        Button commitBtn = new Button("Commit Selected Allocation");
        commitBtn.setStyle("-fx-background-color: #0F766E; -fx-text-fill: white; -fx-font-weight: bold;");
        commitBtn.setTooltip(new Tooltip("Reserves stock for the selected policy's plan and saves a Memento checkpoint."));
        commitBtn.setOnAction(e -> runGuarded("commit an allocation", this::commitSelected));

        Button rollbackBtn = new Button("Rollback Last Allocation (Memento)");
        rollbackBtn.setTooltip(new Tooltip("Restores the most recent checkpoint: stock, requests and unstarted missions."));
        rollbackBtn.setOnAction(e -> runGuarded("roll back the last allocation", this::rollbackLast));

        Label policyLabel = new Label("Policy:");
        for (Region r : new Region[]{compareBtn, policyLabel, strategyBox, commitBtn, rollbackBtn}) {
            r.setMinWidth(Region.USE_PREF_SIZE);
        }
        strategyBox.setPrefWidth(180);

        FlowPane bar = new FlowPane(10, 8, compareBtn, policyLabel, strategyBox, commitBtn, rollbackBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private SplitPane buildWorkspace() {
        // Approved demand vs. stock
        demandTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        demandTable.setPlaceholder(new Label("No approved requests right now."));
        demandTable.getColumns().add(textColumn("Item / kit", 118, DemandRow::itemOrKitId, s -> ""));
        demandTable.getColumns().add(numberColumn("Requests", 78, r -> r.requestCount(), String::valueOf, n -> false));
        demandTable.getColumns().add(numberColumn("Requested", 84, r -> r.unitsRequested(), String::valueOf, n -> false));
        demandTable.getColumns().add(numberColumn("In stock", 68, r -> r.unitsAvailable(), String::valueOf, n -> false));
        demandTable.getColumns().add(textColumn("Supply", 62, r -> r.scarce() ? "Scarce" : "Covered",
                s -> "Scarce".equals(s) ? "-fx-text-fill: " + WARN + "; -fx-font-weight: bold;" : "-fx-text-fill: " + OK + ";"));
        VBox demandPanel = panel("Approved demand vs. stock", demandTable);
        demandPanel.setPrefWidth(410);
        demandPanel.setMinWidth(410);

        // Strategy comparison
        comparisonTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        comparisonTable.setPlaceholder(new Label("Run the dry run to see FIFO, Urgency-First and Fair-Share side by side."));
        comparisonTable.getColumns().add(textColumn("Policy", 128, AllocationPlan::strategyName, s -> "-fx-font-weight: bold;"));
        comparisonTable.getColumns().add(numberColumn("Total requested", 118, AllocationPlan::totalRequested, String::valueOf, n -> false));
        comparisonTable.getColumns().add(numberColumn("Total allocated", 118, AllocationPlan::totalAllocated, String::valueOf, n -> false));
        comparisonTable.getColumns().add(numberColumn("Fulfillment %", 98, AllocationPlan::fulfillmentRatePercent,
                n -> String.format("%.1f%%", n.doubleValue()), n -> false));
        comparisonTable.getColumns().add(numberColumn("Fully satisfied", 104, AllocationPlan::fullySatisfiedRequests, String::valueOf, n -> false));
        comparisonTable.getColumns().add(numberColumn("Partially / unfulfilled", 152,
                AllocationPlan::partiallyOrUnfulfilledRequests, String::valueOf, n -> n.intValue() > 0));
        comparisonTable.getSelectionModel().selectedItemProperty().addListener((obs, old, plan) -> {
            if (plan != null) {
                showBreakdown(plan, "Line items — " + plan.strategyName() + " (dry run)");
                syncingSelection = true;
                try {
                    strategyBox.setValue(plan.strategyName());
                } finally {
                    syncingSelection = false;
                }
            }
        });
        for (Label wrapped : new Label[]{insightLabel, staleLabel}) {
            wrapped.setWrapText(true);
            wrapped.setMinHeight(Region.USE_PREF_SIZE);
        }
        VBox comparisonPanel = panel("Policy comparison (dry run)", comparisonTable, insightLabel, staleLabel);
        HBox topRow = new HBox(12, demandPanel, comparisonPanel);
        HBox.setHgrow(comparisonPanel, Priority.ALWAYS);

        // Line-item breakdown
        breakdownTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        breakdownTable.setPlaceholder(new Label("Select a policy above to see exactly who gets what."));
        breakdownTable.getColumns().add(textColumn("Request", 80, AllocationEntry::requestId, s -> ""));
        breakdownTable.getColumns().add(textColumn("Partner", 150,
                e -> partnerNames.getOrDefault(e.partnerId(), e.partnerId()), s -> ""));
        breakdownTable.getColumns().add(textColumn("Item / kit", 110, AllocationEntry::itemOrKitId, s -> ""));
        breakdownTable.getColumns().add(numberColumn("Requested", 75, AllocationEntry::requestedQuantity, String::valueOf, n -> false));
        breakdownTable.getColumns().add(numberColumn("Allocated", 75, AllocationEntry::allocatedQuantity, String::valueOf, n -> false));
        breakdownTable.getColumns().add(numberColumn("Shortfall", 75, AllocationEntry::shortfall, String::valueOf, n -> n.intValue() > 0));
        VBox breakdownPanel = panel(breakdownTitle, breakdownTable);

        // Memento checkpoints held by the Caretaker
        checkpointList.setPlaceholder(new Label("No checkpoints yet. Commit an allocation to save one."));
        checkpointList.setCellFactory(list -> new ListCell<String>() {
            {
                setWrapText(true);
                prefWidthProperty().bind(list.widthProperty().subtract(24));
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
            }
        });
        VBox checkpointPanel = panel("Checkpoints (newest first)", checkpointList);
        checkpointPanel.setPrefWidth(400);
        checkpointPanel.setMinWidth(260);
        HBox bottomRow = new HBox(12, breakdownPanel, checkpointPanel);
        HBox.setHgrow(breakdownPanel, Priority.ALWAYS);

        SplitPane split = new SplitPane(topRow, bottomRow);
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.5);
        return split;
    }

    private static VBox panel(String title, Node... content) {
        return panel(styledLabel(title, "-fx-font-weight: bold; -fx-text-fill: " + INK + ";"), content);
    }

    private static VBox panel(Label title, Node... content) {
        VBox box = new VBox(6);
        box.setPadding(new Insets(4, 0, 4, 0));
        box.getChildren().add(title);
        box.getChildren().addAll(content);
        for (Node node : content) {
            if (node instanceof TableView || node instanceof ListView) {
                VBox.setVgrow(node, Priority.ALWAYS);
            }
        }
        return box;
    }

    private static Label styledLabel(String text, String style) {
        Label label = new Label(text);
        label.setStyle(style);
        return label;
    }

    // ------------------------------------------------------------------ table helpers

    private static <S> TableColumn<S, String> textColumn(String title, double width,
                                                         Function<S, String> value, Function<String, String> styleFor) {
        TableColumn<S, String> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(cd -> new ReadOnlyStringWrapper(value.apply(cd.getValue())));
        col.setCellFactory(c -> new TableCell<S, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setStyle(empty || item == null ? "" : styleFor.apply(item));
            }
        });
        return col;
    }

    private static <S> TableColumn<S, Number> numberColumn(String title, double width, Function<S, Number> value,
                                                           Function<Number, String> format, Predicate<Number> highlight) {
        TableColumn<S, Number> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<Number>(value.apply(cd.getValue())));
        col.setCellFactory(c -> new TableCell<S, Number>() {
            @Override
            protected void updateItem(Number item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(format.apply(item));
                    setStyle("-fx-alignment: CENTER-RIGHT;" + (highlight.test(item) ? HIGHLIGHT_TEXT : ""));
                }
            }
        });
        return col;
    }

    // ------------------------------------------------------------------ actions

    private void runComparison() {
        runComparison(true);
    }

    /** @param announce false when a caller (rollback) wants to keep its own status message on screen */
    private void runComparison(boolean announce) {
        List<AllocationPlan> plans = facade.compareAllocationStrategies();
        comparisonTable.getItems().setAll(plans);
        setStale(false);
        boolean nothingToAllocate = plans.stream().allMatch(p -> p.totalRequested() == 0);
        if (nothingToAllocate) {
            insightLabel.setText("");
            breakdownTable.getItems().clear();
            breakdownTitle.setText("Line items");
            if (announce) {
                setStatus("There are no approved requests to allocate. Approve requests in tab 3 first.", WARN);
            }
            return;
        }
        insightLabel.setText(insightFor(plans));
        selectComparisonRow(strategyBox.getValue());
        if (announce) {
            setStatus("Dry run complete. No stock was reserved. Pick a policy and commit when you are happy with it.", OK);
        }
    }

    private void commitSelected() {
        String strategy = strategyBox.getValue();
        if (strategy == null) {
            setStatus("Choose a policy before committing.", WARN);
            return;
        }
        AllocationPlan plan = facade.commitAllocation(strategy);
        showBreakdown(plan, "Line items — " + plan.strategyName() + " (committed)");
        comparisonTable.getSelectionModel().clearSelection();
        if (plan.totalAllocated() == 0) {
            setStatus("Nothing was allocated: there are no approved requests, or no stock for them. No checkpoint was saved.", WARN);
        } else {
            setStatus("Committed " + plan.strategyName() + ": " + plan.totalAllocated() + " of " + plan.totalRequested()
                    + " units reserved, requests marked allocated, delivery missions created. Checkpoint saved.", OK);
        }
    }

    private void rollbackLast() {
        boolean rolledBack = facade.rollbackLastAllocation();
        if (!rolledBack) {
            setStatus("Nothing to roll back. Commit an allocation first.", WARN);
            return;
        }
        breakdownTable.getItems().clear();
        breakdownTitle.setText("Line items");
        setStatus("Rolled back the last allocation. Stock, requests and unstarted missions are back to how they were.", OK);
        // Queued after the event refreshes caused by the rollback, so the fresh comparison is not flagged as stale.
        Platform.runLater(() -> runGuarded("compare policies", () -> runComparison(false)));
    }

    /** One place for error handling so every button shows the same clear, non-technical alerts. */
    private void runGuarded(String action, Runnable work) {
        try {
            work.run();
        } catch (AccessDeniedException ex) {
            setStatus("Blocked by role permissions: " + ex.getMessage(), BAD);
            alert(Alert.AlertType.WARNING, "Action blocked",
                    "You are not allowed to " + action + ".",
                    ex.getMessage() + "\n\nSwitch to a user with the RUN_ALLOCATION permission (for example the "
                            + "coordinator) in the top bar and try again.");
        } catch (InvalidStateTransitionException ex) {
            setStatus("Can't " + action + " right now: " + ex.getMessage(), BAD);
            alert(Alert.AlertType.WARNING, "Not possible right now", "Can't " + action + " right now.", ex.getMessage());
        } catch (OverAllocationException ex) {
            setStatus("Not enough stock: " + ex.getMessage(), BAD);
            alert(Alert.AlertType.ERROR, "Not enough stock", "The allocation could not be reserved.",
                    ex.getMessage() + "\n\nNothing was reserved: the partial reservation was undone.");
        } catch (ValidationException | IllegalArgumentException ex) {
            setStatus(ex.getMessage(), BAD);
            alert(Alert.AlertType.WARNING, "Check your input", "Can't " + action + ".", ex.getMessage());
        } catch (RuntimeException ex) {
            setStatus("Unexpected error while trying to " + action + ": " + ex.getMessage(), BAD);
            alert(Alert.AlertType.ERROR, "Unexpected error", "Could not " + action + ".", String.valueOf(ex.getMessage()));
        }
    }

    // ------------------------------------------------------------------ live refresh (Observer)

    private void onEvent(ReliefEvent event) {
        if (LIVE_EVENTS.contains(event.type())) {
            Platform.runLater(() -> {
                refreshLive();
                setStale(!comparisonTable.getItems().isEmpty());
            });
        }
    }

    private void refreshLive() {
        partnerNames = facade.listPartners().stream()
                .collect(Collectors.toMap(PartnerOrganization::id, PartnerOrganization::name, (a, b) -> a));

        Map<String, int[]> demandByItem = new LinkedHashMap<>();   // item -> [requestCount, unitsRequested]
        for (RequestSummary request : facade.getRequestService().listApprovedRequests()) {
            int[] totals = demandByItem.computeIfAbsent(request.itemOrKitId(), k -> new int[2]);
            totals[0]++;
            totals[1] += request.requestedQuantity();
        }
        Map<String, Integer> stock = facade.getInventoryService().getAvailableStockMap();
        List<DemandRow> rows = new ArrayList<>();
        demandByItem.forEach((item, totals) ->
                rows.add(new DemandRow(item, totals[0], totals[1], stock.getOrDefault(item, 0))));
        demandTable.getItems().setAll(rows);

        checkpointLabel.setText("Saved Memento Checkpoints: " + facade.getSavedSnapshotCount());
        checkpointList.getItems().setAll(checkpointDescriptions());
        breakdownTable.refresh();
    }

    /** Shows what the Caretaker holds (via its summaries) when available, otherwise the committed plan history. */
    private List<String> checkpointDescriptions() {
        if (facade.getAllocationService() instanceof DefaultAllocationService service) {
            return service.getSnapshotSummaries();
        }
        List<String> lines = new ArrayList<>();
        List<AllocationPlan> history = facade.getAllocationService().getCommittedHistory();
        for (int i = 0; i < history.size(); i++) {
            AllocationPlan p = history.get(i);
            lines.add("Checkpoint " + (i + 1) + " | " + p.strategyName() + " | "
                    + p.totalAllocated() + "/" + p.totalRequested() + " units");
        }
        Collections.reverse(lines);
        return lines;
    }

    // ------------------------------------------------------------------ small view helpers

    private void showBreakdown(AllocationPlan plan, String title) {
        breakdownTitle.setText(title);
        breakdownTable.getItems().setAll(plan.entries());
    }

    private void selectComparisonRow(String strategyName) {
        if (strategyName == null) {
            return;
        }
        for (AllocationPlan plan : comparisonTable.getItems()) {
            if (plan.strategyName().equalsIgnoreCase(strategyName)) {
                comparisonTable.getSelectionModel().select(plan);
                return;
            }
        }
    }

    private void setStale(boolean stale) {
        staleLabel.setVisible(stale);
        staleLabel.setManaged(stale);
    }

    private void setStatus(String message, String colour) {
        statusLabel.setText(message);
        statusLabel.setStyle("-fx-text-fill: " + colour + "; -fx-font-weight: bold;");
    }

    /** Explains why the policies' totals can look identical even though they treat partners differently. */
    private static String insightFor(List<AllocationPlan> plans) {
        if (plans.size() < 2) {
            return "";
        }
        long distinctTotals = plans.stream().map(AllocationPlan::totalAllocated).distinct().count();
        long distinctOutcomes = plans.stream().map(AllocationTabView::allocationByRequest).distinct().count();
        if (distinctOutcomes == 1) {
            return "All policies give the same result here, because stock covers the demand or nothing competes for it.";
        }
        if (distinctTotals == 1) {
            return "Every policy shares out the same total units; they differ in which requests receive them. "
                    + "Select a row to see who gets what.";
        }
        return "Totals differ because kits and single items compete for the same underlying stock. "
                + "Select a row to see who gets what.";
    }

    private static Map<String, Integer> allocationByRequest(AllocationPlan plan) {
        return plan.entries().stream().collect(Collectors.toMap(
                AllocationEntry::requestId, AllocationEntry::allocatedQuantity, Integer::sum));
    }

    private static void alert(Alert.AlertType type, String title, String header, String body) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(body);
        alert.showAndWait();
    }
}
