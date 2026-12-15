package org.icann.rdapconformance.validator.exception.parser;

import java.util.Map.Entry;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.jsonschema.ObjectSchema;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class DependenciesExceptionParser extends ExceptionParser {
  static Pattern pattern = Pattern.compile("property \\[(.+)\\] is required");
  protected Matcher matcher;

  protected DependenciesExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject,
      RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
    matcher = pattern.matcher(e.getMessage());
    matcher.find();
  }

  @Override
  public boolean matches(ValidationExceptionNode e) {
    return e.getKeyword() != null &&
        e.getViolatedSchema() instanceof ObjectSchema &&
        e.getKeyword().equals("dependencies") &&
        pattern.matcher(e.getMessage()).find();
  }

  @Override
  protected void doParse() {
    String key = matcher.group(1);
    ObjectSchema objectSchema = (ObjectSchema) e.getViolatedSchema();
    String parentKey = "parent";
    for (Entry<String, Set<String>> entry : objectSchema.getPropertyDependencies().entrySet()) {
      if (entry.getValue().contains(key)) {
        parentKey = entry.getKey();
      }
    }
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(() -> (int) e.getPropertyFromViolatedSchema(key + "Missing")))
        .value(RdapJson.valueToString(java.util.Objects.requireNonNull(RdapJson.query(jsonObject, e.getPointerToViolation()))))
        .message("A " + parentKey + " structure was found but an " + key + " was not.");

    results.add(builder.build(queryContext));
  }
}
