package com.nsawam.cannery.record;

/** A normal run whose cases can be shipped. */
public record StandardRun(String productionLine, String runId, long cases) implements ProductionRecord {
}
