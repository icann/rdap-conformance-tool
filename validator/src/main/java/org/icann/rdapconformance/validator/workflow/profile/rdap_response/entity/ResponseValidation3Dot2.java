package org.icann.rdapconformance.validator.workflow.profile.rdap_response.entity;

import java.util.HashSet;
import java.util.Set;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public final class ResponseValidation3Dot2 extends ProfileJsonValidation {

  protected final RDAPValidatorConfiguration config;
  private final RDAPQueryType queryType;
  private final QueryContext queryContext;

  public ResponseValidation3Dot2(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults());
    this.queryType = queryContext.getQueryType();
    this.config = queryContext.getConfig();
    this.queryContext = queryContext;
  }


  @Override
  public String getGroupName() {
    return "rdapResponseProfile_3_2_Validation";
  }

  public boolean doValidate() {
    boolean isValid = true;

    Set<String> entitiesJsonPointers = getPointerFromJPath(
        "$.entities[?(@.roles contains 'administrative' || @.roles contains 'technical')]");

    for (String entityJsonPointer : entitiesJsonPointers) {
      ObjectNode entity = (ObjectNode) RdapJson.query(json, entityJsonPointer);
      Set<String> vcardJsonPointers = getPointerFromJPath(entity, "$.vcardArray");

      for (String jsonPointer : vcardJsonPointers) {
        if (!checkVcard(entityJsonPointer.concat(jsonPointer.substring(1)))) {
          RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
              .code(-60200)
              .value(getResultValue(entityJsonPointer))
              .message(
                  "The required members for entities with the administrative and technical roles "
                      + "were not found. See section 3.2 of the RDAP_Response_Profile_2_1.");

          results.add(builder.build(queryContext));
          isValid = false;
        }
      }
    }

    return isValid;
  }

  private boolean checkVcard(String vcardJsonPointer) {
    Set<String> requiredMembers = new HashSet<>(Set.of("fn", "tel", "email"));
    ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, vcardJsonPointer);
    for (JsonNode vcardElement : vcardArray) {
      if (vcardElement.isArray()) {
        ArrayNode vcardElementArray = (ArrayNode) vcardElement;
        for (JsonNode categoryArray : vcardElementArray) {
          ArrayNode categoryJsonArray = ((ArrayNode) categoryArray);
          String category = getString(categoryJsonArray, 0);
          requiredMembers.remove(category);
        }
      }
    }
    return requiredMembers.isEmpty();
  }


  @Override
  public boolean doLaunch() {
    return queryType.equals(RDAPQueryType.ENTITY) && config.isGtldRegistry();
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
