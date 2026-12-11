package org.icann.rdapconformance.validator.jsonschema.format;

import java.util.Optional;
import org.apache.commons.validator.routines.InetAddressValidator;
import org.icann.rdapconformance.validator.jsonschema.FormatValidator;

/**
 * {@code ipv6} format.
 */
public class IPV6Validator implements FormatValidator {

  @Override
  public Optional<String> validate(String subject) {
    return subject != null && InetAddressValidator.getInstance().isValidInet6Address(subject)
        ? Optional.empty()
        : Optional.of(String.format("[%s] is not a valid ipv6 address", subject));
  }

  @Override
  public String formatName() {
    return "ipv6";
  }
}
