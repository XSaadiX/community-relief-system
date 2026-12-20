package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.DeliveryStatus;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.model.DeliverySummary;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestSummary;
import com.relief.shared.model.UserAccount;
import com.relief.ui.kit.Events;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Ui;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Home page: the numbers that matter today, stock levels, recent activity and shortcuts. */
public class DashboardView extends VBox {
    private static final int LOW = 30;
    private static final int CRITICAL = 15;

    private final ReliefCoordinatorFacade facade;
    private final Consumer<String> navigate;

    private final Label greeting = new Label();
    private final Label stockValue = new Label();
    private final Label stockHint = new Label();
    private final Label requestsValue = new Label();
    private final Label requestsHint = new Label();
    private final Label deliveriesValue = new Label();
    private final Label deliveriesHint = new Label();
    private final Label alertsValue = new Label();
    private final Label alertsHint = new Label();
    private final VBox stockBars = new VBox(12);
    private final VBox feed = new VBox();

    public DashboardView(ReliefCoordinatorFacade facade, Consumer<String> navigate) {
        this.facade = facade;
        this.navigate = navigate;

        HBox header = Ui.pageHeader("Dashboard", "What's happening across the warehouse, requests and deliveries today.",
                Ui.button("Record donation", "secondary", Icons.PLUS, () -> navigate.accept("inventory")),
                Ui.button("New request", null, Icons.PLUS, () -> navigate.accept("requests")));
        greeting.getStyleClass().add("page-title");
        ((VBox) header.getChildren().get(0)).getChildren().set(0, greeting);

        HBox tiles = new HBox(16,
                Ui.statTile("Units in stock", stockValue, stockHint, "teal", Icons.INVENTORY),
                Ui.statTile("Waiting for review", requestsValue, requestsHint, "blue", Icons.REQUESTS),
                Ui.statTile("Active deliveries", deliveriesValue, deliveriesHint, "violet", Icons.TRUCK),
                Ui.statTile("Needs attention", alertsValue, alertsHint, "amber", Icons.WARNING));

        VBox stockCard = Ui.card(null, null);
        stockCard.getChildren().addAll(
                Ui.cardHeader("Stock levels", "Units on the shelves for each item",
                        Ui.button("Open stock", "ghost", Icons.ARROW, () -> navigate.accept("inventory"))),
                stockBars);

        VBox activityCard = Ui.card(null, null);
        activityCard.getChildren().addAll(
                Ui.cardHeader("Recent activity", "Live updates from every part of the system",
                        Ui.button("See all", "ghost", Icons.ARROW, () -> navigate.accept("activity"))),
                feed);

        HBox middle = Ui.columns(16, stockCard, activityCard);

        VBox quick = Ui.card("Quick actions", "The usual flow, from donation to doorstep",
                quickActions());

        getChildren().add(Ui.page(header, tiles, middle, quick));
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);

        refresh();
        facade.getEventPublisher().subscribe(e -> Platform.runLater(this::refresh));
    }

    private GridPane quickActions() {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        String[][] items = {
                {"1", "Receive donations", "Log what arrives and pack aid kits", "inventory", Icons.INVENTORY, "teal"},
                {"2", "Review requests", "Approve or reject partner requests", "requests", Icons.REQUESTS, "blue"},
                {"3", "Plan distribution", "Compare fair ways to share stock", "allocation", Icons.ALLOCATE, "orange"},
                {"4", "Send deliveries", "Assign volunteers and track drop-offs", "dispatch", Icons.TRUCK, "violet"},
        };
        for (int i = 0; i < items.length; i++) {
            String[] it = items[i];
            Label title = new Label(it[1]);
            title.getStyleClass().add("feed-title");
            Label sub = new Label(it[2]);
            sub.getStyleClass().add("feed-text");
            sub.setWrapText(true);
            VBox text = new VBox(2, title, sub);
            HBox row = new HBox(12, new Ui.StackPaneBadge(Ui.icon(it[4], 16, "q-icon"), it[5]), text);
            row.setAlignment(Pos.CENTER_LEFT);
            Button b = new Button();
            b.setGraphic(row);
            b.getStyleClass().add("tile-button");
            b.setMaxWidth(Double.MAX_VALUE);
            String key = it[3];
            b.setOnAction(e -> navigate.accept(key));
            GridPane.setHgrow(b, Priority.ALWAYS);
            grid.add(b, i, 0);
        }
        return grid;
    }

    private void refresh() {
        UserAccount user = facade.getCurrentUser();
        String first = user == null ? "" : user.getFullName().split("\\s+")[0];
        greeting.setText(first.isEmpty() ? "Welcome back" : "Welcome back, " + first);

        List<InventoryItemSummary> inventory = facade.listInventory();
        List<InventoryItemSummary> items = inventory.stream().filter(i -> !i.isKit()).toList();
        int units = items.stream().mapToInt(InventoryItemSummary::availableQuantity).sum();
        long kits = inventory.stream().filter(InventoryItemSummary::isKit).count();
        stockValue.setText(String.format("%,d", units));
        stockHint.setText(items.size() + " items · " + kits + " kit type" + (kits == 1 ? "" : "s"));

        List<RequestSummary> requests = facade.listRequests();
        long waiting = requests.stream().filter(r -> r.status() == RequestStatus.SUBMITTED).count();
        long ready = requests.stream().filter(r -> r.status() == RequestStatus.APPROVED).count();
        requestsValue.setText(String.valueOf(waiting));
        requestsHint.setText(ready + " approved and ready to distribute");

        List<DeliverySummary> missions = facade.listDeliveryMissions();
        long active = missions.stream().filter(m -> m.status() != DeliveryStatus.DELIVERED
                && m.status() != DeliveryStatus.CANCELLED).count();
        long done = missions.stream().filter(m -> m.status() == DeliveryStatus.DELIVERED).count();
        deliveriesValue.setText(String.valueOf(active));
        deliveriesHint.setText(done + " delivered so far");

        LocalDate today = LocalDate.now();
        long low = items.stream().filter(i -> i.availableQuantity() < LOW).count();
        long expiring = items.stream().filter(i -> i.earliestExpirationDate() != null
                && !i.earliestExpirationDate().isAfter(today.plusDays(30))).count();
        alertsValue.setText(String.valueOf(low + expiring));
        alertsHint.setText(low + " running low · " + expiring + " expiring soon");

        int max = Math.max(1, items.stream().mapToInt(InventoryItemSummary::availableQuantity).max().orElse(1));
        stockBars.getChildren().clear();
        items.stream().sorted(Comparator.comparingInt(InventoryItemSummary::availableQuantity))
                .forEach(i -> stockBars.getChildren().add(bar(i, max)));
        if (items.isEmpty()) {
            stockBars.getChildren().add(empty("No stock yet. Record a donation to get started."));
        }

        feed.getChildren().clear();
        List<ReliefEvent> events = facade.getEventHistory();
        for (int i = events.size() - 1, shown = 0; i >= 0 && shown < 7; i--, shown++) {
            feed.getChildren().add(Events.feedRow(events.get(i)));
        }
        if (events.isEmpty()) {
            feed.getChildren().add(empty("Nothing yet. Activity appears here as people use the system."));
        }
    }

    private VBox bar(InventoryItemSummary item, int max) {
        Label name = new Label(item.name());
        name.getStyleClass().add("bar-name");
        Label value = new Label(String.format("%,d", item.availableQuantity()));
        value.getStyleClass().add("bar-value");
        HBox top = new HBox(8, name, Ui.spacer(), value);
        if (item.availableQuantity() < CRITICAL) {
            top.getChildren().add(1, Ui.pill("Critical", "red"));
        } else if (item.availableQuantity() < LOW) {
            top.getChildren().add(1, Ui.pill("Low", "amber"));
        }
        top.setAlignment(Pos.CENTER_LEFT);

        Region track = new Region();
        track.getStyleClass().add("bar-track");
        track.setMaxWidth(Double.MAX_VALUE);
        Region fill = new Region();
        fill.getStyleClass().add("bar-fill");
        if (item.availableQuantity() < CRITICAL) {
            fill.getStyleClass().add("critical");
        } else if (item.availableQuantity() < LOW) {
            fill.getStyleClass().add("low");
        }
        double ratio = Math.max(0.02, item.availableQuantity() / (double) max);
        fill.maxWidthProperty().bind(track.widthProperty().multiply(ratio));
        StackPane barPane = new StackPane(track, fill);
        StackPane.setAlignment(fill, Pos.CENTER_LEFT);
        return new VBox(6, top, barPane);
    }

    private static Label empty(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("empty-state");
        l.setWrapText(true);
        return l;
    }
}
