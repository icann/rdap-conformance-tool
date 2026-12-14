package org.icann.rdapconformance.validator.jcard;

import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.RDAPProfileVcardArrayValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.node.ArrayNode;

public class VcardArrayGeneralValidation extends RDAPProfileVcardArrayValidation {

  private final QueryContext queryContext;


  public VcardArrayGeneralValidation(String rdapResponse, RDAPValidatorResults results,
      QueryContext queryContext) {
    super(rdapResponse, results, queryContext);
    this.queryContext = queryContext;
  }

  @Override
  public String getGroupName() {
    return "stdRdapEntityLookupValidation";
  }

  @Override
  protected boolean validateVcardArray(String category, ArrayNode categoryJsonArray,
      String jsonExceptionPointer, JcardCategoriesSchemas jcardCategoriesSchemas) {
    if (jcardCategoriesSchemas.hasCategory(category)) {
      try {
        jcardCategoriesSchemas.getCategory(category).validate(org.icann.rdapconformance.validator.json.RdapJson.parse(
            org.json.JSONObject.valueToString(categoryJsonArray)));
      } catch (ValidationException e) {
        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
            .code(-12305)
            .value(jsonExceptionPointer + ":" + RdapJson.toLegacyString(categoryJsonArray))
            .message(
                "The value for the JSON name value is not a syntactically valid vcardArray.");
        results.add(builder.build(queryContext));
        return false;
      }
    } else {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(-12305)
          .value(jsonExceptionPointer + ":" + category)
          .message("unknown vcard category: \"" + category + "\".");
      results.add(builder.build(queryContext));
      return false;
    }
    return true;
  }
}
