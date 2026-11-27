package com.household.budget;
public class VersionConflictException extends RuntimeException {
    public final long expected, actual;
    public VersionConflictException(long expected, long actual) {
        super("Stale expense version: expected " + expected + ", actual " + actual);
        this.expected=expected; this.actual=actual;
    }
}
