package org.icann.rdapconformance.validator.exception.parser;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class ComplexTypeExceptionParser extends ExceptionParser {

  static Pattern typePattern = Pattern.compile("expected type: (.+), found: (.+)");
  protected Matcher matcher;
  private String basicType;

  protected ComplexTypeExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject,
      RDAPValidatorResults results, org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
  }

  @Override
  public boolean matches(ValidationExceptionNode e) {
    matcher = typePattern.matcher(e.getMessage());
    if (matcher.find()) {
      basicType = matcher.group(1);
      return basicType.equals("JSONArray") || basicType.equals("JSONObject");
    }
    return false;
  }

  @Override
  protected void doParse() {
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(() -> (int)e.getPropertyFromViolatedSchema("structureInvalid")))
        .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
        .message("The description structure is not syntactically valid.");

    results.add(builder.build(queryContext));
  }
}
