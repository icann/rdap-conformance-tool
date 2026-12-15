package org.icann.rdapconformance.validator.jsonschema;

/**
 * Invalid or unsupported JSON schema.
 */
public class SchemaException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public SchemaException(String message) {
    super(message);
  }
}
