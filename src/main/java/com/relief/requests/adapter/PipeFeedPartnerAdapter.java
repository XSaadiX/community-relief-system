package com.relief.requests.adapter;

import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.RequestIntakeDTO;

import java.util.ArrayList;
import java.util.List;

/**
 * GoF Pattern #6 - Adapter (Structural, GoF p. 139)
 * Participant: Adapter (object adapter, wraps PipeDelimitedPartnerFeed).
 * Line layout: PARTNER|CATEGORY|URGENCY|HOUSEHOLDS|ITEM_OR_KIT|QTY|NOTES
 * Owned by Member 3.
 */
public class PipeFeedPartnerAdapter implements PartnerRequestImporter {
    private final PipeDelimitedPartnerFeed adaptee;

    public PipeFeedPartnerAdapter() {
        this(new PipeDelimitedPartnerFeed());
    }

    public PipeFeedPartnerAdapter(PipeDelimitedPartnerFeed adaptee) {
        this.adaptee = adaptee;
    }

    @Override
    public String getSupportedFormat() {
        return "PIPE";
    }

    @Override
    public List<RequestIntakeDTO> importRequests(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new ValidationException("PIPE payload is empty.");
        }
        List<String> lines = adaptee.splitPipeLines(rawPayload);
        List<RequestIntakeDTO> result = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String where = "PIPE line " + (i + 1);
            String[] cells = lines.get(i).split("\\|", 7); // limit 7 keeps any '|' inside the notes
            if (cells.length < 6) {
                throw new ValidationException(where + ": expected at least 6 fields but found " + cells.length + ".");
            }
            result.add(new RequestIntakeDTO(
                    ImportParsing.required(cells[0], "partner id", where),
                    ImportParsing.category(cells[1], where),
                    ImportParsing.urgency(cells[2], where),
                    ImportParsing.positiveInt(cells[3], "households", where),
                    ImportParsing.required(cells[4], "item/kit id", where),
                    ImportParsing.positiveInt(cells[5], "quantity", where),
                    cells.length > 6 ? cells[6].trim() : "",
                    "PIPE"));
        }
        if (result.isEmpty()) {
            throw new ValidationException("PIPE payload contains no records.");
        }
        return result;
    }
}
