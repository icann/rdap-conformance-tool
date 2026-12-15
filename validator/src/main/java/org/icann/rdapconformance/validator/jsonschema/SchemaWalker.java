package org.icann.rdapconformance.validator.jsonschema;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.StringNode;

/**
 * Builds the violation tree of a subject against a schema.
 *
 * <p>The traversal order, the violation messages, pointers, keywords and the grouping of
 * violations are kept identical to the format historically produced by the Everit library, since
 * RDAP conformance error codes are derived from them.
 */
final class SchemaWalker {

  private final List<ValidationException> failures = new ArrayList<>(1);
  private Schema scope;
  private JsonNode subject;

  private SchemaWalker(Schema root, JsonNode subject) {
    this.scope = root;
    this.subject = subject;
  }

  static void validate(Schema schema, JsonNode subject) {
    SchemaWalker walker = new SchemaWalker(schema, subject);
    walker.visit(schema);
    if (walker.failures.size() == 1) {
      throw walker.failures.get(0);
    } else if (walker.failures.size() > 1) {
      throw ValidationException.createWrappingException(schema, walker.failures);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // failure reporting
  // ---------------------------------------------------------------------------------------------

  private void failure(String message, String keyword) {
    failures.add(new ValidationException(scope, message, keyword, scope.getSchemaLocation()));
  }

  private void typeFailure(String expectedType) {
    failure("expected type: " + expectedType + ", found: " + JsonValues.typeName(subject), "type");
  }

  private ValidationException getFailureOfSchema(Schema schema, JsonNode input) {
    JsonNode origSubject = this.subject;
    Schema origScope = this.scope;
    int before = failures.size();
    this.subject = input;
    this.scope = schema;
    visit(schema);
    this.scope = origScope;
    this.subject = origSubject;
    int newFailureCount = failures.size() - before;
    if (newFailureCount == 0) {
      return null;
    } else if (newFailureCount == 1) {
      return failures.remove(failures.size() - 1);
    }
    List<ValidationException> newFailures = new ArrayList<>(failures.subList(before, failures.size()));
    failures.subList(before, failures.size()).clear();
    return ValidationException.createWrappingException(schema, newFailures);
  }

  private boolean passesTypeCheck(String expectedType, boolean required,
      java.util.function.Predicate<JsonNode> matches) {
    if (JsonValues.isNull(subject)) {
      if (required) {
        typeFailure(expectedType);
      }
      return false;
    }
    if (matches.test(subject)) {
      return true;
    }
    if (required) {
      typeFailure(expectedType);
    }
    return false;
  }

  // ---------------------------------------------------------------------------------------------
  // dispatch
  // ---------------------------------------------------------------------------------------------

  private void visit(Schema schema) {
    if (schema instanceof ObjectSchema) {
      visitObject((ObjectSchema) schema);
    } else if (schema instanceof ArraySchema) {
      visitArray((ArraySchema) schema);
    } else if (schema instanceof StringSchema) {
      visitString((StringSchema) schema);
    } else if (schema instanceof NumberSchema) {
      visitNumber((NumberSchema) schema);
    } else if (schema instanceof CombinedSchema) {
      visitCombined((CombinedSchema) schema);
    } else if (schema instanceof ReferenceSchema) {
      visitReference((ReferenceSchema) schema);
    } else if (schema instanceof BooleanSchema) {
      if (subject == null || !subject.isBoolean()) {
        typeFailure("Boolean");
      }
    } else if (schema instanceof NullSchema) {
      if (!JsonValues.isNull(subject)) {
        failure("expected: null, found: " + JsonValues.typeName(subject), "type");
      }
    } else if (schema instanceof ConstSchema) {
      visitConst((ConstSchema) schema);
    } else if (schema instanceof EnumSchema) {
      visitEnum((EnumSchema) schema);
    } else if (schema instanceof NotSchema) {
      Schema mustNotMatch = ((NotSchema) schema).getMustNotMatch();
      if (getFailureOfSchema(mustNotMatch, subject) == null) {
        failure("subject must not be valid against schema " + mustNotMatch, "not");
      }
    } else if (schema instanceof FalseSchema) {
      failure("false schema always fails", "false");
    }
  }

  private void visitConst(ConstSchema schema) {
    if (JsonValues.isNull(subject) && JsonValues.isNull(schema.permittedValue)) {
      return;
    }
    if (!JsonValues.deepEquals(subject, schema.permittedValue)) {
      failure("", "const");
    }
  }

  private void visitEnum(EnumSchema schema) {
    for (JsonNode possibleValue : schema.possibleValues) {
      if (JsonValues.deepEquals(possibleValue, subject)) {
        return;
      }
    }
    failure(String.format("%s is not a valid enum value", JsonValues.subjectToString(subject)),
        "enum");
  }

  private void visitReference(ReferenceSchema schema) {
    Schema referred = schema.getReferredSchema();
    if (referred == null) {
      throw new IllegalStateException("referredSchema must be injected before validation");
    }
    ValidationException failure = getFailureOfSchema(referred, subject);
    if (failure != null) {
      failures.add(failure);
    }
  }

  private void visitCombined(CombinedSchema schema) {
    Collection<Schema> subschemas = schema.getSubschemas();
    List<ValidationException> subFailures = new ArrayList<>(subschemas.size());
    for (Schema subschema : subschemas) {
      ValidationException exception = getFailureOfSchema(subschema, subject);
      if (exception != null) {
        subFailures.add(exception);
      }
    }
    int total = subschemas.size();
    int matching = total - subFailures.size();
    String message = null;
    switch (schema.getCriterion()) {
      case ALL_OF:
        if (matching < total) {
          message = String.format("only %d subschema matches out of %d", matching, total);
        }
        break;
      case ANY_OF:
        if (matching == 0) {
          message = String.format("no subschema matched out of the total %d subschemas", total);
        }
        break;
      case ONE_OF:
        if (matching != 1) {
          message = String.format("%d subschemas matched instead of one", matching);
        }
        break;
      default:
        throw new IllegalStateException();
    }
    if (message != null) {
      failures.add(new ValidationException(schema, new StringBuilder("#"), "#: " + message,
          subFailures, schema.getCriterion().getKeyword(), schema.getSchemaLocation()));
    }
  }

  // ---------------------------------------------------------------------------------------------
  // number
  // ---------------------------------------------------------------------------------------------

  private void visitNumber(NumberSchema schema) {
    boolean integer = schema.requiresInteger();
    if (!passesTypeCheck(integer ? "Integer" : "Number", integer || schema.isRequiresNumber(),
        integer ? JsonNode::isIntegralNumber : JsonNode::isNumber)) {
      return;
    }
    Number value = subject.numberValue();
    String printed = value.toString();
    if (schema.minimum != null && JsonValues.compare(value, schema.minimum) < 0) {
      failure(printed + " is not greater or equal to " + schema.minimum, "minimum");
    }
    if (schema.exclusiveMinimumLimit != null
        && JsonValues.compare(value, schema.exclusiveMinimumLimit) <= 0) {
      failure(printed + " is not greater than " + schema.exclusiveMinimumLimit, "exclusiveMinimum");
    }
    if (schema.maximum != null && JsonValues.compare(schema.maximum, value) < 0) {
      failure(printed + " is not less or equal to " + schema.maximum, "maximum");
    }
    if (schema.exclusiveMaximumLimit != null
        && JsonValues.compare(value, schema.exclusiveMaximumLimit) >= 0) {
      failure(printed + " is not less than " + schema.exclusiveMaximumLimit, "exclusiveMaximum");
    }
    if (schema.multipleOf != null) {
      java.math.BigDecimal remainder = JsonValues.toBigDecimal(value)
          .remainder(JsonValues.toBigDecimal(schema.multipleOf));
      if (remainder.compareTo(java.math.BigDecimal.ZERO) != 0) {
        failure(printed + " is not a multiple of " + schema.multipleOf, "multipleOf");
      }
    }
  }

  // ---------------------------------------------------------------------------------------------
  // string
  // ---------------------------------------------------------------------------------------------

  private void visitString(StringSchema schema) {
    if (!passesTypeCheck("String", schema.requireString(), JsonNode::isString)) {
      return;
    }
    String value = subject.asString();
    int length = value.codePointCount(0, value.length());
    if (schema.minLength != null && length < schema.minLength) {
      failure("expected minLength: " + schema.minLength + ", actual: " + length, "minLength");
    }
    if (schema.maxLength != null && length > schema.maxLength) {
      failure("expected maxLength: " + schema.maxLength + ", actual: " + length, "maxLength");
    }
    if (schema.pattern != null && !schema.pattern.matcher(value).find()) {
      failure(String.format("string [%s] does not match pattern %s", value, schema.pattern.pattern()),
          "pattern");
    }
    Optional<String> formatFailure = schema.getFormatValidator().validate(value);
    if (formatFailure.isPresent()) {
      failure(formatFailure.get(), "format");
    }
  }

  // ---------------------------------------------------------------------------------------------
  // array
  // ---------------------------------------------------------------------------------------------

  private void visitArray(ArraySchema schema) {
    if (!passesTypeCheck("JSONArray", schema.requiresArray(), JsonNode::isArray)) {
      return;
    }
    JsonNode array = subject;
    int length = array.size();
    if (schema.minItems != null && length < schema.minItems) {
      failure("expected minimum item count: " + schema.minItems + ", found: " + length, "minItems");
    }
    if (schema.maxItems != null && schema.maxItems < length) {
      failure("expected maximum item count: " + schema.maxItems + ", found: " + length, "maxItems");
    }
    if (schema.needsUniqueItems() && length > 0) {
      List<JsonNode> uniques = new ArrayList<>(length);
      outer:
      for (int i = 0; i < length; i++) {
        JsonNode item = array.get(i);
        for (JsonNode contained : uniques) {
          if (JsonValues.deepEquals(contained, item)) {
            failure("array items are not unique", "uniqueItems");
            break outer;
          }
        }
        uniques.add(item);
      }
    }
    if (schema.allItemSchema != null) {
      validateItems(array, 0, length, schema.allItemSchema);
    }
    List<Schema> itemSchemas = schema.itemSchemas;
    if (itemSchemas != null && !schema.additionalItems && length > itemSchemas.size()) {
      failure(String.format("expected: [%d] array items, found: [%d]", itemSchemas.size(), length),
          "items");
    }
    if (itemSchemas != null) {
      for (int i = 0; i < itemSchemas.size(); i++) {
        if (i >= length) {
          continue;
        }
        ValidationException failure = getFailureOfSchema(itemSchemas.get(i), array.get(i));
        if (failure != null) {
          failures.add(failure.prepend(String.valueOf(i)));
        }
      }
    }
    if (schema.schemaOfAdditionalItems != null && itemSchemas != null) {
      validateItems(array, Math.min(length, itemSchemas.size()), length,
          schema.schemaOfAdditionalItems);
    }
    if (schema.containedItemSchema != null) {
      for (int i = 0; i < array.size(); i++) {
        if (getFailureOfSchema(schema.containedItemSchema, array.get(i)) == null) {
          return;
        }
      }
      failure("expected at least one array item to match 'contains' schema", "contains");
    }
  }

  private void validateItems(JsonNode array, int from, int to, Schema schema) {
    for (int i = from; i < to; i++) {
      ValidationException failure = getFailureOfSchema(schema, array.get(i));
      if (failure != null) {
        failures.add(failure.prepend(String.valueOf(i)));
      }
    }
  }

  // ---------------------------------------------------------------------------------------------
  // object
  // ---------------------------------------------------------------------------------------------

  private void visitObject(ObjectSchema schema) {
    if (!passesTypeCheck("JSONObject", schema.requiresObject(), JsonNode::isObject)) {
      return;
    }
    JsonNode object = subject;
    List<String> names = new ArrayList<>();
    RdapJson.legacyKeys(object).forEach(names::add);

    for (String required : schema.requiredProperties) {
      if (!object.has(required)) {
        failure(String.format("required key [%s] not found", required), "required");
      }
    }
    if (schema.propertyNameSchema != null) {
      for (String name : names) {
        ValidationException failure = getFailureOfSchema(schema.propertyNameSchema,
            StringNode.valueOf(name));
        if (failure != null) {
          failures.add(failure.prepend(name));
        }
      }
    }
    int size = object.size();
    if (schema.minProperties != null && size < schema.minProperties) {
      failure(String.format("minimum size: [%d], found: [%d]", schema.minProperties, size),
          "minProperties");
    }
    if (schema.maxProperties != null && size > schema.maxProperties) {
      failure(String.format("maximum size: [%d], found: [%d]", schema.maxProperties, size),
          "maxProperties");
    }
    for (Map.Entry<String, Set<String>> entry : schema.propertyDependencies.entrySet()) {
      if (object.has(entry.getKey())) {
        for (String mustBePresent : entry.getValue()) {
          if (!object.has(mustBePresent)) {
            failure(String.format("property [%s] is required", mustBePresent), "dependencies");
          }
        }
      }
    }
    if (!schema.additionalProperties) {
      for (String name : additionalProperties(schema, names)) {
        failure(String.format("extraneous key [%s] is not permitted", name), "additionalProperties");
      }
    }
    if (schema.schemaOfAdditionalProperties != null) {
      for (String name : additionalProperties(schema, names)) {
        ValidationException failure = getFailureOfSchema(schema.schemaOfAdditionalProperties,
            object.get(name));
        if (failure != null) {
          failures.add(failure.prepend(name, schema));
        }
      }
    }
    for (Map.Entry<Pattern, Schema> entry : schema.patternProperties.entrySet()) {
      for (String name : names) {
        if (entry.getKey().matcher(name).find()) {
          ValidationException failure = getFailureOfSchema(entry.getValue(), object.get(name));
          if (failure != null) {
            failures.add(failure.prepend(name));
          }
        }
      }
    }
    for (Map.Entry<String, Schema> entry : schema.schemaDependencies.entrySet()) {
      if (object.has(entry.getKey())) {
        ValidationException failure = getFailureOfSchema(entry.getValue(), object);
        if (failure != null) {
          failures.add(failure);
        }
      }
    }
    for (Map.Entry<String, Schema> entry : schema.propertySchemas.entrySet()) {
      if (object.has(entry.getKey())) {
        ValidationException failure = getFailureOfSchema(entry.getValue(),
            object.get(entry.getKey()));
        if (failure != null) {
          failures.add(failure.prepend(entry.getKey()));
        }
      }
    }
  }

  private static List<String> additionalProperties(ObjectSchema schema, List<String> names) {
    List<String> additional = new ArrayList<>();
    for (String name : names) {
      if (!schema.propertySchemas.containsKey(name) && !matchesAnyPattern(schema, name)) {
        additional.add(name);
      }
    }
    return additional;
  }

  private static boolean matchesAnyPattern(ObjectSchema schema, String name) {
    for (Pattern pattern : schema.patternProperties.keySet()) {
      if (pattern.matcher(name).find()) {
        return true;
      }
    }
    return false;
  }
}
