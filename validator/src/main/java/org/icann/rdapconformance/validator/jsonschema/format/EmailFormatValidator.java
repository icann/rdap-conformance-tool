package org.icann.rdapconformance.validator.jsonschema.format;

import java.util.Optional;
import org.apache.commons.validator.routines.EmailValidator;
import org.icann.rdapconformance.validator.jsonschema.FormatValidator;

/**
 * {@code email} format.
 */
public class EmailFormatValidator implements FormatValidator {

  @Override
  public Optional<String> validate(String subject) {
    if (EmailValidator.getInstance(false, true).isValid(subject)) {
      return Optional.empty();
    }
    return Optional.of(String.format("[%s] is not a valid email address", subject));
  }

  @Override
  public String formatName() {
    return "email";
  }
}
