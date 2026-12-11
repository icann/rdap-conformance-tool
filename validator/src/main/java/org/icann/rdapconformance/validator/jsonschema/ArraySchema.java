package org.icann.rdapconformance.validator.jsonschema;

import java.util.List;

/**
 * {@code "type": "array"} and array keywords.
 */
public class ArraySchema extends Schema {

  boolean requiresArray = true;
  Integer minItems;
  Integer maxItems;
  boolean uniqueItems;
  Schema allItemSchema;
  List<Schema> itemSchemas;
  boolean additionalItems = true;
  Schema schemaOfAdditionalItems;
  Schema containedItemSchema;

  public boolean requiresArray() {
    return requiresArray;
  }

  public Integer getMinItems() {
    return minItems;
  }

  public Integer getMaxItems() {
    return maxItems;
  }

  public boolean needsUniqueItems() {
    return uniqueItems;
  }

  public Schema getAllItemSchema() {
    return allItemSchema;
  }

  public List<Schema> getItemSchemas() {
    return itemSchemas;
  }

  public boolean permitsAdditionalItems() {
    return additionalItems;
  }

  public Schema getSchemaOfAdditionalItems() {
    return schemaOfAdditionalItems;
  }

  public Schema getContainedItemSchema() {
    return containedItemSchema;
  }
}
