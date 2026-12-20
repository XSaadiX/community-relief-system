package com.relief.ui.tabs;

import com.relief.auth.DefaultAuthService;
import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.Role;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.UserAccount;
import com.relief.shared.model.VolunteerProfile;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Toasts;
import com.relief.ui.kit.Ui;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * People & partners: team accounts and what each role may do, partner organisations, volunteers,
 * and a live permission check with its access log.
 */
public class AccountsTabView extends VBox {
    private static final Pattern LOG_LINE = Pattern.compile(
            "^\\S+ (\\d{2}:\\d{2})\\S* - (ALLOWED|DENIED) \\[([^\\]]+)](.*)$");

    private final ReliefCoordinatorFacade facade;

    private final TableView<UserAccount> accountsTable = new TableView<>();
    private final TableView<PartnerOrganization> partnersTable = new TableView<>();
    private final TableView<VolunteerProfile> volunteersTable = new TableView<>();
    private final ListView<String> accessLog = new ListView<>();
    private final Label tryHint = new Label();
    private final Button tryBtn = Ui.button("Try it", null, Icons.LOCK, () -> {});

    private int demoCounter = 0;

    public AccountsTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;

        HBox header = Ui.pageHeader("People & partners",
                "Who can use the system and what they're allowed to do, the organisations you serve, and your volunteers.");

        getChildren().add(Ui.page(header, accountsCard(), permissionCard(), Ui.columns(16, partnersCard(), volunteersCard())));
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);

        // Keep tables and the access log live whenever accounts change or an action is blocked.
        facade.getEventPublisher().subscribe(event -> {
            if (event.type() == ReliefEventType.ACCOUNT_UPDATED) {
                Platform.runLater(this::refresh);
            }
        });
        refresh();
    }

    // ------------------------------------------------------------------ team accounts

    private VBox accountsCard() {
        TableColumn<UserAccount, UserAccount> who = new TableColumn<>("PERSON");
        who.setPrefWidth(220);
        who.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        who.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(UserAccount u, boolean empty) {
                super.updateItem(u, empty);
                setText(null);
                if (empty || u == null) {
                    setGraphic(null);
                    return;
                }
                Label name = new Label(u.getFullName());
                name.getStyleClass().add("feed-title");
                Label user = new Label("@" + u.getUsername());
                user.getStyleClass().add("feed-time");
                setGraphic(new VBox(1, name, user));
            }
        });
        accountsTable.getColumns().add(who);
        accountsTable.getColumns().add(Ui.pillColumn("ROLE", 150, u -> Ui.humanize(u.getRole()), AccountsTabView::roleTone));
        accountsTable.getColumns().add(Ui.column("CAN", 560, u -> formatPermissions(u.getPermissions())));
        Ui.fit(accountsTable, 2);
        accountsTable.setFixedCellSize(50);
        accountsTable.setPrefHeight(50 * 5 + 40);

        TextField usernameField = new TextField();
        usernameField.setPromptText("e.g. intake_ali");
        TextField fullNameField = new TextField();
        fullNameField.setPromptText("e.g. Ali Hassan");
        ComboBox<Role> roleCombo = new ComboBox<>();
        roleCombo.getItems().setAll(Role.values());
        roleCombo.setValue(Role.WAREHOUSE_STAFF);
        roleCombo.setConverter(enumConverter());
        CheckBox intakeCb = new CheckBox("Log requests");
        CheckBox reviewCb = new CheckBox("Review requests");
        CheckBox dispatchCb = new CheckBox("Run deliveries");
        HBox limits = new HBox(14, intakeCb, reviewCb, dispatchCb);
        limits.setAlignment(Pos.CENTER_LEFT);

        Button add = Ui.button("Add person", null, Icons.PLUS, () -> Ui.guard(() -> {
            Set<Permission> customPerms = DefaultAuthService.buildSubRolePermissions(
                    intakeCb.isSelected(), reviewCb.isSelected(), dispatchCb.isSelected());
            UserAccount created = facade.registerAccount(usernameField.getText(), fullNameField.getText(),
                    roleCombo.getValue(), customPerms);
            usernameField.clear();
            fullNameField.clear();
            intakeCb.setSelected(false);
            reviewCb.setSelected(false);
            dispatchCb.setSelected(false);
            refresh();
            Toasts.success(created.getFullName() + " added", "They can now be picked from Switch user.");
        }));

        HBox form = Ui.fieldRow(Ui.field("Username", usernameField), Ui.field("Full name", fullNameField),
                Ui.field("Role", roleCombo));
        HBox bottom = new HBox(12, Ui.field("Only allow (optional)", limits), Ui.spacer(), add);
        bottom.setAlignment(Pos.BOTTOM_LEFT);
        return Ui.card("Team", "Each role comes with its own permissions. Tick boxes to give someone only part of a job.",
                accountsTable, form, bottom);
    }

    // ------------------------------------------------------------------ permission check

    private VBox permissionCard() {
        tryHint.getStyleClass().add("feed-text");
        tryHint.setWrapText(true);
        tryBtn.setOnAction(e -> tryProtectedAction());
        Label q = new Label("Packing a food kit needs the “manage inventory” permission.");
        q.getStyleClass().add("feed-title");
        VBox text = new VBox(3, q, tryHint);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox row = new HBox(14, new Ui.StackPaneBadge(Ui.icon(Icons.LOCK, 16, "row-icon"), "violet"), text, tryBtn);
        row.setAlignment(Pos.CENTER_LEFT);

        accessLog.setPrefHeight(170);
        accessLog.setPlaceholder(new Label("Nothing checked yet."));
        accessLog.setCellFactory(l -> new ListCell<>() {
            @Override protected void updateItem(String line, boolean empty) {
                super.updateItem(line, empty);
                setText(null);
                setGraphic(empty || line == null ? null : logRow(line));
            }
        });
        Label logLabel = new Label("ACCESS LOG");
        logLabel.getStyleClass().add("section-label");
        return Ui.card("Permission check",
                "Every protected action is checked against the current user's role before it runs, and the result is logged.",
                row, logLabel, accessLog);
    }

    private void tryProtectedAction() {
        String kitId = "KIT-CHECK-" + (++demoCounter);
        try {
            facade.assemblePresetKit(kitId, "FAMILY_FOOD");
            Toasts.success("Allowed", facade.getCurrentUser().getFullName() + " can manage inventory, so the kit was packed.");
        } catch (AccessDeniedException ex) {
            Toasts.warning("Blocked", Ui.friendly(ex));
        } catch (RuntimeException ex) {
            Toasts.error("That didn't work", Ui.friendly(ex));
        }
        refresh();
    }

    private static HBox logRow(String line) {
        Matcher m = LOG_LINE.matcher(line);
        if (!m.matches()) {
            return new HBox(new Label(line));
        }
        boolean allowed = m.group(2).equals("ALLOWED");
        Label time = new Label(m.group(1));
        time.getStyleClass().add("feed-time");
        time.setMinWidth(40);
        Label action = new Label(words(m.group(3)));
        action.getStyleClass().add("feed-title");
        Label detail = new Label(friendlyDetail(m.group(4)));
        detail.getStyleClass().add("feed-text");
        HBox row = new HBox(10, time, Ui.pill(allowed ? "Allowed" : "Blocked", allowed ? "green" : "red"), action, detail);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static final Pattern LACKS = Pattern.compile("User '([^']+)' \\(([A-Z_]+)\\) lacks permission ([A-Z_]+)");
    private static final Pattern BY = Pattern.compile("by (\\S+) \\(([A-Z_]+)\\)");

    /** "assemblePresetKit" -> "Assemble preset kit". */
    private static String words(String camel) {
        String w = camel.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase();
        return w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1);
    }

    private static String friendlyDetail(String raw) {
        Matcher lacks = LACKS.matcher(raw);
        if (lacks.find()) {
            return "@" + lacks.group(1) + " · " + Ui.humanize(lacks.group(2)).toLowerCase()
                    + " · needs \u201c" + Ui.humanize(lacks.group(3)).toLowerCase() + "\u201d";
        }
        Matcher by = BY.matcher(raw);
        if (by.find()) {
            return "@" + by.group(1) + " · " + Ui.humanize(by.group(2)).toLowerCase();
        }
        return raw.replaceFirst("^:?\\s*", "");
    }

    // ------------------------------------------------------------------ partners

    private VBox partnersCard() {
        partnersTable.getColumns().add(Ui.column("ORGANISATION", 230, PartnerOrganization::name));
        partnersTable.getColumns().add(Ui.column("SENDS FILES AS", 110, PartnerOrganization::preferredFormat));
        partnersTable.getColumns().add(Ui.pillColumn("STATUS", 110, p -> p.verified() ? "Verified" : "Not verified",
                s -> s.equals("Verified") ? "green" : "amber"));
        Ui.fit(partnersTable, 0);
        partnersTable.setFixedCellSize(42);
        partnersTable.setPrefHeight(42 * 5 + 40);

        TextField idField = new TextField();
        idField.setPromptText("e.g. PART-04");
        TextField nameField = new TextField();
        nameField.setPromptText("Organisation name");
        TextField emailField = new TextField();
        emailField.setPromptText("ops@org.example");
        ComboBox<String> formatCombo = new ComboBox<>();
        formatCombo.getItems().setAll("CSV", "JSON", "PIPE");
        formatCombo.setValue("CSV");
        CheckBox verifiedCb = new CheckBox("Verified");
        verifiedCb.setSelected(true);

        Button add = Ui.button("Add partner", null, Icons.PLUS, () -> Ui.guard(() -> {
            PartnerOrganization p = facade.registerPartner(idField.getText(), nameField.getText(),
                    emailField.getText(), formatCombo.getValue(), verifiedCb.isSelected());
            idField.clear();
            nameField.clear();
            emailField.clear();
            refresh();
            Toasts.success(p.name() + " added", "They can now send requests.");
        }));
        Button toggle = Ui.button("Change verification", "secondary", () -> Ui.guard(() -> {
            PartnerOrganization selected = partnersTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                Toasts.info("Select a partner", "Click a partner in the table first.");
                return;
            }
            facade.setPartnerVerified(selected.id(), !selected.verified());
            refresh();
            Toasts.success(selected.name(), selected.verified() ? "Marked as not verified." : "Marked as verified.");
        }));

        HBox actions = new HBox(8, verifiedCb, Ui.spacer(), toggle, add);
        actions.setAlignment(Pos.CENTER_LEFT);
        return Ui.card("Partner organisations", "Community groups that request aid on behalf of families.",
                partnersTable,
                Ui.fieldRow(Ui.field("ID", idField), Ui.field("Name", nameField)),
                Ui.fieldRow(Ui.field("Email", emailField), Ui.field("Sends files as", formatCombo)),
                actions);
    }

    // ------------------------------------------------------------------ volunteers

    private VBox volunteersCard() {
        volunteersTable.getColumns().add(Ui.column("NAME", 150, VolunteerProfile::getFullName));
        volunteersTable.getColumns().add(Ui.column("ZONE", 110, v -> Ui.orDash(v.getAssignedZone())));
        volunteersTable.getColumns().add(Ui.column("WHEN", 120, v -> Ui.orDash(v.getAvailabilityWindow())));
        volunteersTable.getColumns().add(Ui.pillColumn("STATUS", 95, v -> v.isAvailable() ? "Available" : "Busy",
                s -> s.equals("Available") ? "green" : "slate"));
        Ui.fit(volunteersTable, 0);
        volunteersTable.setFixedCellSize(42);
        volunteersTable.setPrefHeight(42 * 5 + 40);

        TextField idField = new TextField();
        idField.setPromptText("e.g. VOL-04");
        TextField nameField = new TextField();
        nameField.setPromptText("Full name");
        TextField phoneField = new TextField();
        phoneField.setPromptText("Phone");
        TextField windowField = new TextField();
        windowField.setPromptText("e.g. Daily 9-5");
        TextField zoneField = new TextField();
        zoneField.setPromptText("e.g. East Zone");

        Button add = Ui.button("Add volunteer", null, Icons.PLUS, () -> Ui.guard(() -> {
            VolunteerProfile v = facade.registerVolunteer(idField.getText(), nameField.getText(),
                    phoneField.getText(), windowField.getText(), zoneField.getText());
            for (TextField f : List.of(idField, nameField, phoneField, windowField, zoneField)) {
                f.clear();
            }
            refresh();
            Toasts.success(v.getFullName() + " added", "They can now be assigned to deliveries.");
        }));
        Button toggle = Ui.button("Available / busy", "secondary", () -> Ui.guard(() -> {
            VolunteerProfile selected = selectedVolunteer();
            if (selected == null) return;
            facade.updateVolunteerAvailability(selected.getId(), !selected.isAvailable());
            refresh();
            Toasts.success(selected.getFullName(), selected.isAvailable() ? "Now marked as busy." : "Now marked as available.");
        }));
        Button move = Ui.button("Move to zone", "secondary", () -> Ui.guard(() -> {
            VolunteerProfile selected = selectedVolunteer();
            if (selected == null) return;
            Ui.ask("Move " + selected.getFullName(), "Which zone should they cover?", "e.g. North Zone", "Move")
                    .ifPresent(zone -> Ui.guard(() -> {
                        facade.updateVolunteerZone(selected.getId(), zone);
                        refresh();
                        Toasts.success(selected.getFullName(), "Now covering " + zone + ".");
                    }));
        }));

        HBox actions = new HBox(8, toggle, move, Ui.spacer(), add);
        actions.setAlignment(Pos.CENTER_LEFT);
        return Ui.card("Volunteers", "People who pick up and deliver aid.",
                volunteersTable,
                Ui.fieldRow(Ui.field("ID", idField), Ui.field("Name", nameField), Ui.field("Phone", phoneField)),
                Ui.fieldRow(Ui.field("Available", windowField), Ui.field("Zone", zoneField)),
                actions);
    }

    private VolunteerProfile selectedVolunteer() {
        VolunteerProfile v = volunteersTable.getSelectionModel().getSelectedItem();
        if (v == null) {
            Toasts.info("Select a volunteer", "Click a volunteer in the table first.");
        }
        return v;
    }

    // ------------------------------------------------------------------ refresh

    public void refresh() {
        UserAccount current = facade.getCurrentUser();
        if (current != null) {
            String first = current.getFullName().split("\\s+")[0];
            tryBtn.setText("Try as " + first);
            boolean can = current.hasPermission(Permission.MANAGE_INVENTORY);
            tryHint.setText("You're working as " + current.getFullName() + " (" + Ui.humanize(current.getRole()).toLowerCase() + "). "
                    + (can ? "This role is allowed. Switch user at the bottom-left to see a volunteer or donor get blocked."
                           : "This role isn't allowed, so the system should block it."));
        }
        accountsTable.getItems().setAll(facade.listAccounts());
        partnersTable.getItems().setAll(facade.listPartners());
        volunteersTable.getItems().setAll(facade.listVolunteers());

        List<String> logs = facade.getAccessAuditLog();
        accessLog.getItems().setAll(logs);
        if (!logs.isEmpty()) {
            accessLog.scrollTo(logs.size() - 1);
        }
    }

    private static String formatPermissions(Set<Permission> permissions) {
        return permissions.stream()
                .map(p -> Ui.humanize(p).toLowerCase())
                .sorted()
                .collect(Collectors.joining(" · "));
    }

    private static String roleTone(String role) {
        return switch (role) {
            case "Coordinator" -> "teal";
            case "Warehouse staff" -> "blue";
            case "Volunteer" -> "violet";
            case "Donor" -> "amber";
            default -> "slate";
        };
    }

    private static <E extends Enum<E>> StringConverter<E> enumConverter() {
        return new StringConverter<>() {
            @Override public String toString(E e) {
                return e == null ? "" : Ui.humanize(e);
            }
            @Override public E fromString(String s) {
                return null;
            }
        };
    }
}
