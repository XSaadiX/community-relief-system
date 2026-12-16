package com.relief.requests.adapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Adaptee #2 - simulates an external agency API that returns nested JSON with its own key names
 * (orgCode, aidType, priority, families, sku, units, remarks). Uses Gson.
 * Owned by Member 3.
 */
public class ExternalJsonAgencyFeed {

    /** Returns the "records" array from {"agency": "...", "records": [ ... ]}. */
    public JsonArray extractAgencyRecords(String jsonText) {
        JsonElement root = JsonParser.parseString(jsonText == null ? "" : jsonText);
        if (!root.isJsonObject()) {
            throw new JsonParseException("Top-level JSON value must be an object with a 'records' array.");
        }
        JsonObject obj = root.getAsJsonObject();
        if (!obj.has("records") || !obj.get("records").isJsonArray()) {
            throw new JsonParseException("Missing 'records' array in agency JSON.");
        }
        return obj.getAsJsonArray("records");
    }
}
