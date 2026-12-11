package org.icann.rdapconformance.validator.exception.parser;

import java.text.MessageFormat;
import org.icann.rdapconformance.validator.jsonschema.NumberSchema;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class NumberExceptionParser extends ExceptionParser {

  protected NumberExceptionParser(ValidationExceptionNode e,
      Schema schema, JsonNode jsonObject,
      RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
  }

  @Override
  public boolean matches(ValidationExceptionNode e) {
    return e.getViolatedSchema() instanceof NumberSchema;
  }

  @Override
  protected void doParse() {
    NumberSchema numberSchema = (NumberSchema) e.getViolatedSchema();
    String type = "number";
    if (numberSchema.requiresInteger()) {
      type = "integer";
    }

    String icannErrorMsg = "The JSON value is not a " + type + ".";
    if (numberSchema.getMaximum() != null && numberSchema.getMinimum() != null) {
      icannErrorMsg = MessageFormat.format("The JSON value is not a {0} between {1} and {2}.",
          type, numberSchema.getMinimum(), numberSchema.getMaximum());
    }

    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(e::getErrorCodeFromViolatedSchema))
        .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
        .message(icannErrorMsg);

    results.add(builder.build(queryContext));
  }
}
