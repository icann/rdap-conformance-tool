package org.icann.rdapconformance.validator.exception.parser;

import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.customvalidator.IdnHostNameFormatValidator;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class IdnHostNameExceptionParser extends StringFormatExceptionParser<IdnHostNameFormatValidator> {


  protected IdnHostNameExceptionParser(ValidationExceptionNode e, Schema schema,
      JsonNode jsonObject,
      RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, IdnHostNameFormatValidator.class, queryContext);
  }

  @Override
  protected void doParse() {
    if (e.getMessage().contains("LABEL_TOO_LONG")) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(parseErrorCode(() -> (int) e.getPropertyFromViolatedSchema("labelTooLong")))
          .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
          .message("A DNS label with length not between 1 and 63 was found.");

      // For client-side validation: populate HTTP fields from QueryContext but keep serverIpAddress null
      builder.acceptHeader(queryContext.getNetworkInfo().getAcceptHeaderValue())
             .httpMethod("GET")
             .serverIpAddress(null);
      results.add(builder.build(queryContext));
    }

    if (e.getMessage().contains("DOMAIN_NAME_TOO_LONG")) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(parseErrorCode(() -> (int) e.getPropertyFromViolatedSchema("domainTooLong")))
          .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
          .message("A domain name of more than 253 characters was found.");

      // For client-side validation: populate HTTP fields from QueryContext but keep serverIpAddress null
      builder.acceptHeader(queryContext.getNetworkInfo().getAcceptHeaderValue())
             .httpMethod("GET")
             .serverIpAddress(null);
      results.add(builder.build(queryContext));
    }

    if (e.getMessage().contains("LESS_THAN_TWO_LABELS")) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(parseErrorCode(() -> (int) e.getPropertyFromViolatedSchema("lessThanTwoLabels")))
          .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
          .message("A domain name with less than two labels was found.");

      // For client-side validation: populate HTTP fields from QueryContext but keep serverIpAddress null
      builder.acceptHeader(queryContext.getNetworkInfo().getAcceptHeaderValue())
             .httpMethod("GET")
             .serverIpAddress(null);
      results.add(builder.build(queryContext));
    }

    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(parseErrorCode(e::getErrorCodeFromViolatedSchema))
        .value(e.getPointerToViolation() + ":" + RdapJson.valueToString(RdapJson.query(jsonObject, e.getPointerToViolation())))
        .message(e.getMessage("A DNS label not being a valid 'A-label', 'U-label', or 'NR-LDH label' was found."));

    // For client-side validation: populate HTTP fields from QueryContext but keep serverIpAddress null
    builder.acceptHeader(queryContext.getNetworkInfo().getAcceptHeaderValue())
           .httpMethod("GET")
           .serverIpAddress(null);
    results.add(builder.build(queryContext));
  }
}
