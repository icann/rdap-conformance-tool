package org.icann.rdapconformance.validator.exception.parser;

import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.StringSchema;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.jsonschema.format.DateTimeFormatValidator;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class DatetimeExceptionParser extends StringFormatExceptionParser<DateTimeFormatValidator> {


  protected DatetimeExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject,
      RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, DateTimeFormatValidator.class, queryContext);
  }

  @Override
  protected void doParse() {
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(e::getErrorCodeFromViolatedSchema))
        .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
        .message(
            "The JSON value shall be a syntactically valid time and date according to RFC3339.");

    results.add(builder.build(queryContext));
  }
}
