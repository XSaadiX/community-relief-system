package com.relief.auth.proxy;

import com.relief.shared.contracts.AuthService;
import com.relief.shared.enums.Permission;
import com.relief.shared.exceptions.AccessDeniedException;
import com.relief.shared.model.UserAccount;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * GoF Pattern #1 — Protection Proxy (Structural, GoF p. 207)
 * Participant: Proxy
 * Owned by Member 1.
 *
 * Intercepts privileged system actions, verifies the active user's permissions,
 * logs both granted and denied access attempts, and delegates to RealSubject only when authorized.
 */
public class RoleAccessControlProxy implements ProtectedOperationGateway {
    private final ProtectedOperationGateway realSubject;
    private final AuthService authService;
    private final List<String> accessAuditLog = new ArrayList<>();

    public RoleAccessControlProxy(ProtectedOperationGateway realSubject, AuthService authService) {
        this.realSubject = realSubject;
        this.authService = authService;
    }

    @Override
    public <T> T executeAuthorized(Permission requiredPermission, String actionName, Supplier<T> operation) {
        UserAccount currentUser = authService.getCurrentUser();
        if (currentUser == null) {
            String msg = "DENIED [" + actionName + "]: No user logged in.";
            accessAuditLog.add(LocalDateTime.now() + " - " + msg);
            throw new AccessDeniedException(msg);
        }
        if (!currentUser.hasPermission(requiredPermission)) {
            String msg = "DENIED [" + actionName + "]: User '" + currentUser.getUsername()
                    + "' (" + currentUser.getRole() + ") lacks permission " + requiredPermission;
            accessAuditLog.add(LocalDateTime.now() + " - " + msg);
            throw new AccessDeniedException(msg);
        }

        // TODO(Member-1): Optionally publish security audit events to ReliefEventPublisher on denied attempts.
        accessAuditLog.add(LocalDateTime.now() + " - ALLOWED [" + actionName + "] by "
                + currentUser.getUsername() + " (" + currentUser.getRole() + ")");
        return realSubject.executeAuthorized(requiredPermission, actionName, operation);
    }

    public List<String> getAccessAuditLog() {
        return Collections.unmodifiableList(accessAuditLog);
    }
}
