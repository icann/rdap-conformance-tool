package org.icann.rdapconformance.validator.configuration;

import java.io.IOException;
import java.io.InputStream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public class ConfigurationFileParserImpl implements ConfigurationFileParser {

  private final ObjectMapper objectMapper = JsonMapper.builderWithJackson2Defaults().build();

  /**
   * Mapping errors (e.g. a missing required property) surface as Jackson's
   * {@link DatabindException}; syntax and I/O failures are reported as {@link IOException}, as
   * they were with Jackson 2.
   */
  public ConfigurationFile parse(InputStream configuration) throws IOException {
    try {
      return objectMapper.readValue(configuration, ConfigurationFile.class);
    } catch (DatabindException e) {
      throw e;
    } catch (JacksonException e) {
      throw toIOException(e);
    }
  }

  private static IOException toIOException(JacksonException e) {
    if (e.getCause() instanceof IOException ioException) {
      return ioException;
    }
    return new IOException(e.getMessage(), e);
  }
}
