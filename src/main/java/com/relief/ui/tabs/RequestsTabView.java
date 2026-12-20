package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.InventoryItemSummary;
import com.relief.shared.model.PartnerOrganization;
import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;
import com.relief.ui.kit.Icons;
import com.relief.ui.kit.Toasts;
import com.relief.ui.kit.Ui;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Requests: partners ask for help by form or by sending their own file format; every request is
 * reviewed (approve, or reject with a reason) before anything can be distributed.
 */
public class RequestsTabView extends VBox {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM, HH:mm");

    private final ReliefCoordinatorFacade facade;

    private final ComboBox<PartnerOrganization> partnerBox = new ComboBox<>();
    private final ComboBox<RequestCategory> categoryBox = new ComboBox<>();
    private final ComboBox<UrgencyLevel> urgencyBox = new ComboBox<>();
    private final TextField householdsField = new TextField();
    private final ComboBox<InventoryItemSummary> itemBox = new ComboBox<>();
    private final CheckBox showAllItems = new CheckBox("Show items from every category");
    private final TextField quantityField = new TextField();
    private final TextField notesField = new TextField();

    private final ComboBox<String> formatBox = new ComboBox<>();
    private final TextArea payloadArea = new TextArea();

    private final FilteredList<RequestSummary> filtered = new FilteredList<>(FXCollections.observableArrayList());
    private final TableView<RequestSummary> table = new TableView<>(filtered);
    private final ToggleGroup filterGroup = new ToggleGroup();
    private final Button approveBtn = Ui.button("Approve", null, Icons.CHECK, () -> Ui.guard(this::approveSelected));
    private final Button rejectBtn = Ui.button("Reject", "danger", Icons.CLOSE, () -> Ui.guard(this::rejectSelected));
    private Map<String, String> partnerNames = Map.of();
    private Map<String, String> itemNames = Map.of();

    public RequestsTabView(ReliefCoordinatorFacade facade) {
        this.facade = facade;

        HBox header = Ui.pageHeader("Requests",
                "Partner organisations ask for help here. Each request is reviewed before anything is sent out.");

        VBox intake = intakeCard();
        VBox importer = importCard();
        HBox top = Ui.columns(16, intake, importer);

        getChildren().add(Ui.page(header, queueCard(), top));
        VBox.setVgrow(getChildren().get(0), Priority.ALWAYS);

        refreshAll();
        // Refresh whenever anything changes (an allocation, for example, changes request statuses).
        facade.getEventPublisher().subscribe(event -> Platform.runLater(this::refreshAll));
    }

    // ---------------------------------------------------------------- new request form
    private VBox intakeCard() {
        categoryBox.getItems().addAll(RequestCategory.values());
        categoryBox.setValue(RequestCategory.FOOD);
        categoryBox.setConverter(enumConverter());
        urgencyBox.getItems().addAll(UrgencyLevel.values());
        urgencyBox.setValue(UrgencyLevel.MEDIUM);
        urgencyBox.setConverter(enumConverter());
        householdsField.setPromptText("e.g. 10");
        quantityField.setPromptText("e.g. 20");
        notesField.setPromptText("Dietary needs, hazards… (required when urgency is Critical)");

        partnerBox.setConverter(new StringConverter<>() {
            @Override public String toString(PartnerOrganization p) {
                return p == null ? "" : p.name();
            }
            @Override public PartnerOrganization fromString(String s) {
                return null;
            }
        });
        itemBox.setConverter(new StringConverter<>() {
            @Override public String toString(InventoryItemSummary i) {
                return i == null ? "" : i.name() + "  ·  " + i.availableQuantity() + (i.isKit() ? " can be packed" : " in stock");
            }
            @Override public InventoryItemSummary fromString(String s) {
                return null;
            }
        });
        categoryBox.setOnAction(e -> refreshItems());
        showAllItems.setOnAction(e -> refreshItems());

        Button submit = Ui.button("Submit request", "big", Icons.ARROW, () -> Ui.guard(this::submitManual));
        submit.setMaxWidth(Double.MAX_VALUE);

        return Ui.card("New request", "Fill this in on behalf of a partner organisation.",
                Ui.field("Partner organisation", partnerBox),
                Ui.fieldRow(Ui.field("Type of help", categoryBox), Ui.field("Urgency", urgencyBox),
                        Ui.field("Households", householdsField)),
                Ui.field("What do they need?", itemBox),
                showAllItems,
                Ui.fieldRow(Ui.field("Quantity", quantityField), Ui.field("Notes", notesField)),
                Ui.hint("You can ask for more than is in stock — the request records the need. "
                        + "Stock is shared out later on the Distribution page."),
                submit);
    }

    private void submitManual() {
        PartnerOrganization partner = partnerBox.getValue();
        InventoryItemSummary item = itemBox.getValue();
        if (partner == null) throw new ValidationException("Please choose a partner organisation.");
        if (item == null) throw new ValidationException("Please choose what they need.");
        RequestIntakeDTO dto = new RequestIntakeDTO(
                partner.id(), categoryBox.getValue(), urgencyBox.getValue(),
                Integer.parseInt(householdsField.getText().trim()),
                item.id(),
                Integer.parseInt(quantityField.getText().trim()),
                notesField.getText() == null ? "" : notesField.getText().trim(),
                "MANUAL");
        RequestSummary created = facade.submitRequest(dto);
        quantityField.clear();
        notesField.clear();
        refreshAll();
        selectFilter("Waiting");
        Toasts.success("Request " + created.requestId() + " submitted",
                partner.name() + " asked for " + created.requestedQuantity() + " × " + item.name() + ". It's waiting for review.");
    }

    // ---------------------------------------------------------------- partner files
    private VBox importCard() {
        VBox sources = new VBox(10,
                sourceRow("Partner A", "Sends a spreadsheet (CSV)", "partner_a.csv", "CSV", "teal"),
                sourceRow("Partner B", "Sends from their own system (JSON)", "partner_b.json", "JSON", "blue"),
                sourceRow("Partner C", "Sends an older text format (pipe-separated)", "partner_c.txt", "PIPE", "violet"));

        formatBox.getItems().addAll("CSV", "JSON", "PIPE");
        formatBox.setValue("CSV");
        payloadArea.setPromptText("…or paste a partner's file here, choose its format, and import it.");
        payloadArea.setPrefRowCount(5);
        payloadArea.getStyleClass().add("mono");
        Button pastedBtn = Ui.button("Import pasted file", "secondary", Icons.UPLOAD,
                () -> Ui.guard(() -> doImport(formatBox.getValue(), payloadArea.getText())));
        HBox pasteRow = new HBox(8, new Label("Format"), formatBox, Ui.spacer(), pastedBtn);
        pasteRow.setAlignment(Pos.CENTER_LEFT);

        return Ui.card("Import from a partner", "Each partner sends requests in their own format. They all end up in the same queue.",
                sources, payloadArea, pasteRow);
    }

    private HBox sourceRow(String title, String sub, String file, String format, String tone) {
        Label t = new Label(title);
        t.getStyleClass().add("feed-title");
        Label s = new Label(sub);
        s.getStyleClass().add("feed-text");
        VBox text = new VBox(2, t, s);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button b = Ui.button("Import", "secondary", Icons.UPLOAD, () -> Ui.guard(() -> importSample(file, format)));
        HBox row = new HBox(12, new Ui.StackPaneBadge(Ui.icon(Icons.UPLOAD, 15, "row-icon"), tone), text, b);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void importSample(String fileName, String format) {
        try (InputStream in = getClass().getResourceAsStream("/sample-data/" + fileName)) {
            if (in == null) throw new ValidationException("Sample file not found: " + fileName);
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            payloadArea.setText(text);
            formatBox.setValue(format);
            doImport(format, text);
        } catch (IOException ex) {
            throw new ValidationException("Could not read " + fileName + ": " + ex.getMessage());
        }
    }

    private void doImport(String format, String payload) {
        List<RequestSummary> created = facade.importPartnerBatch(format, payload);
        refreshAll();
        selectFilter("Waiting");
        Toasts.success("Imported " + created.size() + " request" + (created.size() == 1 ? "" : "s"),
                created.stream().map(RequestSummary::requestId).collect(Collectors.joining(", ")) + " are waiting for review.");
    }

    // ---------------------------------------------------------------- review queue
    private VBox queueCard() {
        HBox filters = new HBox(6);
        for (String f : new String[]{"All", "Waiting", "Approved", "Distributed", "Rejected"}) {
            ToggleButton t = new ToggleButton(f);
            t.getStyleClass().add("filter-chip");
            t.setToggleGroup(filterGroup);
            t.setUserData(f);
            t.setMinWidth(Region.USE_PREF_SIZE);
            filters.getChildren().add(t);
        }
        filterGroup.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) {
                old.setSelected(true);
                return;
            }
            filtered.setPredicate(predicateFor((String) now.getUserData()));
        });
        filterGroup.getToggles().get(0).setSelected(true);

        TableColumn<RequestSummary, RequestSummary> reqCol = new TableColumn<>("REQUEST");
        reqCol.setPrefWidth(105);
        reqCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        reqCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(RequestSummary r, boolean empty) {
                super.updateItem(r, empty);
                setText(null);
                if (empty || r == null) {
                    setGraphic(null);
                    return;
                }
                Label id = new Label(r.requestId());
                id.getStyleClass().add("feed-title");
                Label when = new Label(r.createdAt() == null ? "" : WHEN.format(r.createdAt()));
                when.getStyleClass().add("feed-time");
                setGraphic(new VBox(1, id, when));
            }
        });
        table.getColumns().add(reqCol);
        table.getColumns().add(Ui.column("PARTNER", 170, r -> partnerNames.getOrDefault(r.partnerId(), r.partnerId())));
        table.getColumns().add(Ui.column("NEEDS", 200, r -> itemNames.getOrDefault(r.itemOrKitId(), r.itemOrKitId())));
        table.getColumns().add(Ui.column("QTY", 55, r -> String.valueOf(r.requestedQuantity())));
        table.getColumns().add(Ui.column("HOMES", 75, r -> String.valueOf(r.householdCount())));
        table.getColumns().add(Ui.pillColumn("URGENCY", 90, r -> Ui.humanize(r.urgency()), RequestsTabView::urgencyTone));
        table.getColumns().add(Ui.pillColumn("STATUS", 105, r -> statusText(r.status()), RequestsTabView::statusTone));
        table.getColumns().add(Ui.column("REVIEW NOTE", 260, r -> Ui.orDash(r.reviewReason())));
        Ui.fit(table, 1, 2, 7);
        table.setFixedCellSize(50);
        table.setPrefHeight(360);
        table.setPlaceholder(new Label("No requests here."));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> updateReviewButtons());
        updateReviewButtons();

        HBox actions = new HBox(8, approveBtn, rejectBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Label pickHint = Ui.hint("Select a waiting request to review it");
        pickHint.setWrapText(false);
        pickHint.setMinWidth(0);
        filters.setMinWidth(Region.USE_PREF_SIZE);
        actions.setMinWidth(Region.USE_PREF_SIZE);
        HBox bar = new HBox(12, filters, Ui.spacer(), pickHint, actions);
        bar.setAlignment(Pos.CENTER_LEFT);

        return Ui.card("Review queue", "Approve requests that check out, or reject them with a reason the partner will see.",
                bar, table);
    }

    private static String statusText(RequestStatus s) {
        return switch (s) {
            case SUBMITTED -> "Waiting";
            case APPROVED -> "Approved";
            case REJECTED -> "Rejected";
            case ALLOCATED -> "Distributed";
            default -> Ui.humanize(s);
        };
    }

    private static Predicate<RequestSummary> predicateFor(String filter) {
        return switch (filter) {
            case "Waiting" -> r -> r.status() == RequestStatus.SUBMITTED;
            case "Approved" -> r -> r.status() == RequestStatus.APPROVED;
            case "Distributed" -> r -> r.status() == RequestStatus.ALLOCATED;
            case "Rejected" -> r -> r.status() == RequestStatus.REJECTED;
            default -> r -> true;
        };
    }

    private void selectFilter(String name) {
        filterGroup.getToggles().stream().filter(t -> name.equals(t.getUserData())).findFirst()
                .ifPresent(t -> t.setSelected(true));
    }

    private void updateReviewButtons() {
        RequestSummary r = table.getSelectionModel().getSelectedItem();
        boolean waiting = r != null && r.status() == RequestStatus.SUBMITTED;
        approveBtn.setDisable(!waiting);
        rejectBtn.setDisable(!waiting);
    }

    private RequestSummary selectedOrThrow() {
        RequestSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) throw new ValidationException("Select a request in the table first.");
        return selected;
    }

    private void approveSelected() {
        RequestSummary selected = selectedOrThrow();
        Ui.ask("Approve " + selected.requestId(), "Approve this request?", "Optional note for the partner", "Approve")
                .ifPresent(note -> Ui.guard(() -> {
                    RequestSummary updated = facade.approveRequest(selected.requestId(), note);
                    refreshAll();
                    Toasts.success(updated.requestId() + " approved", "It's now ready to be distributed.");
                }));
    }

    private void rejectSelected() {
        RequestSummary selected = selectedOrThrow();
        Ui.ask("Reject " + selected.requestId(), "Why is this request being rejected?",
                        "The partner will see this reason", "Reject")
                .ifPresent(reason -> Ui.guard(() -> {
                    if (reason.isBlank()) throw new ValidationException("A reason is needed to reject a request.");
                    RequestSummary updated = facade.rejectRequest(selected.requestId(), reason);
                    refreshAll();
                    Toasts.info(updated.requestId() + " rejected", "Reason: " + updated.reviewReason());
                }));
    }

    // ---------------------------------------------------------------- helpers
    private void refreshAll() {
        partnerNames = facade.listPartners().stream()
                .collect(Collectors.toMap(PartnerOrganization::id, PartnerOrganization::name, (a, b) -> a));
        itemNames = facade.listInventory().stream()
                .collect(Collectors.toMap(InventoryItemSummary::id, InventoryItemSummary::name, (a, b) -> a));

        RequestSummary keep = table.getSelectionModel().getSelectedItem();
        ((javafx.collections.ObservableList<RequestSummary>) filtered.getSource()).setAll(facade.listRequests());
        if (keep != null) {
            filtered.stream().filter(r -> r.requestId().equals(keep.requestId()))
                    .findFirst().ifPresent(r -> table.getSelectionModel().select(r));
        }
        table.refresh();
        updateReviewButtons();

        PartnerOrganization p = partnerBox.getValue();
        partnerBox.setItems(FXCollections.observableArrayList(facade.listPartners()));
        if (p != null) {
            partnerBox.getItems().stream().filter(x -> x.id().equals(p.id())).findFirst().ifPresent(partnerBox::setValue);
        } else if (!partnerBox.getItems().isEmpty()) {
            partnerBox.setValue(partnerBox.getItems().get(0));
        }
        refreshItems();
    }

    private void refreshItems() {
        InventoryItemSummary old = itemBox.getValue();
        RequestCategory cat = categoryBox.getValue();
        List<InventoryItemSummary> items = facade.listInventory().stream()
                .filter(i -> showAllItems.isSelected() || cat == null || cat.name().equalsIgnoreCase(i.category()))
                .toList();
        itemBox.setItems(FXCollections.observableArrayList(items));
        if (old != null) {
            items.stream().filter(i -> i.id().equals(old.id())).findFirst().ifPresent(itemBox::setValue);
        }
        if (itemBox.getValue() == null && !items.isEmpty()) itemBox.setValue(items.get(0));
    }

    private static String urgencyTone(String u) {
        return switch (u) {
            case "Critical" -> "red";
            case "High" -> "amber";
            case "Medium" -> "blue";
            default -> "slate";
        };
    }

    private static String statusTone(String s) {
        return switch (s) {
            case "Waiting" -> "amber";
            case "Approved" -> "green";
            case "Distributed" -> "teal";
            case "Fulfilled" -> "green";
            case "Rejected" -> "red";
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
