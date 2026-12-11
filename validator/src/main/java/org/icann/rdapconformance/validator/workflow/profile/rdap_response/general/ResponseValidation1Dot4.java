package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import org.icann.rdapconformance.validator.jcard.JcardCategoriesSchemas;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.RDAPProfileVcardArrayValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;

public class ResponseValidation1Dot4 extends RDAPProfileVcardArrayValidation {

  private final QueryContext queryContext;

  public ResponseValidation1Dot4(QueryContext qctx) {
    super(qctx.getRdapResponseData(), qctx.getResults(), qctx);
    this.queryContext = qctx;
  }

  @Override
  public String getGroupName() {
    return "rdapResponseProfile_1_4_Validation";
  }


  @Override
  protected boolean validateVcardArray(String category, ArrayNode categoryJsonArray,
      String jsonExceptionPointer, JcardCategoriesSchemas jcardCategoriesSchemas) {
    if (category.equals("adr")) {
      JsonNode address = get(categoryJsonArray, 3);
      if (address.isArray()) {
        String country = getString((ArrayNode) address, 6);
        if (!country.isEmpty()) {
          results.add(RDAPValidationResult.builder()
              .code(-40400)
              .value(jsonExceptionPointer + ":" + RdapJson.toLegacyString(categoryJsonArray))
              .message("A vcard object with a country name parameter with data was found.")
              .build(queryContext));
          return false;
        }
      }
    }
    return true;
  }
}
