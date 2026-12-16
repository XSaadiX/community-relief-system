package com.relief.dispatch.command;
import com.relief.dispatch.DeliveryMission;
import java.time.LocalDateTime;
import java.util.*;
public final class DispatchCommandInvoker {
    private final Deque<DispatchCommand> undoStack = new ArrayDeque<>();
    private final List<String> auditLog = new ArrayList<>();
    public void executeCommand(DispatchCommand command) {
        command.execute(); undoStack.push(command);
        auditLog.add(LocalDateTime.now() + " | " + command.getAuditSummary());
    }
    public boolean undoLast() {
        if (undoStack.isEmpty()) return false;
        DispatchCommand command = undoStack.pop(); command.undo();
        auditLog.add(LocalDateTime.now() + " | UNDO: " + command.getAuditSummary()); return true;
    }
    public Optional<DeliveryMission> peekLastMission() {
        if (undoStack.isEmpty()) return Optional.empty();
        DispatchCommand c = undoStack.peek();
        return c.getTargetMission();
    }
    public List<String> getAuditLog() { return Collections.unmodifiableList(auditLog); }
}
