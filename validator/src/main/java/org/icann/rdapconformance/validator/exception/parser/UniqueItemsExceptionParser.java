package org.icann.rdapconformance.validator.exception.parser;

import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class UniqueItemsExceptionParser extends ExceptionParser {

  protected UniqueItemsExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject,
      RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
  }

  @Override
  public boolean matches(ValidationExceptionNode e) {
    return e.getKeyword() != null && e.getKeyword().equals("uniqueItems");
  }

  @Override
  protected void doParse() {
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(
            parseErrorCode(() -> (int) e.getPropertyFromViolatedSchema("duplicateItemsErrorCode")))
        .value(RdapJson.toLegacyString(jsonObject))
        .message("A " + e.getPointerToViolation() + " value appeared more than once.");

    results.add(builder.build(queryContext));
  }
}
