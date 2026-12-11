package org.icann.rdapconformance.validator.exception.parser;

import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.customvalidator.DatasetValidator;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

public class DatasetExceptionParser extends StringFormatExceptionParser<DatasetValidator> {


  protected DatasetExceptionParser(
      ValidationExceptionNode e,
      Schema schema, JsonNode jsonObject,
      RDAPValidatorResults results,
      org.icann.rdapconformance.validator.QueryContext queryContext) {
    super(e, schema, jsonObject, results, DatasetValidator.class, queryContext);
  }
}
