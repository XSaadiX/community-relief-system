package com.relief.shared.model;

/**
 * Represents a fictional partner organization in the relief network.
 */
public record PartnerOrganization(
        String id,
        String name,
        String contactEmail,
        String preferredFormat,
        boolean verified
) {
    @Override
    public String toString() {
        return name + " [" + id + "] (" + preferredFormat + ")";
    }
}
