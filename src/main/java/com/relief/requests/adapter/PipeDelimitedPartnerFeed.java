package com.relief.requests.adapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptee #3 - simulates a mainframe-style partner feed that sends one pipe-delimited record per line.
 * Owned by Member 3.
 */
public class PipeDelimitedPartnerFeed {

    /** Splits the raw text into non-blank lines (each line is still one pipe-delimited record). */
    public List<String> splitPipeLines(String rawText) {
        List<String> lines = new ArrayList<>();
        if (rawText == null) {
            return lines;
        }
        for (String line : rawText.split("\\R")) {
            if (!line.isBlank()) {
                lines.add(line.trim());
            }
        }
        return lines;
    }
}
