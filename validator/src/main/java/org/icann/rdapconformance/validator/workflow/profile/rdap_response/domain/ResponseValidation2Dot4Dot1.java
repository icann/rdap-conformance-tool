package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain;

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

public final class ResponseValidation2Dot4Dot1 extends ProfileJsonValidation {

  private final RDAPQueryType queryType;
  private final QueryContext queryContext;

  public ResponseValidation2Dot4Dot1(QueryContext qctx) {
    super(qctx.getRdapResponseData(), qctx.getResults());
    this.queryType = qctx.getQueryType();
    this.queryContext = qctx;
  }


  @Override
  public String getGroupName() {
    return "rdapResponseProfile_2_4_1_Validation";
  }

  public boolean doValidate() {
    boolean isValid = true;

    Set<String> registrarEntitiesJsonPointers = getPointerFromJPath(
        "$.entities[?(@.roles contains 'registrar')]");

    if (registrarEntitiesJsonPointers.isEmpty()) {
      results.add(RDAPValidationResult.builder()
          .code(-47300)
          .value(RdapJson.toLegacyString(json))
          .message("An entity with the registrar role was not found in the domain topmost object.")
          .build(queryContext));
      return false;
    }
    if (registrarEntitiesJsonPointers.size() > 1) {
      results.add(RDAPValidationResult.builder()
          .code(-47301)
          .value(RdapJson.toLegacyString(json))
          .message("More than one entities with the registrar role were found in the domain "
              + "topmost object.")
          .build(queryContext));
      isValid = false;
    }
    Set<String> vcardJsonPointers = getPointerFromJPath(
        "$.entities[?(@.roles contains 'registrar')]..vcardArray");
    for (String jsonPointer : vcardJsonPointers) {
      isValid &= checkVcard(jsonPointer);
    }

    return isValid;
  }

  private boolean checkVcard(String vcardJsonPointer) {
    ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, vcardJsonPointer);
    for (JsonNode vcardElement : vcardArray) {
      if (vcardElement.isArray()) {
        ArrayNode vcardElementArray = (ArrayNode) vcardElement;
        for (JsonNode categoryArray : vcardElementArray) {
          ArrayNode categoryJsonArray = ((ArrayNode) categoryArray);
          String category = getString(categoryJsonArray, 0);
          if (category.equals("fn")) {
            return true;
          }
        }
      }
    }
    results.add(RDAPValidationResult.builder()
        .code(-47302)
        .value(getResultValue(vcardJsonPointer))
        .message("An fn member was not found in one or more vcard objects of the entity with the "
            + "registrar role.")
        .build(queryContext));
    return false;
  }

  @Override
  public boolean doLaunch() {
    return queryType.equals(RDAPQueryType.DOMAIN);
  }

  /**
   * {@code JSONArray#getString(index)}: fails unless the element exists and is a string.
   */
  private static String getString(JsonNode array, int index) {
    JsonNode value = array.get(index);
    if (value == null || !value.isString()) {
      throw new RdapJsonException("JSONArray[" + index + "] is not a String.");
    }
    return value.asString();
  }
}
