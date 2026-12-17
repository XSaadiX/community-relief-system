package com.relief.ui.tabs;

import com.relief.auth.DefaultAuthService;
import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.Role;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.UserAccount;
import com.relief.shared.model.VolunteerProfile;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tab 1 UI — Owned exclusively by Member 1 (Accounts, Partners, Volunteer Roles & Proxy Access Log).
 */
public class AccountsTabView extends VBox {
    private final ReliefCoordinatorFacade facade;

    private final TableView<UserAccount> accountsTable = new TableView<>();
    private final TableView<PartnerOrganization> partnersTable = new TableView<>();
    private final TableView<VolunteerProfile> volunteersTable = new TableView<>();
    private final ListView<String> auditLogList = new ListView<>();
    private final Label activeUserSummary = new Label();

    private int proxyDemoCounter = 0;

    public AccountsTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;
        setSpacing(10);
        setPadding(new Insets(10));

        Label header = new Label("Module 1: Accounts, Partners & Volunteer Roles (Protection Proxy & Facade)");
        header.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");

        activeUserSummary.getStyleClass().add("muted-label");

        VBox content = new VBox(14);
        content.setPadding(new Insets(4, 8, 14, 4));
        content.getChildren().addAll(
                buildAccountsPanel(),
                buildPartnersPanel(),
                buildVolunteersPanel(),
                buildProxyDemoPanel()
        );

        ScrollPane scrollPane = new ScrollPane(content);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        getChildren().addAll(header, activeUserSummary, scrollPane);

        // Keep tables & security audit log live whenever account/security events occur
        facade.getEventPublisher().subscribe(event -> {
            if (event.type() == ReliefEventType.ACCOUNT_UPDATED) {
                Platform.runLater(this::refresh);
            }
        });

        refresh();
    }

    private VBox buildAccountsPanel() {
        VBox panel = createCard("1. User Accounts & Role Assignment");

        TableColumn<UserAccount, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getId()));
        idCol.setPrefWidth(80);

        TableColumn<UserAccount, String> userCol = new TableColumn<>("Username");
        userCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUsername()));
        userCol.setPrefWidth(130);

        TableColumn<UserAccount, String> nameCol = new TableColumn<>("Full Name");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFullName()));
        nameCol.setPrefWidth(150);

        TableColumn<UserAccount, String> roleCol = new TableColumn<>("Role");
        roleCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getRole().name()));
        roleCol.setPrefWidth(135);

        TableColumn<UserAccount, String> permsCol = new TableColumn<>("Permissions");
        permsCol.setCellValueFactory(d -> new SimpleStringProperty(formatPermissions(d.getValue().getPermissions())));
        permsCol.setPrefWidth(480);

        accountsTable.getColumns().setAll(idCol, userCol, nameCol, roleCol, permsCol);
        accountsTable.setPrefHeight(150);

        TextField usernameField = new TextField();
        usernameField.setPromptText("Username (e.g. intake_ali)");
        usernameField.setPrefWidth(155);

        TextField fullNameField = new TextField();
        fullNameField.setPromptText("Full Name");
        fullNameField.setPrefWidth(155);

        ComboBox<Role> roleCombo = new ComboBox<>();
        roleCombo.getItems().setAll(Role.values());
        roleCombo.setValue(Role.WAREHOUSE_STAFF);

        CheckBox intakeCb = new CheckBox("Intake");
        CheckBox reviewCb = new CheckBox("Review");
        CheckBox dispatchCb = new CheckBox("Dispatch");

        Button registerBtn = new Button("Register Account");
        registerBtn.setOnAction(e -> {
            try {
                Set<Permission> customPerms = DefaultAuthService.buildSubRolePermissions(
                        intakeCb.isSelected(), reviewCb.isSelected(), dispatchCb.isSelected());
                facade.registerAccount(usernameField.getText(), fullNameField.getText(), roleCombo.getValue(), customPerms);
                usernameField.clear();
                fullNameField.clear();
                intakeCb.setSelected(false);
                reviewCb.setSelected(false);
                dispatchCb.setSelected(false);
                refresh();
            } catch (AccessDeniedException ex) {
                showAlert(Alert.AlertType.WARNING, "Access Denied (Protection Proxy)", ex.getMessage());
                refresh();
            } catch (ValidationException ex) {
                showAlert(Alert.AlertType.ERROR, "Validation Error", ex.getMessage());
            }
        });

        HBox formRow = new HBox(8, usernameField, fullNameField, roleCombo,
                new Label("Sub-roles:"), intakeCb, reviewCb, dispatchCb, registerBtn);
        formRow.setAlignment(Pos.CENTER_LEFT);

        Label hint = new Label("Leave sub-role boxes unchecked to use the Role's default permissions, or check Intake/Review/Dispatch for custom sub-role permissions.");
        hint.getStyleClass().add("muted-label");

        panel.getChildren().addAll(accountsTable, formRow, hint);
        return panel;
    }

    private VBox buildPartnersPanel() {
        VBox panel = createCard("2. Partner Organizations");

        TableColumn<PartnerOrganization, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().id()));
        idCol.setPrefWidth(90);

        TableColumn<PartnerOrganization, String> nameCol = new TableColumn<>("Partner Name");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().name()));
        nameCol.setPrefWidth(280);

        TableColumn<PartnerOrganization, String> emailCol = new TableColumn<>("Contact Email");
        emailCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().contactEmail()));
        emailCol.setPrefWidth(220);

        TableColumn<PartnerOrganization, String> formatCol = new TableColumn<>("Format");
        formatCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().preferredFormat()));
        formatCol.setPrefWidth(80);

        TableColumn<PartnerOrganization, String> verifiedCol = new TableColumn<>("Verified");
        verifiedCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().verified() ? "Verified" : "Unverified"));
        verifiedCol.setPrefWidth(100);

        partnersTable.getColumns().setAll(idCol, nameCol, emailCol, formatCol, verifiedCol);
        partnersTable.setPrefHeight(140);

        TextField idField = new TextField();
        idField.setPromptText("ID (e.g. PART-04)");
        idField.setPrefWidth(110);

        TextField nameField = new TextField();
        nameField.setPromptText("Organization Name");
        nameField.setPrefWidth(190);

        TextField emailField = new TextField();
        emailField.setPromptText("Email (ops@org.example)");
        emailField.setPrefWidth(180);

        ComboBox<String> formatCombo = new ComboBox<>();
        formatCombo.getItems().setAll("CSV", "JSON", "PIPE");
        formatCombo.setValue("CSV");

        CheckBox verifiedCb = new CheckBox("Verified");
        verifiedCb.setSelected(true);

        Button registerBtn = new Button("Register Partner");
        registerBtn.setOnAction(e -> {
            try {
                facade.registerPartner(idField.getText(), nameField.getText(),
                        emailField.getText(), formatCombo.getValue(), verifiedCb.isSelected());
                idField.clear();
                nameField.clear();
                emailField.clear();
                refresh();
            } catch (AccessDeniedException ex) {
                showAlert(Alert.AlertType.WARNING, "Access Denied (Protection Proxy)", ex.getMessage());
                refresh();
            } catch (ValidationException ex) {
                showAlert(Alert.AlertType.ERROR, "Validation Error", ex.getMessage());
            }
        });

        Button toggleVerifiedBtn = new Button("Toggle Verified");
        toggleVerifiedBtn.getStyleClass().add("secondary-btn");
        toggleVerifiedBtn.setOnAction(e -> {
            PartnerOrganization selected = partnersTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert(Alert.AlertType.INFORMATION, "Select Partner", "Select a partner row first.");
                return;
            }
            try {
                facade.setPartnerVerified(selected.id(), !selected.verified());
                refresh();
            } catch (AccessDeniedException ex) {
                showAlert(Alert.AlertType.WARNING, "Access Denied (Protection Proxy)", ex.getMessage());
                refresh();
            } catch (ValidationException ex) {
                showAlert(Alert.AlertType.ERROR, "Validation Error", ex.getMessage());
            }
        });

        HBox formRow = new HBox(8, idField, nameField, emailField, formatCombo, verifiedCb, registerBtn, toggleVerifiedBtn);
        formRow.setAlignment(Pos.CENTER_LEFT);

        panel.getChildren().addAll(partnersTable, formRow);
        return panel;
    }

    private VBox buildVolunteersPanel() {
        VBox panel = createCard("3. Volunteer Roster");

        TableColumn<VolunteerProfile, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getId()));
        idCol.setPrefWidth(80);

        TableColumn<VolunteerProfile, String> nameCol = new TableColumn<>("Full Name");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFullName()));
        nameCol.setPrefWidth(150);

        TableColumn<VolunteerProfile, String> phoneCol = new TableColumn<>("Phone");
        phoneCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPhone()));
        phoneCol.setPrefWidth(145);

        TableColumn<VolunteerProfile, String> windowCol = new TableColumn<>("Availability Window");
        windowCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAvailabilityWindow()));
        windowCol.setPrefWidth(180);

        TableColumn<VolunteerProfile, String> zoneCol = new TableColumn<>("Zone");
        zoneCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAssignedZone()));
        zoneCol.setPrefWidth(120);

        TableColumn<VolunteerProfile, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().isAvailable() ? "Available" : "Busy"));
        statusCol.setPrefWidth(95);

        volunteersTable.getColumns().setAll(idCol, nameCol, phoneCol, windowCol, zoneCol, statusCol);
        volunteersTable.setPrefHeight(140);

        TextField idField = new TextField();
        idField.setPromptText("ID (VOL-04)");
        idField.setPrefWidth(95);

        TextField nameField = new TextField();
        nameField.setPromptText("Full Name");
        nameField.setPrefWidth(135);

        TextField phoneField = new TextField();
        phoneField.setPromptText("Phone");
        phoneField.setPrefWidth(130);

        TextField windowField = new TextField();
        windowField.setPromptText("Window (Daily 9-5)");
        windowField.setPrefWidth(145);

        TextField zoneField = new TextField();
        zoneField.setPromptText("Zone (East Zone)");
        zoneField.setPrefWidth(125);

        Button registerBtn = new Button("Register Volunteer");
        registerBtn.setOnAction(e -> {
            try {
                facade.registerVolunteer(idField.getText(), nameField.getText(),
                        phoneField.getText(), windowField.getText(), zoneField.getText());
                idField.clear();
                nameField.clear();
                phoneField.clear();
                windowField.clear();
                zoneField.clear();
                refresh();
            } catch (AccessDeniedException ex) {
                showAlert(Alert.AlertType.WARNING, "Access Denied (Protection Proxy)", ex.getMessage());
                refresh();
            } catch (ValidationException ex) {
                showAlert(Alert.AlertType.ERROR, "Validation Error", ex.getMessage());
            }
        });

        Button toggleAvailBtn = new Button("Toggle Available / Busy");
        toggleAvailBtn.getStyleClass().add("secondary-btn");
        toggleAvailBtn.setOnAction(e -> {
            VolunteerProfile selected = volunteersTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert(Alert.AlertType.INFORMATION, "Select Volunteer", "Select a volunteer row first.");
                return;
            }
            try {
                facade.updateVolunteerAvailability(selected.getId(), !selected.isAvailable());
                refresh();
            } catch (AccessDeniedException ex) {
                showAlert(Alert.AlertType.WARNING, "Access Denied (Protection Proxy)", ex.getMessage());
                refresh();
            } catch (ValidationException ex) {
                showAlert(Alert.AlertType.ERROR, "Validation Error", ex.getMessage());
            }
        });

        TextField newZoneField = new TextField();
        newZoneField.setPromptText("New Zone");
        newZoneField.setPrefWidth(130);

        Button updateZoneBtn = new Button("Update Zone");
        updateZoneBtn.getStyleClass().add("secondary-btn");
        updateZoneBtn.setOnAction(e -> {
            VolunteerProfile selected = volunteersTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert(Alert.AlertType.INFORMATION, "Select Volunteer", "Select a volunteer row first.");
                return;
            }
            try {
                facade.updateVolunteerZone(selected.getId(), newZoneField.getText());
                newZoneField.clear();
                refresh();
            } catch (AccessDeniedException ex) {
                showAlert(Alert.AlertType.WARNING, "Access Denied (Protection Proxy)", ex.getMessage());
                refresh();
            } catch (ValidationException ex) {
                showAlert(Alert.AlertType.ERROR, "Validation Error", ex.getMessage());
            }
        });

        HBox registerRow = new HBox(8, idField, nameField, phoneField, windowField, zoneField, registerBtn);
        registerRow.setAlignment(Pos.CENTER_LEFT);

        HBox actionRow = new HBox(8, toggleAvailBtn, newZoneField, updateZoneBtn);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        panel.getChildren().addAll(volunteersTable, registerRow, actionRow);
        return panel;
    }

    private VBox buildProxyDemoPanel() {
        VBox panel = createCard("4. Protection Proxy Live Demo & Security Audit Log");

        Button testRestrictedBtn = new Button("Test Restricted Action (MANAGE_INVENTORY)");
        testRestrictedBtn.getStyleClass().add("warning-btn");
        testRestrictedBtn.setOnAction(e -> {
            String kitId = "KIT-PROXY-DEMO-" + (++proxyDemoCounter);
            try {
                facade.assemblePresetKit(kitId, "FAMILY_FOOD");
                showAlert(Alert.AlertType.INFORMATION, "Action Allowed by Protection Proxy",
                        "User '" + facade.getCurrentUser().getUsername()
                                + "' has MANAGE_INVENTORY permission. Assembled preset kit " + kitId + ".");
            } catch (AccessDeniedException ex) {
                showAlert(Alert.AlertType.WARNING, "Blocked by Protection Proxy", ex.getMessage());
            } catch (RuntimeException ex) {
                showAlert(Alert.AlertType.ERROR, "Operation Error", ex.getMessage());
            }
            refresh();
        });

        Button refreshLogBtn = new Button("Refresh Audit Log");
        refreshLogBtn.getStyleClass().add("secondary-btn");
        refreshLogBtn.setOnAction(e -> refresh());

        Label demoHint = new Label("Switch to Donor or Volunteer in the top bar and click Test Restricted Action to see RoleAccessControlProxy block it.");
        demoHint.getStyleClass().add("muted-label");

        HBox controls = new HBox(10, testRestrictedBtn, refreshLogBtn);
        controls.setAlignment(Pos.CENTER_LEFT);

        auditLogList.setPrefHeight(160);

        panel.getChildren().addAll(controls, demoHint, auditLogList);
        return panel;
    }

    public void refresh() {
        UserAccount current = facade.getCurrentUser();
        if (current != null) {
            activeUserSummary.setText("Active User: " + current.getFullName() + " (" + current.getUsername()
                    + " | " + current.getRole() + ")  —  Permissions: " + formatPermissions(current.getPermissions()));
        }

        accountsTable.getItems().setAll(facade.listAccounts());
        partnersTable.getItems().setAll(facade.listPartners());
        volunteersTable.getItems().setAll(facade.listVolunteers());

        List<String> logs = facade.getAccessAuditLog();
        auditLogList.getItems().setAll(logs);
        if (!logs.isEmpty()) {
            auditLogList.scrollTo(logs.size() - 1);
        }
    }

    private VBox createCard(String titleText) {
        VBox card = new VBox(8);
        card.getStyleClass().add("section-card");
        Label title = new Label(titleText);
        title.getStyleClass().add("section-title");
        card.getChildren().add(title);
        return card;
    }

    private String formatPermissions(Set<Permission> permissions) {
        return permissions.stream()
                .map(Enum::name)
                .sorted()
                .collect(Collectors.joining(", "));
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}