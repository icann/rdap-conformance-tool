package org.icann.rdapconformance.validator.workflow.profile.tig_section.general;

import java.util.Set;
import org.icann.rdapconformance.validator.CommonUtils;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.jcard.JcardCategoriesSchemas;
import org.icann.rdapconformance.validator.workflow.profile.RDAPProfileVcardArrayValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;

public final class TigValidation7Dot1And7Dot2 extends RDAPProfileVcardArrayValidation {

  private static final String TEL_CATEGORY = "tel";
  private static final String VOICE_TYPE = "voice";
  private static final String FAX_TYPE = "fax";
  private static final Set<String> AUTHORIZED_PHONE_TYPE = Set.of(VOICE_TYPE, FAX_TYPE);
  private final QueryContext queryContext;


  public TigValidation7Dot1And7Dot2(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults(), queryContext);
    this.queryContext = queryContext;
  }

  @Override
  public String getGroupName() {
    return "tigSection_7_1_and_7_2_Validation";
  }

  @Override
  public boolean validateVcardArray(String category, ArrayNode categoryJsonArray,
      String jsonExceptionPointer, JcardCategoriesSchemas jcardCategoriesSchemas) {
    if (category.equals(TEL_CATEGORY)) {
      JsonNode phoneType = get(categoryJsonArray, CommonUtils.ONE);
      if (!phoneType.isObject()) {
        logError(jsonExceptionPointer, phoneType);
        return false;
      }

      JsonNode type = RdapJson.get(phoneType, "type");
      boolean hasValidType = false;
      
      if (type.isArray()) {
        ArrayNode typeArray = (ArrayNode) type;
        for (int i = CommonUtils.ZERO; i < typeArray.size(); i++) {
          try {
            String typeValue = getString(typeArray, i);
            if (AUTHORIZED_PHONE_TYPE.contains(typeValue)) {
              hasValidType = true;
              break;
            }
          } catch (Exception e) {
            // Skip non-string elements (null, numbers, objects, etc.)
            // Continue checking other elements in the array
            continue;
          }
        }
      } else if (type != null && AUTHORIZED_PHONE_TYPE.contains(RdapJson.valueToString(type))) {
        hasValidType = true;
      }

      if (!hasValidType) {
        logError(jsonExceptionPointer, phoneType);
        return false;
      }
    }
    return true;
  }

  private void logError(String jsonExceptionPointer, JsonNode value) {
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(-20900)
        .value(jsonExceptionPointer + ":" + RdapJson.valueToString(value))
        .message("An entity with a tel property without a voice or fax type was found. "
            + "See section 7.1 and 7.2 of the TIG.");
    results.add(builder.build(queryContext));
  }
}
