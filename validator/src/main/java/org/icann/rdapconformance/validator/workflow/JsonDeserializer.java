package org.icann.rdapconformance.validator.workflow;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;

public class JsonDeserializer<T> implements Deserializer<T> {
    private final ObjectMapper objectMapper;
    private final Class<T> type;

    public JsonDeserializer(Class<T> type) {
        this.type = type;
        // Use the shared ObjectMapper for better performance
        this.objectMapper = JsonMapperUtil.getSharedMapper();
    }

    @Override
    public T deserialize(File file) throws IOException {
        try {
            return objectMapper.readValue(file, type);
        } catch (JacksonException e) {
            // Jackson 3 exceptions are unchecked: keep the Jackson 2 contract (IOException) for callers
            if (e.getCause() instanceof IOException ioException) {
                throw ioException;
            }
            throw new IOException(e.getMessage(), e);
        }
    }
}
