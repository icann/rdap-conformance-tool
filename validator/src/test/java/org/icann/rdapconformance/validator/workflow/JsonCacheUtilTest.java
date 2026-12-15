package org.icann.rdapconformance.validator.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.icann.rdapconformance.validator.json.RdapJsonException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

public class JsonCacheUtilTest {

  @BeforeEach
  public void setUp() {
    // Clear cache before each test to ensure test isolation
    // This is critical for parallel test execution on build servers
    // Use retry logic to handle race conditions with parallel threads
    for (int i = 0; i < 3; i++) {
      JsonCacheUtil.clearAllCaches();
      
      // Small delay to let other threads finish any pending cache operations
      try {
        Thread.sleep(10);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        break;
      }
      
      // Check if caches are actually cleared
      if (JsonCacheUtil.getJsonNodeCacheSize() == 0) {
        return; // Success - caches are clear
      }
    }
    
    // If we get here, there's a persistent race condition
    // Log the issue but don't fail - let the individual tests handle cache pollution
    System.err.println("Warning: Unable to clear caches due to race condition. " +
                      "JsonNode cache size: " + JsonCacheUtil.getJsonNodeCacheSize());
  }

  @AfterEach
  public void tearDown() {
    // Clear cache after each test
    JsonCacheUtil.clearAllCaches();
  }

  @Test
  public void testGetCachedJsonNodeReturnsSameInstance() {
    String json = "{\"key\":\"value\",\"number\":123}";

    JsonNode node1 = JsonCacheUtil.getCachedJsonNode(json);
    JsonNode node2 = JsonCacheUtil.getCachedJsonNode(json);

    assertThat(node1).isSameAs(node2);
    assertThat(node1.get("key").asString()).isEqualTo("value");
    assertThat(JsonCacheUtil.getCachedJsonNode("[1,2]").isArray()).isTrue();
    assertThatThrownBy(() -> JsonCacheUtil.getCachedJsonNode("{\"a\":1,\"a\":2}"))
        .isInstanceOf(RuntimeException.class);
    assertThatThrownBy(() -> JsonCacheUtil.getCachedJsonNode(""))
        .isInstanceOf(RuntimeException.class);
  }

  @Test
  public void testGetCachedJsonNodeEvictsAndKeepsNewEntry() {
    for (int i = 0; i < 250; i++) {
      String content = "{\"key" + i + "\":" + i + "}";
      JsonNode node = JsonCacheUtil.getCachedJsonNode(content);

      assertThat(JsonCacheUtil.getCachedJsonNode(content)).isSameAs(node);
      assertThat(JsonCacheUtil.getJsonNodeCacheSize()).isLessThanOrEqualTo(100);
    }
  }

  @Test
  public void testGetCachedJsonNodeConcurrentEvictionCompletes() throws Exception {
    java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(8);
    try {
      java.util.List<java.util.concurrent.Future<?>> futures = new java.util.ArrayList<>();
      for (int t = 0; t < 8; t++) {
        int thread = t;
        futures.add(pool.submit(() -> {
          for (int i = 0; i < 2_000; i++) {
            assertThat(JsonCacheUtil.getCachedJsonNode("{\"t" + thread + "\":" + i + "}")).isNotNull();
          }
        }));
      }
      for (java.util.concurrent.Future<?> future : futures) {
        future.get(30, java.util.concurrent.TimeUnit.SECONDS);
      }
    } finally {
      pool.shutdownNow();
    }
    assertThat(JsonCacheUtil.getJsonNodeCacheSize()).isLessThanOrEqualTo(100 + 8);
  }

  @Test
  public void testGetCachedJsonNodeHandlesDifferentContent() {
    String json1 = "{\"key1\":\"value1\"}";
    String json2 = "{\"key2\":\"value2\"}";
    
    JsonNode obj1 = JsonCacheUtil.getCachedJsonNode(json1);
    JsonNode obj2 = JsonCacheUtil.getCachedJsonNode(json2);
    
    assertThat(obj1).isNotSameAs(obj2);
    assertThat(obj1.get("key1").asString()).isEqualTo("value1");
    assertThat(obj2.get("key2").asString()).isEqualTo("value2");
  }

  @Test
  public void testGetCachedJsonNodeArrayReturnsSameInstance() {
    String json = "[1,2,3,4,5]";
    
    JsonNode arr1 = JsonCacheUtil.getCachedJsonNode(json);
    JsonNode arr2 = JsonCacheUtil.getCachedJsonNode(json);
    
    // Should return the same cached instance
    assertThat(arr1).isSameAs(arr2);
  }

  @Test
  public void testGetCachedJsonNodeArrayHandlesDifferentContent() {
    String json1 = "[1,2,3]";
    String json2 = "[\"a\",\"b\",\"c\"]";
    
    JsonNode arr1 = JsonCacheUtil.getCachedJsonNode(json1);
    JsonNode arr2 = JsonCacheUtil.getCachedJsonNode(json2);
    
    assertThat(arr1).isNotSameAs(arr2);
    assertThat(arr1.size()).isEqualTo(3);
    assertThat(arr2.size()).isEqualTo(3);
    assertThat(arr1.get(0).asInt()).isEqualTo(1);
    assertThat(arr2.get(0).asString()).isEqualTo("a");
  }

  @Test
  public void testDuplicateKeysThrowException() {
    String jsonWithDuplicates = "{\"key\":\"value1\",\"key\":\"value2\"}";
    
    // Should throw exception due to duplicate keys
    assertThatThrownBy(() -> JsonCacheUtil.getCachedJsonNode(jsonWithDuplicates))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Duplicate Object property \"key\"");
  }

  @Test
  public void testInvalidJsonThrowsException() {
    String invalidJson = "{invalid json}";

    assertThatThrownBy(() -> JsonCacheUtil.getCachedJsonNode(invalidJson))
            .isInstanceOf(RuntimeException.class);
  }

  @Test
  public void testNullJsonThrowsException() {
    assertThatThrownBy(() -> JsonCacheUtil.getCachedJsonNode(null))
        .isInstanceOf(RdapJsonException.class);
  }

  @Test
  public void testEmptyJsonObject() {
    JsonNode obj = JsonCacheUtil.getCachedJsonNode("{}");
    assertThat(obj).isNotNull();
    assertThat(obj.size()).isEqualTo(0);
  }

  @Test
  public void testEmptyJsonArray() {
    JsonNode arr = JsonCacheUtil.getCachedJsonNode("[]");
    assertThat(arr).isNotNull();
    assertThat(arr.size()).isEqualTo(0);
  }

  @Test
  public void testClearCache() {
    String json1 = "{\"key\":\"value\"}";
    String json2 = "[1,2,3]";
    
    JsonNode obj1 = JsonCacheUtil.getCachedJsonNode(json1);
    JsonNode arr1 = JsonCacheUtil.getCachedJsonNode(json2);
    
    // Clear the cache
    JsonCacheUtil.clearAllCaches();
    
    // Get new instances
    JsonNode obj2 = JsonCacheUtil.getCachedJsonNode(json1);
    JsonNode arr2 = JsonCacheUtil.getCachedJsonNode(json2);
    
    // Should be different instances after cache clear
    assertThat(obj1).isNotSameAs(obj2);
    assertThat(arr1).isNotSameAs(arr2);
  }

  @Test
  public void testComplexNestedJson() {
    String complexJson = """
        {
          "name": "test",
          "nested": {
            "array": [1, 2, {"inner": "value"}],
            "boolean": true,
            "null": null
          },
          "list": ["a", "b", "c"]
        }
        """;
    
    JsonNode obj1 = JsonCacheUtil.getCachedJsonNode(complexJson);
    JsonNode obj2 = JsonCacheUtil.getCachedJsonNode(complexJson);
    
    assertThat(obj1).isSameAs(obj2);
    assertThat(obj1.get("nested").get("array").size()).isEqualTo(3);
  }

  @Test
  public void testWhitespaceHandling() {
    String json1 = "{\"key\":\"value\"}";
    String json2 = "{ \"key\" : \"value\" }";
    String json3 = "{\n  \"key\": \"value\"\n}";
    
    JsonNode obj1 = JsonCacheUtil.getCachedJsonNode(json1);
    JsonNode obj2 = JsonCacheUtil.getCachedJsonNode(json2);
    JsonNode obj3 = JsonCacheUtil.getCachedJsonNode(json3);
    
    // Different whitespace means different cache entries
    assertThat(obj1).isNotSameAs(obj2);
    assertThat(obj2).isNotSameAs(obj3);
    assertThat(obj1).isNotSameAs(obj3);
    
    // But they should have the same content
    assertThat(obj1.get("key").asString()).isEqualTo("value");
    assertThat(obj2.get("key").asString()).isEqualTo("value");
    assertThat(obj3.get("key").asString()).isEqualTo("value");
  }

  @Test
  public void testCacheSizes() {
    // Clear and record baseline sizes (may not be 0 due to parallel test execution)
    JsonCacheUtil.clearAllCaches();
    int initialCacheSize = JsonCacheUtil.getJsonNodeCacheSize();
    
    // Add known entries and verify relative size increase
    JsonCacheUtil.getCachedJsonNode("{\"test\":1}");
    JsonCacheUtil.getCachedJsonNode("{\"test\":2}");
    JsonCacheUtil.getCachedJsonNode("[1]");
    JsonCacheUtil.getCachedJsonNode("[2]");
    
    // Verify cache grew by expected amounts (accounting for potential pre-population)
    assertThat(JsonCacheUtil.getJsonNodeCacheSize()).isEqualTo(initialCacheSize + 4);
  }

  @Test
  public void testClearJsonNodeCache() {
    JsonCacheUtil.clearAllCaches();
    int initialCacheSize = JsonCacheUtil.getJsonNodeCacheSize();

    JsonCacheUtil.getCachedJsonNode("{\"test\":1}");
    assertThat(JsonCacheUtil.getJsonNodeCacheSize()).isEqualTo(initialCacheSize + 1);

    JsonCacheUtil.clearJsonNodeCache();
    assertThat(JsonCacheUtil.getJsonNodeCacheSize()).isEqualTo(initialCacheSize);
  }

  @Test
  public void testEmptyStringInput() {
    assertThatThrownBy(() -> JsonCacheUtil.getCachedJsonNode(""))
        .isInstanceOf(RdapJsonException.class)
        .hasMessage("Content cannot be null or empty");
  }

  @Test
  public void testCacheEviction() {
    // Test cache eviction by filling beyond max size (100)
    for (int i = 0; i < 110; i++) {
      String content = "{\"key" + i + "\":\"value" + i + "\"}";
      JsonCacheUtil.getCachedJsonNode(content);
    }
    
    // Cache should have performed eviction
    assertThat(JsonCacheUtil.getJsonNodeCacheSize()).isLessThan(110);
  }
}
