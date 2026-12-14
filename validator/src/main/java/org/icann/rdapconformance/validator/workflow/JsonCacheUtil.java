package org.icann.rdapconformance.validator.workflow;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;

/**
 * Utility class for caching parsed JSON trees to avoid repeated parsing of the same content.
 * This is particularly useful during validation where the same RDAP response may be parsed
 * multiple times by different validators.
 * 
 * The cache is thread-safe and uses a simple eviction policy to prevent memory leaks.
 */
public class JsonCacheUtil {

    private static final Map<String, JsonNode> jsonNodeCache = new ConcurrentHashMap<>(16, 0.75f, 1);

    // Maximum cache size to prevent memory issues
    private static final int MAX_CACHE_SIZE = 100;
    /**
     * Jackson 3 tree for the given content (object or array root), cached by content.
     * Parsing rejects duplicate keys. The returned tree is shared: callers must not mutate it.
     */
    public static JsonNode getCachedJsonNode(String content) {
        if (content == null || content.isEmpty()) {
            throw new RdapJsonException("Content cannot be null or empty");
        }
        String contentHash = content.length() + "_" + content.hashCode();
        JsonNode cached = jsonNodeCache.get(contentHash);
        if (cached != null) {
            return cached;
        }
        // Evict before computeIfAbsent: ConcurrentHashMap forbids modifying the map from inside
        // the mapping function (it can drop the new entry or deadlock across bins).
        if (jsonNodeCache.size() >= MAX_CACHE_SIZE) {
            jsonNodeCache.keySet().stream()
                .limit(MAX_CACHE_SIZE / 5)
                .toList()
                .forEach(jsonNodeCache::remove);
        }
        return jsonNodeCache.computeIfAbsent(contentHash, key -> RdapJson.parse(content));
    }

    public static synchronized void clearJsonNodeCache() {
        jsonNodeCache.clear();
    }

    /**
     * Clears all JSON caches.
     * Synchronized to ensure thread safety during parallel test execution.
     */
    public static synchronized void clearAllCaches() {
        clearJsonNodeCache();
    }

    /**
     * Gets the current size of the JSON tree cache.
     */
    public static int getJsonNodeCacheSize() {
        return jsonNodeCache.size();
    }
}