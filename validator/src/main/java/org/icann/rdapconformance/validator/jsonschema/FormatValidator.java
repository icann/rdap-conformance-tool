package org.icann.rdapconformance.validator.jsonschema;

import java.util.Optional;

/**
 * Validator of a JSON schema {@code format} value.
 */
public interface FormatValidator {

  FormatValidator NONE = subject -> Optional.empty();

  /**
   * @return an empty optional if the subject is valid, otherwise the failure message
   */
  Optional<String> validate(String subject);

  default String formatName() {
    return "unnamed-format";
  }
}
