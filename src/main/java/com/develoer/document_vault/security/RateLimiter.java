package com.develoer.document_vault.security;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/** Simple in-memory sliding window limiter. Fine for one server; use Redis if you scale out. */
public class RateLimiter {

    private final int maxRequests;
    private final long windowMillis;
    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RateLimiter(int maxRequests, long windowMillis) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
    }

    public boolean allow(String key) {
        return allow(key, System.currentTimeMillis());
    }

    public boolean allow(String key, long nowMillis) {
        if (hits.size() > 50_000) {
            hits.clear(); // crude memory cap so the map cannot grow forever
        }
        Deque<Long> queue = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && nowMillis - queue.peekFirst() >= windowMillis) {
                queue.pollFirst();
            }
            if (queue.size() >= maxRequests) {
                return false;
            }
            queue.addLast(nowMillis);
            return true;
        }
    }
}
