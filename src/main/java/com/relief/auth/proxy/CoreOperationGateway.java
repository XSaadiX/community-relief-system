package com.relief.auth.proxy;

import com.relief.shared.enums.Permission;

import java.util.function.Supplier;

/**
 * GoF Pattern #1 — Protection Proxy (Structural, GoF p. 207)
 * Participant: RealSubject
 * Owned by Member 1.
 */
public class CoreOperationGateway implements ProtectedOperationGateway {
    @Override
    public <T> T executeAuthorized(Permission requiredPermission, String actionName, Supplier<T> operation) {
        return operation.get();
    }
}
