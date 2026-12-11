package org.icann.rdapconformance.validator.jsonschema;

/**
 * {@code "not"} keyword.
 */
public class NotSchema extends Schema {

  Schema mustNotMatch;

  public Schema getMustNotMatch() {
    return mustNotMatch;
  }
}
