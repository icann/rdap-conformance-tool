package org.icann.rdapconformance.validator.workflow;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Utility class providing a shared, thread-safe ObjectMapper instance.
 * This reduces the overhead of creating multiple ObjectMapper instances throughout the application.
 * 
 * ObjectMapper is thread-safe after configuration, so a single instance can be safely 
 * shared across all JSON operations.
 */
public class JsonMapperUtil {
    
    private static final ObjectMapper SHARED_MAPPER = createNewMapper();
    
    /**
     * Gets the shared ObjectMapper instance.
     * This instance is thread-safe and configured for the RDAP validator's needs.
     * 
     * @return the shared ObjectMapper instance
     */
    public static ObjectMapper getSharedMapper() {
        return SHARED_MAPPER;
    }
    
    /**
     * Gets a new ObjectMapper instance with the same configuration as the shared one.
     * Use this only when you need to modify the mapper configuration for specific use cases.
     * 
     * @return a new ObjectMapper instance with standard configuration
     */
    public static ObjectMapper createNewMapper() {
        // Jackson 2 defaults keep parsing/serialization identical to the former Jackson 2 mapper
        return JsonMapper.builderWithJackson2Defaults()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();
    }
}
