package com.relief.ui.kit;

import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.model.ReliefEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Plain-language names, colours and icons for system events. */
public final class Events {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private Events() {
    }

    public static String title(ReliefEvent e) {
        ReliefEventType t = e.type();
        if (t == null) {
            return "Update";
        }
        return switch (t) {
            case ACCOUNT_UPDATED -> e.message() != null && e.message().startsWith("DENIED")
                    ? "Action blocked" : "Account updated";
            case DONATION_RECORDED -> "Donation received";
            case KIT_ASSEMBLED -> "Aid kit ready";
            case STOCK_LOW -> "Low stock";
            case REQUEST_SUBMITTED -> "New request";
            case REQUEST_APPROVED -> "Request approved";
            case REQUEST_REJECTED -> "Request rejected";
            case ALLOCATION_COMMITTED -> "Aid distributed";
            case ALLOCATION_ROLLED_BACK -> "Distribution undone";
            case DISPATCH_UPDATED -> "Delivery update";
            default -> Ui.humanize(t.name());
        };
    }

    public static String tone(ReliefEvent e) {
        ReliefEventType t = e.type();
        if (t == null) {
            return "slate";
        }
        return switch (t) {
            case DONATION_RECORDED, KIT_ASSEMBLED, REQUEST_APPROVED, ALLOCATION_COMMITTED -> "teal";
            case STOCK_LOW, ALLOCATION_ROLLED_BACK -> "amber";
            case REQUEST_REJECTED -> "red";
            case ACCOUNT_UPDATED -> e.message() != null && e.message().startsWith("DENIED") ? "red" : "violet";
            case REQUEST_SUBMITTED, DISPATCH_UPDATED -> "blue";
            default -> t.name().contains("SHORTAGE") ? "orange" : "slate";
        };
    }

    public static String icon(ReliefEvent e) {
        ReliefEventType t = e.type();
        if (t == null) {
            return Icons.INFO;
        }
        return switch (t) {
            case DONATION_RECORDED, KIT_ASSEMBLED -> Icons.INVENTORY;
            case STOCK_LOW -> Icons.WARNING;
            case REQUEST_SUBMITTED, REQUEST_APPROVED, REQUEST_REJECTED -> Icons.REQUESTS;
            case ALLOCATION_COMMITTED, ALLOCATION_ROLLED_BACK -> Icons.ALLOCATE;
            case DISPATCH_UPDATED -> Icons.TRUCK;
            case ACCOUNT_UPDATED -> e.message() != null && e.message().startsWith("DENIED") ? Icons.LOCK : Icons.PERSON;
            default -> t.name().contains("SHORTAGE") ? Icons.WARNING : Icons.BELL;
        };
    }

    public static String when(LocalDateTime time) {
        if (time == null) {
            return "";
        }
        long s = Duration.between(time, LocalDateTime.now()).getSeconds();
        if (s < 45) {
            return "just now";
        }
        if (s < 3600) {
            return (s / 60 == 0 ? 1 : s / 60) + " min ago";
        }
        return TIME.format(time);
    }

    private static final java.util.regex.Pattern COMMAND = java.util.regex.Pattern.compile(
            "^(UNDO: )?(\\w+?)Command (\\S+)(?: \u2014 (.*))?$");
    private static final java.util.regex.Pattern CREATED = java.util.regex.Pattern.compile(
            "^Created mission (\\S+) for allocation (\\S+)$");
    private static final DateTimeFormatter PICKUP = DateTimeFormatter.ofPattern("d MMM, HH:mm");

    /** Rewrites the delivery system's technical notes in plain words; other text is returned unchanged. */
    public static String plain(String message) {
        if (message == null) {
            return "";
        }
        java.util.regex.Matcher created = CREATED.matcher(message);
        if (created.matches()) {
            return "Delivery " + created.group(1) + " created";
        }
        java.util.regex.Matcher m = COMMAND.matcher(message);
        if (!m.matches()) {
            return message;
        }
        String action = switch (m.group(2)) {
            case "AssignVolunteer" -> "Volunteer assigned";
            case "SchedulePickup" -> "Pickup scheduled";
            case "StartTransit" -> "On the way";
            case "ConfirmHandoff" -> "Delivered";
            case "ReportDeliveryFailure" -> "Problem reported";
            case "RetryDispatch" -> "Trying again";
            case "CancelDispatch" -> "Cancelled";
            default -> Ui.humanize(m.group(2).replaceAll("([a-z])([A-Z])", "$1_$2"));
        };
        String detail = m.group(4) == null ? "" : m.group(4);
        if (detail.startsWith("volunteer=")) {
            detail = "volunteer " + detail.substring(10);
        } else if (detail.startsWith("recipient=")) {
            detail = "received by " + detail.substring(10);
        } else if (detail.startsWith("pickup=")) {
            try {
                detail = "pickup " + PICKUP.format(LocalDateTime.parse(detail.substring(7)));
            } catch (RuntimeException ex) {
                detail = "pickup " + detail.substring(7);
            }
        }
        return (m.group(1) != null ? "Undone: " + action.toLowerCase() : action) + " \u00b7 " + m.group(3)
                + (detail.isBlank() ? "" : " \u00b7 " + detail);
    }

    /** One row of an activity feed: icon, title, message and time. */
    public static HBox feedRow(ReliefEvent e) {
        Label title = new Label(title(e));
        title.getStyleClass().add("feed-title");
        String who = e.partnerId() == null ? "" : "  ·  " + e.partnerId();
        Label time = new Label(when(e.timestamp()) + who);
        time.getStyleClass().add("feed-time");
        HBox top = new HBox(8, title, Ui.spacer(), time);
        top.setAlignment(Pos.CENTER_LEFT);
        Label text = new Label(plain(e.message()));
        text.getStyleClass().add("feed-text");
        text.setWrapText(true);
        VBox body = new VBox(2, top, text);
        HBox.setHgrow(body, Priority.ALWAYS);
        HBox row = new HBox(12, new Ui.StackPaneBadge(Ui.icon(icon(e), 16, "feed-icon"), tone(e)), body);
        row.getStyleClass().add("feed-item");
        row.setAlignment(Pos.TOP_LEFT);
        return row;
    }
}
