package com.relief;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.UserAccount;
import com.relief.ui.tabs.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.net.URL;

/**
 * Main JavaFX Application Shell (Owned by Member 1).
 * Hosts the fictional-data disclaimer banner, active role switcher, and 6 isolated module tabs.
 */
public class MainApp extends Application {
    private final ReliefCoordinatorFacade facade = new ReliefCoordinatorFacade();

    public static void launchApp(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        BorderPane root = new BorderPane();

        // Top section: fictional prototype disclaimer + role switcher bar
        VBox topContainer = new VBox();
        Label disclaimer = new Label(
                "SIMULATED PROTOTYPE — FICTIONAL DATA ONLY. Not a live emergency-response service.");
        disclaimer.setMaxWidth(Double.MAX_VALUE);
        disclaimer.setAlignment(Pos.CENTER);
        disclaimer.setPadding(new Insets(6));
        disclaimer.setStyle("-fx-background-color: #FEF3C7; -fx-text-fill: #92400E; -fx-font-weight: bold;");

        HBox headerBar = new HBox(12);
        headerBar.setAlignment(Pos.CENTER_LEFT);
        headerBar.setPadding(new Insets(10, 14, 10, 14));
        headerBar.setStyle("-fx-background-color: #0F172A;");

        Label title = new Label("Community Relief Inventory & Volunteer Coordination System");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 15px; -fx-font-weight: bold;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label roleLabel = new Label("Active User:");
        roleLabel.setStyle("-fx-text-fill: #CBD5E1;");

        ComboBox<UserAccount> userSelector = new ComboBox<>();
        userSelector.getItems().addAll(facade.listAccounts());
        userSelector.setValue(facade.getCurrentUser());

        Label statusBadge = new Label("Role: " + facade.getCurrentUser().getRole());
        statusBadge.setStyle("-fx-background-color: #1E293B; -fx-text-fill: #38BDF8; -fx-padding: 4 10 4 10; -fx-background-radius: 6;");

        AccountsTabView accountsTab = new AccountsTabView(facade);

        userSelector.setOnAction(e -> {
            UserAccount selected = userSelector.getValue();
            if (selected != null && !selected.equals(facade.getCurrentUser())) {
                facade.switchUser(selected.getUsername());
                statusBadge.setText("Role: " + selected.getRole());
                accountsTab.refresh();
            }
        });

        // Subscribe to ACCOUNT_UPDATED so newly registered accounts appear immediately in the top-bar switcher
        facade.getEventPublisher().subscribe(event -> {
            if (event.type() == ReliefEventType.ACCOUNT_UPDATED) {
                Platform.runLater(() -> {
                    UserAccount active = facade.getCurrentUser();
                    userSelector.getItems().setAll(facade.listAccounts());
                    if (active != null) {
                        userSelector.setValue(active);
                        statusBadge.setText("Role: " + active.getRole());
                    }
                });
            }
        });

        headerBar.getChildren().addAll(title, spacer, roleLabel, userSelector, statusBadge);
        topContainer.getChildren().addAll(disclaimer, headerBar);
        root.setTop(topContainer);

        // Center: 6 isolated tabs (1 per team member — zero merge conflicts!)
        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.getTabs().addAll(
                new Tab("1. Accounts & Partners", accountsTab),
                new Tab("2. Inventory & Aid Kits", new InventoryTabView(facade)),
                new Tab("3. Assistance Requests", new RequestsTabView(facade)),
                new Tab("4. Allocation Policies", new AllocationTabView(facade)),
                new Tab("5. Volunteer Dispatch", new DispatchTabView(facade)),
                new Tab("6. Notifications & Reports", new ReportsTabView(facade))
        );
        root.setCenter(tabPane);

        Scene scene = new Scene(root, 1180, 740);
        URL cssUrl = getClass().getResource("/styles/app.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }

        primaryStage.setTitle("Community Relief Coordination System (GoF Design Patterns 2026)");
        primaryStage.setScene(scene);
        primaryStage.show();
    }
}