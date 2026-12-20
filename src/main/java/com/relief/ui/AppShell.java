package com.relief.ui;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.model.UserAccount;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Toasts;
import com.relief.ui.kit.Ui;
import com.relief.ui.tabs.AccountsTabView;
import com.relief.ui.tabs.AllocationTabView;
import com.relief.ui.tabs.DashboardView;
import com.relief.ui.tabs.DispatchTabView;
import com.relief.ui.tabs.InventoryTabView;
import com.relief.ui.tabs.ReportsTabView;
import com.relief.ui.tabs.RequestsTabView;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The window layout: a sidebar with the menu and the signed-in user, and the current page on the right.
 * Every page talks to the system only through {@link ReliefCoordinatorFacade}.
 */
public class AppShell extends StackPane {

    private final ReliefCoordinatorFacade facade;
    private final BorderPane frame = new BorderPane();
    private final StackPane content = new StackPane();
    private final ToggleGroup navGroup = new ToggleGroup();
    private final Map<String, ToggleButton> navButtons = new LinkedHashMap<>();
    private final Map<String, Node> pages = new LinkedHashMap<>();
    private final Label requestsCount = new Label();

    private final Label userName = new Label();
    private final Label userRole = new Label();
    private final Label avatarText = new Label();
    private final ComboBox<UserAccount> userPicker = new ComboBox<>();
    private boolean syncingUser;

    public AppShell(ReliefCoordinatorFacade facade) {
        this.facade = facade;

        AccountsTabView accounts = new AccountsTabView(facade);
        pages.put("dashboard", new DashboardView(facade, this::show));
        pages.put("inventory", new InventoryTabView(facade));
        pages.put("requests", new RequestsTabView(facade));
        pages.put("allocation", new AllocationTabView(facade));
        pages.put("dispatch", new DispatchTabView(facade));
        pages.put("activity", new ReportsTabView(facade));
        pages.put("people", accounts);

        frame.setLeft(buildSidebar());
        frame.setCenter(content);
        getChildren().add(frame);
        Toasts.install(this);

        refreshUser();
        refreshCounts();
        facade.getEventPublisher().subscribe(event -> Platform.runLater(() -> {
            refreshCounts();
            if (event.type() == ReliefEventType.ACCOUNT_UPDATED) {
                refreshUser();
            }
        }));
        show("dashboard");
    }

    /** Opens a page by its key (dashboard, inventory, requests, allocation, dispatch, activity, people). */
    public void show(String key) {
        Node page = pages.get(key);
        if (page == null) {
            return;
        }
        content.getChildren().setAll(page);
        ToggleButton btn = navButtons.get(key);
        if (btn != null && !btn.isSelected()) {
            btn.setSelected(true);
        }
    }

    // ------------------------------------------------------------------ sidebar

    private VBox buildSidebar() {
        StackPane mark = new StackPane(Ui.icon(Icons.HEART, 18, "brand-icon"));
        mark.getStyleClass().add("brand-mark");
        Label name = new Label("ReliefHub");
        name.getStyleClass().add("brand-name");
        Label tag = new Label("Community aid coordination");
        tag.getStyleClass().add("brand-tag");
        HBox brand = new HBox(mark, new VBox(1, name, tag));
        brand.getStyleClass().add("brand");

        VBox nav = new VBox(2,
                section("OVERVIEW"),
                navItem("dashboard", "Dashboard", Icons.HOME, null),
                section("OPERATIONS"),
                navItem("inventory", "Stock & kits", Icons.INVENTORY, null),
                navItem("requests", "Requests", Icons.REQUESTS, requestsCount),
                navItem("allocation", "Distribution", Icons.ALLOCATE, null),
                navItem("dispatch", "Deliveries", Icons.TRUCK, null),
                section("INSIGHTS"),
                navItem("activity", "Activity & alerts", Icons.BELL, null),
                section("ADMIN"),
                navItem("people", "People & partners", Icons.PEOPLE, null));

        Region grow = new Region();
        VBox.setVgrow(grow, Priority.ALWAYS);

        VBox sidebar = new VBox(brand, nav, grow, buildUserCard());
        sidebar.getStyleClass().add("sidebar");
        return sidebar;
    }

    private Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("nav-section");
        return l;
    }

    private ToggleButton navItem(String key, String text, String icon, Label count) {
        ToggleButton b = new ToggleButton(text);
        b.getStyleClass().add("nav-item");
        b.setToggleGroup(navGroup);
        b.setMaxWidth(Double.MAX_VALUE);
        if (count != null) {
            count.getStyleClass().add("nav-count");
            Label textLabel = new Label(text);
            textLabel.textFillProperty().bind(b.textFillProperty());
            textLabel.fontProperty().bind(b.fontProperty());
            HBox row = new HBox(12, Ui.icon(icon, 18, "nav-icon"), textLabel, Ui.spacer(), count);
            row.setAlignment(Pos.CENTER_LEFT);
            b.setText(null);
            b.setGraphic(row);
            row.prefWidthProperty().bind(b.widthProperty().subtract(26));
        } else {
            b.setGraphic(Ui.icon(icon, 18, "nav-icon"));
        }
        // Keep one item always selected.
        b.setOnAction(e -> {
            if (!b.isSelected()) {
                b.setSelected(true);
            }
            show(key);
        });
        navButtons.put(key, b);
        return b;
    }

    private VBox buildUserCard() {
        StackPane avatar = new StackPane(avatarText);
        avatar.getStyleClass().add("avatar");
        userName.getStyleClass().add("user-name");
        userRole.setStyle("-fx-font-size: 11.5px;");
        HBox who = new HBox(10, avatar, new VBox(1, userName, userRole));
        who.setAlignment(Pos.CENTER_LEFT);

        Label switchLabel = new Label("Switch user");
        switchLabel.setStyle("-fx-font-size: 11px;");
        userPicker.setMaxWidth(Double.MAX_VALUE);
        userPicker.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(UserAccount u, boolean empty) {
                super.updateItem(u, empty);
                setText(empty || u == null ? null : u.getFullName() + "  ·  " + Ui.humanize(u.getRole()));
            }
        });
        userPicker.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(UserAccount u, boolean empty) {
                super.updateItem(u, empty);
                setText(empty || u == null ? null : u.getFullName());
            }
        });
        userPicker.setOnAction(e -> {
            UserAccount picked = userPicker.getValue();
            if (syncingUser || picked == null || picked.equals(facade.getCurrentUser())) {
                return;
            }
            facade.switchUser(picked.getUsername());
            refreshUser();
            pages.values().stream()
                    .filter(p -> p instanceof AccountsTabView)
                    .forEach(p -> ((AccountsTabView) p).refresh());
            Toasts.info("Now working as " + picked.getFullName(),
                    Ui.humanize(picked.getRole()) + " — some actions may be limited for this role.");
        });

        Label demo = new Label("Demo data · not a live service");
        demo.getStyleClass().add("demo-chip");

        VBox card = new VBox(8, who, switchLabel, userPicker, demo);
        card.getStyleClass().add("user-card");
        return card;
    }

    private void refreshUser() {
        UserAccount current = facade.getCurrentUser();
        syncingUser = true;
        try {
            userPicker.getItems().setAll(facade.listAccounts());
            userPicker.setValue(current);
        } finally {
            syncingUser = false;
        }
        if (current != null) {
            userName.setText(current.getFullName());
            userRole.setText(Ui.humanize(current.getRole()));
            avatarText.setText(initials(current.getFullName()));
        }
    }

    private void refreshCounts() {
        long waiting = facade.listRequests().stream().filter(r -> r.status() == RequestStatus.SUBMITTED).count();
        requestsCount.setText(String.valueOf(waiting));
        requestsCount.setVisible(waiting > 0);
        requestsCount.setManaged(waiting > 0);
    }

    private static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "?";
        }
        String[] parts = fullName.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase();
    }

    /** Lets other code (and screenshots) jump to a page. */
    public Supplier<java.util.Set<String>> pageKeys() {
        return pages::keySet;
    }
}
