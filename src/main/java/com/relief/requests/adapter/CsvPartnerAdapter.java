package com.relief.requests.adapter;

import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.RequestIntakeDTO;

import java.util.ArrayList;
import java.util.List;

/**
 * GoF Pattern #6 - Adapter (Structural, GoF p. 139)
 * Participant: Adapter (object adapter, wraps LegacyCsvPartnerFeed).
 * Expected columns: partner_id,category,urgency,households,item_or_kit,qty,notes
 * Owned by Member 3.
 */
public class CsvPartnerAdapter implements PartnerRequestImporter {
    private final LegacyCsvPartnerFeed adaptee;

    public CsvPartnerAdapter() {
        this(new LegacyCsvPartnerFeed());
    }

    public CsvPartnerAdapter(LegacyCsvPartnerFeed adaptee) {
        this.adaptee = adaptee;
    }

    @Override
    public String getSupportedFormat() {
        return "CSV";
    }

    @Override
    public List<RequestIntakeDTO> importRequests(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new ValidationException("CSV payload is empty.");
        }
        List<String[]> rows = adaptee.readCsvRows(rawPayload);
        List<RequestIntakeDTO> result = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            String[] cells = rows.get(i);
            if (i == 0 && cells[0].equalsIgnoreCase("partner_id")) {
                continue; // header row
            }
            String where = "CSV line " + (i + 1);
            if (cells.length < 6) {
                throw new ValidationException(where + ": expected at least 6 columns but found " + cells.length + ".");
            }
            result.add(new RequestIntakeDTO(
                    ImportParsing.required(cells[0], "partner_id", where),
                    ImportParsing.category(cells[1], where),
                    ImportParsing.urgency(cells[2], where),
                    ImportParsing.positiveInt(cells[3], "households", where),
                    ImportParsing.required(cells[4], "item_or_kit", where),
                    ImportParsing.positiveInt(cells[5], "qty", where),
                    cells.length > 6 ? cells[6] : "",
                    "CSV"));
        }
        if (result.isEmpty()) {
            throw new ValidationException("CSV payload contains no data rows.");
        }
        return result;
    }
}
