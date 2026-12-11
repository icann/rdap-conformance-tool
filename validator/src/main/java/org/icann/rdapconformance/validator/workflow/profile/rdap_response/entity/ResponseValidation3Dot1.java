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

public final class ResponseValidation3Dot1 extends ProfileJsonValidation {

  protected final RDAPValidatorConfiguration config;
  private final RDAPQueryType queryType;
  private final QueryContext queryContext;

  public ResponseValidation3Dot1(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults());
    this.queryType = queryContext.getQueryType();
    this.config = queryContext.getConfig();
    this.queryContext = queryContext;
  }


  @Override
  public String getGroupName() {
    return "rdapResponseProfile_3_1_Validation";
  }

  public boolean doValidate() {
    Set<String> registrarEntitiesJsonPointers = getPointerFromJPath(
        "$.[?(@.roles contains 'registrar')]");

    if (registrarEntitiesJsonPointers.isEmpty()) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(-60100)
          .value(RdapJson.toLegacyString(json))
          .message("An entity with the registrar role was not found as the topmost object. "
              + "See section 3.1 of the RDAP_Response_Profile_2_1");

      results.add(builder.build(queryContext));
      return false;
    }

    if (RdapJson.isNull(json, "handle")) {
        addResult60101();
        return false;
    }

    boolean isValid = true;

    Set<String> vcardJsonPointers = getPointerFromJPath("$.vcardArray");
    for (String jsonPointer : vcardJsonPointers) {
      isValid &= checkVcard(jsonPointer);
    }

    return isValid;
  }

  private boolean checkVcard(String vcardJsonPointer) {
    Set<String> requiredMembers = new HashSet<>(Set.of("fn", "adr", "tel", "email"));
    ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, vcardJsonPointer);
    for (JsonNode vcardElement : vcardArray) {
      if (vcardElement.isArray()) {
        ArrayNode vcardElementArray = (ArrayNode) vcardElement;
        for (JsonNode categoryArray : vcardElementArray) {
          ArrayNode categoryJsonArray = ((ArrayNode) categoryArray);
          String category = getString(categoryJsonArray, 0);
          requiredMembers.remove(category);
          if (category.equals("adr")) {
            JsonNode address = element(categoryJsonArray, 3);
            if (!address.isArray()) {
              addResult60101();
              return false;
            }
            ArrayNode adr = (ArrayNode) address;
            for (int idx : Set.of(2, 3, 6)) {
              JsonNode adrValue = element(adr, idx);
              if (!adrValue.isString()) {
                throw new ClassCastException("adr value is not a String");
              }
              if (adrValue.asString().isEmpty()) {
                addResult60101();
                return false;
              }
            }
          }
        }
      }
    }
    if (!requiredMembers.isEmpty()) {
      addResult60101();
      return false;
    }
    return true;
  }

  private void addResult60101() {
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(-60101)
        .value(RdapJson.toLegacyString(json))
        .message("The required members for a registrar entity were not found. "
            + "See section 3.1 of the RDAP_Response_Profile_2_1.");

    results.add(builder.build(queryContext));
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
