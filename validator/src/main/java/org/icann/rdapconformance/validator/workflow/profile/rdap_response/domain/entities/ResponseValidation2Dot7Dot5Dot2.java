package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain.entities;

import java.net.URI;
import java.util.Set;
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

public class ResponseValidation2Dot7Dot5Dot2 extends EntitiesWithinDomainProfileJsonValidation {

  private final QueryContext queryContext;

  public ResponseValidation2Dot7Dot5Dot2(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults(), queryContext.getQueryType(), queryContext.getConfig());
    this.queryContext = queryContext;
  }

  @Override
  public String getGroupName() {
    return "rdapResponseProfile_2_7_5_2_Validation";
  }

  @Override
  protected boolean doValidateEntity(String jsonPointer, ObjectNode entity) {
    boolean containsEmail = false;
    String contactUri = null;
    ArrayNode vcardArray = RdapJson.getArray(entity, "vcardArray");
    for (JsonNode vcardElement : vcardArray) {
      if (vcardElement.isArray()) {
        ArrayNode vcardElementArray = (ArrayNode) vcardElement;
        for (JsonNode categoryArray : vcardElementArray) {
          ArrayNode categoryJsonArray = ((ArrayNode) categoryArray);
          String category = getString(categoryJsonArray, 0);
          if (category.equals("email")) {
            containsEmail = true;
          }
          if (category.equals("contact-uri")) {
            JsonNode value = element(categoryJsonArray, 3);
            if (value.isString()) {
              contactUri = value.asString();
            }
          }
        }
      }
    }
    if (!containsEmail) {
      if (null == contactUri) {
        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
            .code(-58000)
            .value(getResultValue(jsonPointer))
            .message(("An entity with the administrative, technical, or billing role without a "
                + ("CONTACT-URI member was found. "
                + "See section 2.7.5.2 of the RDAP_Response_Profile_2_1.")));

        results.add(builder.build(queryContext));
        return false;
      } else if (!contactUri.contains("@")
          && (null == URI.create(contactUri).getScheme()
          || !Set.of("http", "https").contains(URI.create(contactUri).getScheme()))) {
        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
            .code(-58001)
            .value(getResultValue(jsonPointer))
            .message(("The content of the CONTACT-URI member of an entity with the administrative, "
                + "technical, or billing role does not contain an email or http/https link. "
                + "See section 2.7.5.2 of the RDAP_Response_Profile_2_1."));

        results.add(builder.build(queryContext));
        return false;
      }
    }

    return true;
  }

  @Override
  public boolean doLaunch() {
    return queryType.equals(RDAPQueryType.DOMAIN) && config.isGtldRegistrar();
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
