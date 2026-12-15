package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain.entities;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public class ResponseValidation2Dot7Dot5Dot3 extends EntitiesWithinDomainProfileJsonValidation {

  private final QueryContext queryContext;

  public ResponseValidation2Dot7Dot5Dot3(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults(), queryContext.getQueryType(), queryContext.getConfig());
    this.queryContext = queryContext;
  }

  @Override
  public String getGroupName() {
    return "rdapResponseProfile_2_7_5_3_Validation";
  }

  @Override
  protected boolean doValidateEntity(String jsonPointer, ObjectNode entity) {
    boolean emailOmitted = isEmailOmitted(entity);
    if (emailOmitted && getPointerFromJPath(entity,
        "$.remarks[?(@.title == 'EMAIL REDACTED FOR PRIVACY' && "
            + "@.type == 'object redacted due to authorization')]").isEmpty()) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(-55000)
          .value(getResultValue(jsonPointer))
          .message("An entity with the administrative, technical, or billing role "
              + "without a valid \"EMAIL REDACTED FOR PRIVACY\" remark was found. See section 2.7.5.3 "
              + "of the RDAP_Response_Profile_2_1.");

      results.add(builder.build(queryContext));
      return false;
    }
    return true;
  }

  private boolean isEmailOmitted(ObjectNode entity) {
    ArrayNode vcardArray = RdapJson.getArray(entity, "vcardArray");
    for (JsonNode vcardElement : vcardArray) {
      if (vcardElement.isArray()) {
        ArrayNode vcardElementArray = (ArrayNode) vcardElement;
        for (JsonNode categoryArray : vcardElementArray) {
          ArrayNode categoryJsonArray = ((ArrayNode) categoryArray);
          String category = getString(categoryJsonArray, 0);
          if (category.equals("email")) {
            return false;
          }
        }
      }
    }
    return true;
  }

  @Override
  public boolean doLaunch() {
    return queryType.equals(RDAPQueryType.DOMAIN) && !config.isThin() && config.isGtldRegistry();
  }

  /**
   * {@code JSONArray#getString(index)}: fails unless the element exists and is a string.
   */
  private static String getString(JsonNode array, int index) {
    JsonNode value = element(array, index);
    if (!value.isString()) {
      throw new RdapJsonException("JSONArray[" + index + "] is not a String.");
    }
    return value.asString();
  }

  /**
   * {@code JSONArray#get(index)}: fails when the index is out of range.
   */
  private static JsonNode element(JsonNode array, int index) {
    JsonNode value = array.get(index);
    if (value == null) {
      throw new RdapJsonException("JSONArray[" + index + "] not found.");
    }
    return value;
  }
}
