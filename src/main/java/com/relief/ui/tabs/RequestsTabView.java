package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/**
 * Tab 3 UI — Owned exclusively by Member 3 (Assistance Requests & Partner Import — Factory Method & Adapter).
 */
public class RequestsTabView extends VBox {
    public RequestsTabView(ReliefCoordinatorFacade facade) {
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 3: Assistance Requests & Verification (Member 3 — Factory Method & Adapter)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea listArea = new TextArea();
        listArea.setEditable(false);
        listArea.setPrefHeight(420);
        StringBuilder sb = new StringBuilder("Seeded Assistance Requests:\n");
        facade.listRequests().forEach(r -> sb.append(" - ").append(r).append("\n"));
        sb.append("\nTODO(Member-3): Add request creation form (Food/Hygiene/Shelter), CSV/JSON/PIPE import buttons, and Approve/Reject actions.");
        listArea.setText(sb.toString());

        getChildren().addAll(header, listArea);
    }
}
