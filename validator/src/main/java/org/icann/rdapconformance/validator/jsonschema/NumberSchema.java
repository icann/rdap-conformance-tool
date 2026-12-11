package org.icann.rdapconformance.validator.jsonschema;

/**
 * {@code "type": "number"} / {@code "type": "integer"} and numeric keywords.
 */
public class NumberSchema extends Schema {

  boolean requiresNumber = true;
  boolean requiresInteger;
  Number minimum;
  Number maximum;
  Number exclusiveMinimumLimit;
  Number exclusiveMaximumLimit;
  Number multipleOf;

  public boolean isRequiresNumber() {
    return requiresNumber;
  }

  public boolean requiresInteger() {
    return requiresInteger;
  }

  public Number getMinimum() {
    return minimum;
  }

  public Number getMaximum() {
    return maximum;
  }

  public Number getExclusiveMinimumLimit() {
    return exclusiveMinimumLimit;
  }

  public Number getExclusiveMaximumLimit() {
    return exclusiveMaximumLimit;
  }

  public Number getMultipleOf() {
    return multipleOf;
  }
}
