package org.icann.rdapconformance.validator.jsonschema;

import java.util.Collections;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * A loaded JSON schema (draft-07) node.
 *
 * <p>The schema tree mirrors the structure previously exposed by the Everit library (object,
 * array, string, reference, combined... schemas, schema locations and unprocessed custom
 * keywords such as {@code errorCode} or {@code validationName}) because the RDAP error-code
 * mapping walks it. Validation is delegated to the networknt json-schema-validator; when it
 * reports a violation, the detailed violation tree is rebuilt by {@link SchemaWalker}.
 */
public abstract class Schema {

  String title;
  String description;
  String id;
  String schemaLocation;
  Map<String, Object> unprocessedProperties = Collections.emptyMap();
  JsonNode rawJson;
  volatile NetworkntEngine engine;

  /**
   * Validates the subject and throws a {@link ValidationException} describing every violation.
   */
  public void validate(JsonNode subject) throws ValidationException {
    NetworkntEngine nt = this.engine;
    if (nt != null && fastPathValid(nt, subject)) {
      return;
    }
    SchemaWalker.validate(this, subject);
  }

  /**
   * The networknt verdict is only an accelerator: any engine failure (e.g. an unresolvable
   * reference) falls back to the authoritative walker.
   */
  private static boolean fastPathValid(NetworkntEngine nt, JsonNode subject) {
    try {
      return nt.isValid(subject);
    } catch (RuntimeException e) {
      return false;
    }
  }

  public String getTitle() {
    return title;
  }

  public String getDescription() {
    return description;
  }

  public String getId() {
    return id;
  }

  public String getSchemaLocation() {
    return schemaLocation;
  }

  public Map<String, Object> getUnprocessedProperties() {
    return unprocessedProperties;
  }

  /**
   * Compact JSON form of the schema source.
   */
  @Override
  public String toString() {
    return rawJson == null ? "{}" : rawJson.toString();
  }
}
