package org.icann.rdapconformance.validator.jsonschema.format;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.Arrays;

/**
 * {@code time} format.
 */
public class TimeFormatValidator extends TemporalFormatValidator {

  private static final String FORMATS_ACCEPTED = Arrays.asList(
      "HH:mm:ssZ",
      "HH:mm:ss.[0-9]{1,9}Z",
      "HH:mm:ss[+-]HH:mm",
      "HH:mm:ss.[0-9]{1,9}[+-]HH:mm"
  ).toString();

  private static final DateTimeFormatter FORMATTER = new DateTimeFormatterBuilder()
      .appendPattern("HH:mm:ss")
      .appendOptional(SECONDS_FRACTION_FORMATTER)
      .appendPattern(ZONE_OFFSET_PATTERN)
      .toFormatter();

  public TimeFormatValidator() {
    super(FORMATTER, FORMATS_ACCEPTED);
  }

  @Override
  public String formatName() {
    return "time";
  }
}
