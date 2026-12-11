package org.icann.rdapconformance.validator.exception.parser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.jsonschema.ObjectSchema;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class UnknowKeyExceptionParser extends ExceptionParser {

  static Pattern unknownKeyPattern = Pattern.compile("extraneous key \\[(.+)\\] is not permitted");
  private Matcher matcher;

  public UnknowKeyExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject, RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, queryContext);
  }

  public boolean matches(ValidationExceptionNode e) {
    matcher = unknownKeyPattern.matcher(e.getMessage());
    return matcher.find();
  }

  @Override
  public void doParse() {
    String key = matcher.group(1);
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(() -> (int) e.getPropertyFromViolatedSchema("unknownKeys")))
        .value(e.getPointerToViolation() + "/" + key + ":" + RdapJson.valueToString(
            RdapJson.query(jsonObject, e.getPointerToViolation()).get(key)))
        .message("The name in the name/value pair is not of: " + getAuthorizedProperties() + ".");

    results.add(builder.build(queryContext));
  }

  private String getAuthorizedProperties() {
    List<String> authorizedProperties =
        new ArrayList<>(((ObjectSchema) e.getViolatedSchema()).getPropertySchemas().keySet());
    Collections.sort(authorizedProperties);
    return String.join(", ", authorizedProperties);
  }
}
