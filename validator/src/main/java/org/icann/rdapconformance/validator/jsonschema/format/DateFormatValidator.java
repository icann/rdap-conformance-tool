package org.icann.rdapconformance.validator.jsonschema.format;

import java.time.format.DateTimeFormatter;
import java.util.Collections;

/**
 * {@code date} format.
 */
public class DateFormatValidator extends TemporalFormatValidator {

  public DateFormatValidator() {
    super(DateTimeFormatter.ISO_LOCAL_DATE, Collections.singletonList("yyyy-MM-dd").toString());
  }

  @Override
  public String formatName() {
    return "date";
  }
}
