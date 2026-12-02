package com.nsawam.cannery.record;

/**
 * One production run from a shift log.
 *
 * <p>The interface is sealed so the compiler knows every kind of run. A {@code switch}
 * over a record with no {@code default} branch must handle each permitted type, so
 * adding a new kind of run here makes every such switch fail to compile until it is
 * handled.
 */
public sealed interface ProductionRecord permits StandardRun, QualityHoldRun {

    String productionLine();

    String runId();

    long cases();
}
