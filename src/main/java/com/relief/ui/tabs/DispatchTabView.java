package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/**
 * Tab 5 UI — Owned exclusively by Member 5 (Volunteer Dispatch & Delivery — Command & State).
 */
public class DispatchTabView extends VBox {
    public DispatchTabView(ReliefCoordinatorFacade facade) {
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 5: Volunteer Dispatch & Delivery (Member 5 — Command & State)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea area = new TextArea(
                "Delivery Missions & Auditable Command Log will appear here.\n\n"
                + "TODO(Member-5): Add mission TableView, volunteer picker, action buttons "
                + "(Assign / Schedule Pickup / Start Transit / Confirm Handoff / Report Failure / Retry / Cancel / Undo Last Command), "
                + "and live Command Audit Log panel.");
        area.setEditable(false);
        area.setPrefHeight(420);

        getChildren().addAll(header, area);
    }
}
