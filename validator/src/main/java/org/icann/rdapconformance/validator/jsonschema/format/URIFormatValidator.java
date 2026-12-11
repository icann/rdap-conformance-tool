package org.icann.rdapconformance.validator.jsonschema.format;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;
import org.icann.rdapconformance.validator.jsonschema.FormatValidator;

/**
 * {@code uri} format: an absolute URI (with a scheme).
 */
public class URIFormatValidator implements FormatValidator {

  private final boolean protocolRelativeURIPermitted;

  public URIFormatValidator() {
    this(false);
  }

  public URIFormatValidator(boolean protocolRelativeURIPermitted) {
    this.protocolRelativeURIPermitted = protocolRelativeURIPermitted;
  }

  @Override
  public Optional<String> validate(String subject) {
    try {
      if (subject != null) {
        URI uri = new URI(subject);
        if (uri.getScheme() != null
            || (protocolRelativeURIPermitted && subject.startsWith("//"))) {
          return Optional.empty();
        }
      }
    } catch (URISyntaxException e) {
      // invalid URI
    }
    return Optional.of(String.format("[%s] is not a valid URI", subject));
  }

  @Override
  public String formatName() {
    return "uri";
  }
}
