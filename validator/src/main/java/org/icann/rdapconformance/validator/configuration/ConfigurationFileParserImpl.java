package org.icann.rdapconformance.validator.configuration;

import java.io.IOException;
import java.io.InputStream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public class ConfigurationFileParserImpl implements ConfigurationFileParser {

  private final ObjectMapper objectMapper = JsonMapper.builderWithJackson2Defaults().build();

  /**
   * Jackson 3 exceptions are unchecked; every parse or mapping failure is rethrown as an
   * {@link IOException} (keeping the original message and cause), as it was with Jackson 2.
   */
  public ConfigurationFile parse(InputStream configuration) throws IOException {
    try {
      return objectMapper.readValue(configuration, ConfigurationFile.class);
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
