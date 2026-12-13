package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/**
 * Tab 2 UI — Owned exclusively by Member 2 (Donations, Inventory & Aid Kits — Composite & Builder).
 */
public class InventoryTabView extends VBox {
    public InventoryTabView(ReliefCoordinatorFacade facade) {
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 2: Donations, Inventory & Aid Kits (Member 2 — Composite & Builder)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea treeArea = new TextArea(facade.renderInventoryTree());
        treeArea.setEditable(false);
        treeArea.setPrefHeight(420);

        Button refreshBtn = new Button("Refresh Composite Tree");
        refreshBtn.setOnAction(e -> treeArea.setText(facade.renderInventoryTree()));

        // TODO(Member-2): Add donation intake form, Builder preset kit buttons, custom kit assembler, and expiration alerts.
        getChildren().addAll(header, refreshBtn, treeArea);
    }
}
