package org.icann.rdapconformance.validator.jsonschema;

import tools.jackson.databind.JsonNode;

/**
 * {@code "const"} keyword.
 */
public class ConstSchema extends Schema {

  JsonNode permittedValue;

  public Object getPermittedValue() {
    return JsonValues.toJava(permittedValue);
  }
}
