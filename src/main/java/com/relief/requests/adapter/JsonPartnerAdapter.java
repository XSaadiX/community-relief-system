package com.relief.requests.adapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.RequestIntakeDTO;

import java.util.ArrayList;
import java.util.List;

/**
 * GoF Pattern #6 - Adapter (Structural, GoF p. 139)
 * Participant: Adapter (object adapter, wraps ExternalJsonAgencyFeed).
 * Maps external keys orgCode/aidType/priority/families/sku/units/remarks to the canonical DTO.
 * Owned by Member 3.
 */
public class JsonPartnerAdapter implements PartnerRequestImporter {
    private final ExternalJsonAgencyFeed adaptee;

    public JsonPartnerAdapter() {
        this(new ExternalJsonAgencyFeed());
    }

    public JsonPartnerAdapter(ExternalJsonAgencyFeed adaptee) {
        this.adaptee = adaptee;
    }

    @Override
    public String getSupportedFormat() {
        return "JSON";
    }

    @Override
    public List<RequestIntakeDTO> importRequests(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new ValidationException("JSON payload is empty.");
        }
        JsonArray records;
        try {
            records = adaptee.extractAgencyRecords(rawPayload);
        } catch (JsonParseException | IllegalStateException e) {
            throw new ValidationException("Malformed JSON payload: " + e.getMessage());
        }
        List<RequestIntakeDTO> result = new ArrayList<>();
        int index = 1;
        for (JsonElement element : records) {
            String where = "JSON record " + index++;
            if (!element.isJsonObject()) {
                throw new ValidationException(where + ": record must be a JSON object.");
            }
            JsonObject o = element.getAsJsonObject();
            result.add(new RequestIntakeDTO(
                    ImportParsing.required(text(o, "orgCode"), "orgCode", where),
                    ImportParsing.category(text(o, "aidType"), where),
                    ImportParsing.urgency(text(o, "priority"), where),
                    ImportParsing.positiveInt(text(o, "families"), "families", where),
                    ImportParsing.required(text(o, "sku"), "sku", where),
                    ImportParsing.positiveInt(text(o, "units"), "units", where),
                    o.has("remarks") && !o.get("remarks").isJsonNull() ? o.get("remarks").getAsString() : "",
                    "JSON"));
        }
        if (result.isEmpty()) {
            throw new ValidationException("JSON payload contains no records.");
        }
        return result;
    }

    private String text(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return (e == null || e.isJsonNull()) ? null : e.getAsString();
    }
}
