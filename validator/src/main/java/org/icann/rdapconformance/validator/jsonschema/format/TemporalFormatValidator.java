package org.icann.rdapconformance.validator.jsonschema.format;

import static java.util.Objects.requireNonNull;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.util.Optional;
import org.icann.rdapconformance.validator.jsonschema.FormatValidator;

/**
 * Base class of the date/time format validators (RFC 3339 profiles).
 *
 * <p>Ported from the Everit JSON schema library (Apache License 2.0) to keep failure messages
 * unchanged.
 */
public class TemporalFormatValidator implements FormatValidator {

  static final DateTimeFormatter SECONDS_FRACTION_FORMATTER = new DateTimeFormatterBuilder()
      .appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true)
      .toFormatter();
  static final String ZONE_OFFSET_PATTERN = "XXX";

  private final DateTimeFormatter formatter;
  private final String formatsAccepted;

  TemporalFormatValidator(DateTimeFormatter formatter, String formatsAccepted) {
    this.formatter = requireNonNull(formatter, "formatter cannot be null");
    this.formatsAccepted = formatsAccepted;
  }

  @Override
  public Optional<String> validate(String subject) {
    try {
      formatter.parse(subject);
      return Optional.empty();
    } catch (DateTimeParseException e) {
      return Optional.of(String.format("[%s] is not a valid %s. Expected %s", subject,
          formatName(), formatsAccepted));
    }
  }
}
