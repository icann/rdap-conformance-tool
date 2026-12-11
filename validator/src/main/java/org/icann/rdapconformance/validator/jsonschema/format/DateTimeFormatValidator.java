package org.icann.rdapconformance.validator.jsonschema.format;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.Arrays;

/**
 * {@code date-time} format.
 */
public class DateTimeFormatValidator extends TemporalFormatValidator {

  private static final String FORMATS_ACCEPTED = Arrays.asList(
      "yyyy-MM-dd'T'HH:mm:ssZ",
      "yyyy-MM-dd'T'HH:mm:ss.[0-9]{1,9}Z",
      "yyyy-MM-dd'T'HH:mm:ss[+-]HH:mm",
      "yyyy-MM-dd'T'HH:mm:ss.[0-9]{1,9}[+-]HH:mm"
  ).toString();

  private static final DateTimeFormatter FORMATTER = new DateTimeFormatterBuilder()
      .appendPattern("yyyy-MM-dd'T'HH:mm:ss")
      .appendOptional(SECONDS_FRACTION_FORMATTER)
      .appendPattern(ZONE_OFFSET_PATTERN)
      .toFormatter();

  public DateTimeFormatValidator() {
    super(FORMATTER, FORMATS_ACCEPTED);
  }

  @Override
  public String formatName() {
    return "date-time";
  }
}
