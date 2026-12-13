package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Tab 6 UI — Owned exclusively by Member 6 (Notifications, Escalations & Reporting — Observer & Chain of Responsibility).
 */
public class ReportsTabView extends VBox {
    public ReportsTabView(ReliefCoordinatorFacade facade) {
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 6: Notifications, Shortages & Reports (Member 6 — Observer & Chain of Responsibility)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea reportArea = new TextArea(facade.getInventoryReport());
        reportArea.setEditable(false);
        reportArea.setPrefHeight(420);

        Button invBtn = new Button("Inventory Report");
        invBtn.setOnAction(e -> reportArea.setText(facade.getInventoryReport()));

        Button needsBtn = new Button("Pending Needs Report");
        needsBtn.setOnAction(e -> reportArea.setText(facade.getPendingNeedsReport()));

        Button delivBtn = new Button("Delivery Outcomes Report");
        delivBtn.setOnAction(e -> reportArea.setText(facade.getDeliveryOutcomesReport()));

        // TODO(Member-6): Add live Observer event feed, partner notification panel, and Shortage Escalation demo form.
        getChildren().addAll(header, new HBox(10, invBtn, needsBtn, delivBtn), reportArea);
    }
}
