package org.icann.rdapconformance.validator.jsonschema.format;

import java.util.Optional;
import org.apache.commons.validator.routines.InetAddressValidator;
import org.icann.rdapconformance.validator.jsonschema.FormatValidator;

/**
 * {@code ipv4} format.
 */
public class IPV4Validator implements FormatValidator {

  @Override
  public Optional<String> validate(String subject) {
    return InetAddressValidator.getInstance().isValidInet4Address(subject)
        ? Optional.empty()
        : Optional.of(String.format("[%s] is not a valid ipv4 address", subject));
  }

  @Override
  public String formatName() {
    return "ipv4";
  }
}
