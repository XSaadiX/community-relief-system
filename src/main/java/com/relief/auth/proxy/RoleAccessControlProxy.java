package com.relief.auth.proxy;

import com.relief.shared.contracts.AuthService;
import com.relief.shared.contracts.ReliefEventPublisher;
import com.relief.shared.enums.Permission;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.UserAccount;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * GoF Pattern #1 — Protection Proxy (Structural, GoF p. 207)
 * Participant: Proxy
 * Owned by Member 1.
 *
 * Intercepts privileged system actions, verifies the active user's permissions,
 * logs both granted and denied access attempts, publishes security alerts on denial,
 * and delegates to RealSubject only when authorized.
 */
public class RoleAccessControlProxy implements ProtectedOperationGateway {
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ProtectedOperationGateway realSubject;
    private final AuthService authService;
    private final ReliefEventPublisher eventPublisher;
    private final List<String> accessAuditLog = new CopyOnWriteArrayList<>();

    public RoleAccessControlProxy(ProtectedOperationGateway realSubject, AuthService authService) {
        this(realSubject, authService, null);
    }

    public RoleAccessControlProxy(ProtectedOperationGateway realSubject,
                                  AuthService authService,
                                  ReliefEventPublisher eventPublisher) {
        this.realSubject = realSubject;
        this.authService = authService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public <T> T executeAuthorized(Permission requiredPermission, String actionName, Supplier<T> operation) {
        UserAccount currentUser = authService.getCurrentUser();
        String timestamp = LocalDateTime.now().format(TS_FORMAT);

        if (currentUser == null) {
            String msg = "DENIED [" + actionName + "]: No user logged in.";
            accessAuditLog.add(timestamp + " - " + msg);
            publishSecurityAlert(msg);
            throw new AccessDeniedException(msg);
        }

        if (!currentUser.hasPermission(requiredPermission)) {
            String msg = "DENIED [" + actionName + "]: User '" + currentUser.getUsername()
                    + "' (" + currentUser.getRole() + ") lacks permission " + requiredPermission;
            accessAuditLog.add(timestamp + " - " + msg);
            publishSecurityAlert(msg);
            throw new AccessDeniedException(msg);
        }

        accessAuditLog.add(timestamp + " - ALLOWED [" + actionName + "] by "
                + currentUser.getUsername() + " (" + currentUser.getRole() + ")");
        return realSubject.executeAuthorized(requiredPermission, actionName, operation);
    }

    public List<String> getAccessAuditLog() {
        return List.copyOf(accessAuditLog);
    }

    private void publishSecurityAlert(String message) {
        if (eventPublisher != null) {
            eventPublisher.publish(ReliefEvent.create(
                    ReliefEventType.ACCOUNT_UPDATED,
                    "RoleAccessControlProxy",
                    null,
                    "SECURITY ALERT - " + message));
        }
    }
}