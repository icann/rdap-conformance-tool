package org.icann.rdapconformance.validator.exception.parser;

import java.text.MessageFormat;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.jsonschema.BooleanSchema;
import org.icann.rdapconformance.validator.jsonschema.NullSchema;
import org.icann.rdapconformance.validator.jsonschema.NumberSchema;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.StringSchema;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class BasicTypeExceptionParser extends ExceptionParser {

  static Pattern basicTypePattern = Pattern.compile("expected type: (.+), found: (.+)");
  private String basicType;
  protected Matcher matcher;
  private final static Set<?> basicTypes = Set.of(
      BooleanSchema.class,
      StringSchema.class,
      NullSchema.class
      );

  protected BasicTypeExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject, RDAPValidatorResults results, org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
    matcher = basicTypePattern.matcher(e.getMessage());
    if (matcher.find()) {
      basicType = matcher.group(1);
    }
  }

  public boolean matches(ValidationExceptionNode e) {
    return basicTypePattern.matcher(e.getMessage()).find() && basicTypes.contains(e.getViolatedSchema().getClass());
  }

  @Override
  public void doParse() {
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(e::getErrorCodeFromViolatedSchema))
        .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
        .message(e.getMessage("The JSON value is not a " + basicType.toLowerCase() + "."));

    results.add(builder.build(queryContext));
  }
}
