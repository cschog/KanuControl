package com.kcserver.core.diagnostics;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Request-local TEST diagnostics. No SQL text, parameters, tenant or business data. */
public final class SaveTrace {
    private static final ThreadLocal<SaveTrace> CURRENT = new ThreadLocal<>();
    public final String id;
    private final Map<String, double[]> timings = new LinkedHashMap<>();
    private SaveTrace(String id) { this.id = id; }
    public static SaveTrace begin(String id) {
        SaveTrace trace = new SaveTrace(id); CURRENT.set(trace); return trace;
    }
    public static SaveTrace current() { return CURRENT.get(); }
    public static void clear() { CURRENT.remove(); }
    public void record(String name, long nanos) {
        // Bound memory even for unusual SQL diversity.
        if (!timings.containsKey(name) && timings.size() >= 128) name = "overflow";
        double[] value = timings.computeIfAbsent(name, key -> new double[3]);
        value[0]++; value[1] += nanos / 1_000_000.0;
        value[2] = Math.max(value[2], nanos / 1_000_000.0);
    }
    public Map<String, double[]> timings() { return timings; }
    public static Span span(String name) { return new Span(current(), name); }
    public static final class Span implements AutoCloseable {
        private final SaveTrace trace;
        private final String name;
        private final long start = System.nanoTime();
        private Span(SaveTrace trace, String name) { this.trace = trace; this.name = name; }
        @Override public void close() { if (trace != null) trace.record(name, System.nanoTime() - start); }
    }
    public static <T> T measure(String name, Supplier<T> action) {
        SaveTrace trace = current();
        if (trace == null) return action.get();
        long start = System.nanoTime();
        try { return action.get(); } finally { trace.record(name, System.nanoTime() - start); }
    }
}
