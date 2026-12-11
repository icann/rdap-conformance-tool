package org.icann.rdapconformance.validator.jsonschema;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * {@code "type": "object"} and object keywords.
 */
public class ObjectSchema extends Schema {

  boolean requiresObject = true;
  Integer minProperties;
  Integer maxProperties;
  final Map<String, Schema> propertySchemas = new HashMap<>();
  boolean additionalProperties = true;
  Schema schemaOfAdditionalProperties;
  final List<String> requiredProperties = new ArrayList<>(0);
  final Map<Pattern, Schema> patternProperties = new LinkedHashMap<>();
  final Map<String, Set<String>> propertyDependencies = new HashMap<>();
  final Map<String, Schema> schemaDependencies = new HashMap<>();
  Schema propertyNameSchema;

  public boolean requiresObject() {
    return requiresObject;
  }

  public Integer getMinProperties() {
    return minProperties;
  }

  public Integer getMaxProperties() {
    return maxProperties;
  }

  public Map<String, Schema> getPropertySchemas() {
    return propertySchemas;
  }

  public boolean definesProperty(String property) {
    return propertySchemas.containsKey(property);
  }

  public boolean permitsAdditionalProperties() {
    return additionalProperties;
  }

  public Schema getSchemaOfAdditionalProperties() {
    return schemaOfAdditionalProperties;
  }

  public List<String> getRequiredProperties() {
    return requiredProperties;
  }

  public Map<Pattern, Schema> getPatternProperties() {
    return patternProperties;
  }

  public Map<String, Set<String>> getPropertyDependencies() {
    return propertyDependencies;
  }

  public Map<String, Schema> getSchemaDependencies() {
    return schemaDependencies;
  }

  public Schema getPropertyNameSchema() {
    return propertyNameSchema;
  }
}
