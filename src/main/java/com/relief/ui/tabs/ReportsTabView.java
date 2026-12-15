
package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.enums.ShortageSeverity;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.ShortageIncident;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class ReportsTabView extends VBox {

    public ReportsTabView(ReliefCoordinatorFacade facade) {

        setSpacing(12);
        setPadding(new Insets(14));

        Label header = new Label(
                "Module 6: Notifications, Shortages & Reports"
        );
        header.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        // ================= REPORTS =================

        Label reportsLabel = new Label("Reports");
        reportsLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea reportArea = new TextArea();
        reportArea.setEditable(false);
        reportArea.setWrapText(true);
        reportArea.setPrefHeight(250);

        Button invBtn = new Button("Inventory Report");
        invBtn.setOnAction(e ->
                showReport(reportArea, facade::getInventoryReport)
        );

        Button needsBtn = new Button("Pending Needs Report");
        needsBtn.setOnAction(e ->
                showReport(reportArea, facade::getPendingNeedsReport)
        );

        Button delivBtn = new Button("Delivery Outcomes Report");
        delivBtn.setOnAction(e ->
                showReport(reportArea, facade::getDeliveryOutcomesReport)
        );

        // Load the first report
        showReport(reportArea, facade::getInventoryReport);

        // ================= OBSERVER EVENT FEED =================

        Label eventsLabel = new Label("Live Observer Event Feed");
        eventsLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea eventFeed = new TextArea();
        eventFeed.setEditable(false);
        eventFeed.setWrapText(true);
        eventFeed.setPrefHeight(160);
        eventFeed.setPromptText("System events will appear here...");

        // Display events that already exist
        for (ReliefEvent event : facade.getEventHistory()) {
            eventFeed.appendText(formatEvent(event) + "\n");
        }

        // Subscribe to future events
        facade.getEventPublisher().subscribe(event ->
                Platform.runLater(() ->
                        eventFeed.appendText(formatEvent(event) + "\n")
                )
        );

        // ================= PARTNER NOTIFICATIONS =================

        Label partnerLabel = new Label("Partner Notifications");
        partnerLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea partnerArea = new TextArea();
        partnerArea.setEditable(false);
        partnerArea.setWrapText(true);
        partnerArea.setPrefHeight(120);

        Button refreshPartnersBtn = new Button("Refresh Partner Notifications");

        refreshPartnersBtn.setOnAction(e -> {
            partnerArea.clear();

            for (String notification : facade.getPartnerNotifications()) {
                partnerArea.appendText(notification + "\n");
            }

            if (partnerArea.getText().isEmpty()) {
                partnerArea.setText("No partner notifications yet.");
            }
        });

        // ================= SHORTAGE ESCALATION =================

        Label shortageLabel = new Label("Shortage Escalation");
        shortageLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextField incidentIdField = new TextField();
        incidentIdField.setPromptText("Incident ID");

        TextField itemIdField = new TextField();
        itemIdField.setPromptText("Item / Kit ID");

        TextField itemNameField = new TextField();
        itemNameField.setPromptText("Item Name");

        TextField deficitField = new TextField();
        deficitField.setPromptText("Deficit Quantity");

        ComboBox<ShortageSeverity> severityBox = new ComboBox<>();
        severityBox.getItems().addAll(ShortageSeverity.values());
        severityBox.setValue(ShortageSeverity.LOW);
        severityBox.setPromptText("Severity");

        TextArea shortageArea = new TextArea();
        shortageArea.setEditable(false);
        shortageArea.setWrapText(true);
        shortageArea.setPrefHeight(150);
        shortageArea.setPromptText("Escalation result and trail will appear here...");

        Button escalateBtn = new Button("Escalate Shortage");

        escalateBtn.setOnAction(e -> {

            try {
                String incidentId = incidentIdField.getText().trim();
                String itemId = itemIdField.getText().trim();
                String itemName = itemNameField.getText().trim();
                String deficitText = deficitField.getText().trim();

                if (incidentId.isEmpty()
                        || itemId.isEmpty()
                        || itemName.isEmpty()
                        || deficitText.isEmpty()) {

                    showAlert(
                            Alert.AlertType.WARNING,
                            "Missing Information",
                            "Please fill in all shortage fields."
                    );
                    return;
                }

                int deficit = Integer.parseInt(deficitText);

                if (deficit <= 0) {
                    showAlert(
                            Alert.AlertType.WARNING,
                            "Invalid Quantity",
                            "Deficit quantity must be greater than zero."
                    );
                    return;
                }

                ShortageIncident incident = new ShortageIncident(
                        incidentId,
                        itemId,
                        itemName,
                        deficit,
                        severityBox.getValue()
                );

                // The Facade checks ESCALATE_SHORTAGE permission
                ShortageIncident result = facade.escalateShortage(incident);

                StringBuilder output = new StringBuilder();

                output.append("=== SHORTAGE ESCALATION RESULT ===\n");
                output.append("Incident ID: ").append(result.getIncidentId()).append("\n");
                output.append("Item: ").append(result.getItemName()).append("\n");
                output.append("Severity: ").append(result.getSeverity()).append("\n");
                output.append("Resolved: ").append(result.isResolved()).append("\n");
                output.append("Handled By: ").append(result.getHandledBy()).append("\n");

                output.append("\n--- ESCALATION TRAIL ---\n");

                for (String entry : result.getEscalationTrail()) {
                    output.append(entry).append("\n");
                }

                shortageArea.setText(output.toString());

                // Refresh partner notifications
                refreshPartnersBtn.fire();

                // Clear input fields
                incidentIdField.clear();
                itemIdField.clear();
                itemNameField.clear();
                deficitField.clear();

            } catch (NumberFormatException ex) {

                showAlert(
                        Alert.AlertType.ERROR,
                        "Invalid Quantity",
                        "Please enter a valid whole number."
                );

            } catch (RuntimeException ex) {

                showAlert(
                        Alert.AlertType.ERROR,
                        "Escalation Failed",
                        ex.getMessage() == null
                                ? "The operation could not be completed."
                                : ex.getMessage()
                );
            }
        });

        // ================= LAYOUT =================

        getChildren().addAll(
                header,

                reportsLabel,
                new HBox(10, invBtn, needsBtn, delivBtn),
                reportArea,

                eventsLabel,
                eventFeed,

                partnerLabel,
                refreshPartnersBtn,
                partnerArea,

                shortageLabel,
                new HBox(10, incidentIdField, itemIdField),
                new HBox(10, itemNameField, deficitField, severityBox),
                escalateBtn,
                shortageArea
        );
    }

    private void showReport(TextArea area, java.util.function.Supplier<String> reportSupplier) {
        try {
            area.setText(reportSupplier.get());
        } catch (RuntimeException ex) {
            area.setText("Unable to load report: " + ex.getMessage());
        }
    }

    private static String formatEvent(ReliefEvent event) {
        return "[" + event.timestamp() + "] "
                + event.type()
                + " | Partner: " + event.partnerId()
                + " | " + event.message();
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
