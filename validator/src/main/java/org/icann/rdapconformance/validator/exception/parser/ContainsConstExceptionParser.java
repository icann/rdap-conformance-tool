package org.icann.rdapconformance.validator.exception.parser;

import org.icann.rdapconformance.validator.jsonschema.ArraySchema;
import org.icann.rdapconformance.validator.jsonschema.ConstSchema;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class ContainsConstExceptionParser extends ExceptionParser {

  protected ContainsConstExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject,
      RDAPValidatorResults results, org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
  }

  @Override
  public boolean matches(ValidationExceptionNode e) {
    return e.getViolatedSchema() instanceof ArraySchema && ((ArraySchema)e.getViolatedSchema()).getContainedItemSchema() instanceof ConstSchema;
  }

  @Override
  protected void doParse() {
    ConstSchema constSchema = (ConstSchema) ((ArraySchema)e.getViolatedSchema()).getContainedItemSchema();
    String errorMsg = "The "+e.getPointerToViolation()+" data structure does not include " + constSchema.getPermittedValue() +
        ".";
    if (constSchema.getUnprocessedProperties().containsKey("errorMsg")) {
      errorMsg = (String)constSchema.getUnprocessedProperties().get("errorMsg");
    }
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(() -> (int)constSchema.getUnprocessedProperties().get("errorCode")))
        .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
        .message(errorMsg);

    results.add(builder.build(queryContext));
  }
}
