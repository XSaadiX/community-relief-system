package com.relief.requests.adapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptee #1 - simulates a legacy partner system that only knows how to produce raw CSV rows.
 * Its API (readCsvRows) is incompatible with PartnerRequestImporter, which is why we need an Adapter.
 * Owned by Member 3.
 */
public class LegacyCsvPartnerFeed {

    /** Splits CSV text into rows of cells (quote-aware). The header row, if any, is returned too. */
    public List<String[]> readCsvRows(String csvText) {
        List<String[]> rows = new ArrayList<>();
        if (csvText == null) {
            return rows;
        }
        for (String line : csvText.split("\\R")) {
            if (!line.isBlank()) {
                rows.add(splitLine(line));
            }
        }
        return rows;
    }

    private String[] splitLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                cells.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString().trim());
        return cells.toArray(new String[0]);
    }
}
