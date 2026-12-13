package com.shopsphere.model;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Session data contains only product IDs and quantities, never trusted prices. */
public final class Cart implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    public static final int MAX_DISTINCT_ITEMS = 25;
    public static final int MAX_QUANTITY = 99;
    private long revision;
    private final Map<Long, Integer> quantities = new LinkedHashMap<>();

    public synchronized Map<Long, Integer> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(quantities));
    }
    public synchronized long getRevision() { return revision; }
    public synchronized int getTotalQuantity() {
        return quantities.values().stream().mapToInt(Integer::intValue).sum();
    }
    public synchronized void put(long productId, int quantity) {
        if (productId <= 0 || quantity < 1 || quantity > MAX_QUANTITY)
            throw new IllegalArgumentException("Choose a quantity between 1 and " + MAX_QUANTITY + ".");
        if (!quantities.containsKey(productId) && quantities.size() >= MAX_DISTINCT_ITEMS)
            throw new IllegalArgumentException("Your cart can hold up to " + MAX_DISTINCT_ITEMS + " different products.");
        if (!Integer.valueOf(quantity).equals(quantities.put(productId, quantity))) revision++;
    }
    public synchronized void remove(long productId) { if (quantities.remove(productId) != null) revision++; }
    public synchronized void clear() { if (!quantities.isEmpty()) { quantities.clear(); revision++; } }

    /** Commit a successfully refreshed cart in one step, after all database reads succeed. */
    public synchronized void replace(Map<Long, Integer> refreshed) {
        if (refreshed.size() > MAX_DISTINCT_ITEMS || refreshed.entrySet().stream().anyMatch(e -> e.getKey() <= 0 || e.getValue() < 1 || e.getValue() > MAX_QUANTITY))
            throw new IllegalArgumentException("Invalid cart contents.");
        if (!quantities.equals(refreshed)) {
            quantities.clear();
            quantities.putAll(refreshed);
            revision++;
        }
    }
}
