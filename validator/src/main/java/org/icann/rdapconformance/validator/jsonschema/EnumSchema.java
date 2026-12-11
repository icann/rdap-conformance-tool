package org.icann.rdapconformance.validator.jsonschema;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * {@code "enum"} keyword.
 */
public class EnumSchema extends Schema {

  List<JsonNode> possibleValues;

  public List<Object> getPossibleValuesAsList() {
    return possibleValues.stream().map(JsonValues::toJava).collect(Collectors.toList());
  }

  public Set<Object> getPossibleValues() {
    return possibleValues.stream().map(JsonValues::toJava).collect(Collectors.toSet());
  }
}
