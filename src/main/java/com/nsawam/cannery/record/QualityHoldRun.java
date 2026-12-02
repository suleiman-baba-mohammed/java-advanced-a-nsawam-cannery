package com.nsawam.cannery.record;

/** A run held for quality checks. Its cases cannot be shipped yet. */
public record QualityHoldRun(String productionLine, String runId, long cases) implements ProductionRecord {
}
