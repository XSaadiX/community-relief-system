package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import com.relief.shared.model.AllocationPlan;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Tab 4 UI — Owned exclusively by Member 4 (Allocation & Reservation Policies — Strategy & Memento).
 */
public class AllocationTabView extends VBox {
    public AllocationTabView(ReliefCoordinatorFacade facade) {
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 4: Allocation & Reservation Policies (Member 4 — Strategy & Memento)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea output = new TextArea("Click 'Compare Strategies' to simulate FIFO / Urgency-First / Fair-Share.");
        output.setEditable(false);
        output.setPrefHeight(420);

        Button compareBtn = new Button("Compare Strategies");
        compareBtn.setOnAction(e -> {
            StringBuilder sb = new StringBuilder();
            for (AllocationPlan plan : facade.compareAllocationStrategies()) {
                sb.append("Strategy: ").append(plan.strategyName())
                  .append(" | Allocated: ").append(plan.totalAllocated()).append("/").append(plan.totalRequested())
                  .append(String.format(" (%.1f%%)%n", plan.fulfillmentRatePercent()));
            }
            output.setText(sb.toString());
        });

        Button rollbackBtn = new Button("Rollback Last Allocation (Memento)");
        rollbackBtn.setOnAction(e -> output.appendText("\nRollback executed: " + facade.rollbackLastAllocation()));

        // TODO(Member-4): Add side-by-side comparison TableView, strategy dropdown, Commit button, and Memento history indicator.
        getChildren().addAll(header, new HBox(10, compareBtn, rollbackBtn), output);
    }
}
