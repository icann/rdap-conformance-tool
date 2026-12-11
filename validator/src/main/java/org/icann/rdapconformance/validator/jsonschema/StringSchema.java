package org.icann.rdapconformance.validator.jsonschema;

import java.util.regex.Pattern;

/**
 * {@code "type": "string"} and string keywords.
 */
public class StringSchema extends Schema {

  boolean requiresString = true;
  Integer minLength;
  Integer maxLength;
  Pattern pattern;
  FormatValidator formatValidator = FormatValidator.NONE;

  public boolean requireString() {
    return requiresString;
  }

  public Integer getMinLength() {
    return minLength;
  }

  public Integer getMaxLength() {
    return maxLength;
  }

  public Pattern getPattern() {
    return pattern;
  }

  public FormatValidator getFormatValidator() {
    return formatValidator;
  }
}
