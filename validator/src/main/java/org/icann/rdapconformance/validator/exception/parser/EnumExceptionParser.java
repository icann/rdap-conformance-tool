package org.icann.rdapconformance.validator.exception.parser;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.jsonschema.EnumSchema;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class EnumExceptionParser extends ExceptionParser {

  static Pattern enumPattern = Pattern.compile("(.+) is not a valid enum value");
  private final Matcher matcher;

  protected EnumExceptionParser(ValidationExceptionNode e,
      Schema schema, JsonNode jsonObject,
      RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
    matcher = enumPattern.matcher(e.getMessage());
    matcher.find();
  }

  public boolean matches(ValidationExceptionNode basicException) {
    return basicException.getViolatedSchema() instanceof EnumSchema;
  }

  @Override
  public void doParse() {
    EnumSchema enumSchema = (EnumSchema)e.getViolatedSchema();
    String schemaLocation = "";
    if (e.getSchemaLocation() != null) {
      schemaLocation = "Type=\"" + e.getSchemaLocation().replace("classpath://json-schema/", "") + "\"";
    }
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(e::getErrorCodeFromViolatedSchema))
        .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(java.util.Objects.requireNonNull(RdapJson.query(jsonObject, e.getPointerToViolation()))))
        .message(e.getMessage("The JSON string is not included as a Value with " + schemaLocation
            + " dataset (" + enumSchema.getPossibleValuesAsList() + ")."));

    results.add(builder.build(queryContext));
  }
}
