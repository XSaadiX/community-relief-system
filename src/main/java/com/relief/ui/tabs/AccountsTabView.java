package com.relief.ui.tabs;

import com.relief.facade.ReliefCoordinatorFacade;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

/**
 * Tab 1 UI — Owned exclusively by Member 1 (Accounts, Partners, Volunteer Roles & Proxy Access Log).
 */
public class AccountsTabView extends VBox {
    public AccountsTabView(ReliefCoordinatorFacade facade) {
        setSpacing(10);
        setPadding(new Insets(14));

        Label header = new Label("Module 1: Accounts, Partners & Volunteer Roles (Member 1 — Proxy & Facade)");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        TextArea preview = new TextArea();
        preview.setEditable(false);
        preview.setPrefHeight(420);
        StringBuilder sb = new StringBuilder("Loaded Fictional Accounts:\n");
        facade.listAccounts().forEach(a -> sb.append(" - ").append(a).append("\n"));
        sb.append("\nLoaded Partner Organizations:\n");
        facade.listPartners().forEach(p -> sb.append(" - ").append(p).append("\n"));
        sb.append("\nLoaded Volunteers:\n");
        facade.listVolunteers().forEach(v -> sb.append(" - ").append(v).append("\n"));
        sb.append("\nTODO(Member-1): Replace with interactive TableViews, registration forms, and Protection Proxy access-denial demo.");
        preview.setText(sb.toString());

        getChildren().addAll(header, preview);
    }
}
