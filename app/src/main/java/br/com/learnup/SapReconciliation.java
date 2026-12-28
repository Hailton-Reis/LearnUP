package br.com.learnup;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class SapReconciliation {
    record Order(String id, int amount) {}
    record Result(int rows, int total, int repeatedRows) {}

    static final List<Order> FIRST = java.util.Arrays.asList(
        new Order("000123", 120), new Order("000124", 85));
    static final List<Order> SECOND = java.util.Arrays.asList(
        new Order("000124", 85), new Order("000125", 140));
    static final int SOURCE_COUNT = 3;
    static final int SOURCE_TOTAL = 345;

    static Result reconcile(boolean includeFirst, boolean includeSecond, boolean removeRepeated) {
        Map<String, Order> unique = new LinkedHashMap<>();
        int rows = 0;
        int total = 0;
        for (List<Order> orders : java.util.Arrays.asList(
            includeFirst ? FIRST : java.util.Collections.<Order>emptyList(),
            includeSecond ? SECOND : java.util.Collections.<Order>emptyList())) {
            for (Order order : orders) {
                Order original = unique.putIfAbsent(order.id(), order);
                if (original != null && original.amount() != order.amount()) {
                    throw new IllegalStateException("Repeated order has a different amount");
                }
                rows++;
                total += order.amount();
            }
        }
        int duplicates = rows - unique.size();
        if (removeRepeated) {
            rows = unique.size();
            total = 0;
            for (Order order : unique.values()) total += order.amount();
        }
        return new Result(rows, total, duplicates);
    }

    private SapReconciliation() {}
}
