package com.relief.requests.adapter;

import com.relief.shared.model.RequestIntakeDTO;

import java.util.List;

/**
 * GoF Pattern #6 — Adapter (Structural, GoF p. 139)
 * Participant: Target
 * Owned by Member 3.
 *
 * Translates heterogeneous external partner formats into canonical RequestIntakeDTO lists.
 * TODO(Member-3): Implement Adaptees + Adapters:
 *  - CsvPartnerAdapter (adapts LegacyCsvPartnerFeed)
 *  - JsonPartnerAdapter (adapts ExternalJsonAgencyFeed via Gson)
 *  - PipeFeedPartnerAdapter (adapts PipeDelimitedPartnerFeed)
 */
public interface PartnerRequestImporter {
    String getSupportedFormat();
    List<RequestIntakeDTO> importRequests(String rawPayload);
}
