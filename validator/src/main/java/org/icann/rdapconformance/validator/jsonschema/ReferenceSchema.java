package org.icann.rdapconformance.validator.jsonschema;

/**
 * {@code "$ref"} keyword. Each occurrence of a reference is a distinct instance pointing to the
 * shared referred schema.
 */
public class ReferenceSchema extends Schema {

  String referenceValue;
  Schema referredSchema;

  public String getReferenceValue() {
    return referenceValue;
  }

  public Schema getReferredSchema() {
    return referredSchema;
  }
}
