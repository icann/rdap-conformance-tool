package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain.entities;

import java.util.Set;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.jcard.JcardCategoriesSchemas;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 8.8.1.2
 */
public class ResponseValidation2Dot7Dot1DotXAndRelated2 extends
    ResponseValidation2Dot7Dot1DotXAndRelated {

  // vCard adr property array indices per RFC 6350 Section 6.3.1
  private static final int ADR_STREET_INDEX = 2;
  private static final int ADR_CITY_INDEX = 3;
  
  // vCard property structure - value is at index 3 per RFC 6350
  private static final int VCARD_VALUE_INDEX = 3;
  private static final int VCARD_ADR_VALUE_ARRAY_INDEX = 3; // adr property value is at index 3
  
  // Entity field names
  private static final String HANDLE_FIELD = "handle";
  
  // vCard property names per RFC 6350
  private static final String VCARD_PROPERTY_FN = "fn";
  private static final String VCARD_PROPERTY_ADR = "adr";  
  private static final String VCARD_PROPERTY_TEL = "tel";
  
  // JSONPath expressions
  private static final String REDACTED_FOR_PRIVACY_REMARKS_PATH = "$.remarks[?(@.title == 'REDACTED FOR PRIVACY')]";
  private static final String VCARD_ARRAY_PATH_TEMPLATE = "vcardArray[1][?(@[0] == '%s')]";
  private static final String VCARD_ADR_PROPERTIES_PATH = "vcardArray[1][?(@[0]=='adr')]";
  
  // Error code and message
  private static final int ERROR_CODE_52101 = -52101;
  private static final String ERROR_MESSAGE_52101 = "An entity without a remark titled \"REDACTED FOR PRIVACY\" " +
          "does not have all the necessary information of handle, fn, adr, tel, street and city.";

  // Store QueryContext for proper build() method usage
  private final QueryContext queryContext;

  public ResponseValidation2Dot7Dot1DotXAndRelated2(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults(), queryContext.getQueryType(), queryContext.getConfig());
    this.queryContext = queryContext;
  }

  @Override
  protected boolean doValidateEntity(String jsonPointer, ObjectNode entity) {
    if (isChildOfRegistrar(jsonPointer)) {
      return true;
    }

    Set<String> withRemarkTitleRedactedForPrivacy =
        getPointerFromJPath(entity, REDACTED_FOR_PRIVACY_REMARKS_PATH);

    boolean isValid = true;
    if (withRemarkTitleRedactedForPrivacy.isEmpty()) {
      // Validate handle field (top-level entity property)
      if (!entity.has(HANDLE_FIELD)) {
        isValid &= log52101(jsonPointer);
      } else {
        // Check handle content is not empty
        try {
          String handleValue = RdapJson.getString(entity, HANDLE_FIELD);
          if (handleValue.trim().isEmpty()) {
            isValid &= log52101(jsonPointer);
          }
        } catch (Exception e) {
          // Handle is not a string or malformed
          isValid &= log52101(jsonPointer);
        }
      }
      
      // Validate vcard properties per story requirements
      Set<String> properties = Set.of(VCARD_PROPERTY_FN, VCARD_PROPERTY_ADR, VCARD_PROPERTY_TEL);
      for (String property : properties) {
        isValid &= validateVcardProperty(jsonPointer, entity, property);
      }
    }

    return isValid;
  }

  private boolean validateVcardProperty(String jsonPointer, ObjectNode entity, String property) {
    Set<String> propertyPointers = getVcardPropertyPointers(entity, property);
    JcardCategoriesSchemas jcardCategoriesSchemas = new JcardCategoriesSchemas();
    boolean isValid = true;
    if (propertyPointers.isEmpty()) {
      isValid &= log52101(jsonPointer);
    } else {
      for (String propertyPointer : propertyPointers) {
        try {
          jcardCategoriesSchemas.getCategory(property).validate(
              RdapJson.query(entity, propertyPointer));
        } catch (ValidationException e) {
          isValid &= log52101(jsonPointer);
        }

        // Check for empty content in key vCard properties per story requirements
        if (property.equals(VCARD_PROPERTY_FN) || property.equals(VCARD_PROPERTY_TEL)) {
          try {
            ArrayNode vcardProperty = (ArrayNode) RdapJson.query(entity, propertyPointer);
            JsonNode valueObj = element(vcardProperty, VCARD_VALUE_INDEX);
            if (valueObj.isString()) {
              if (valueObj.asString().trim().isEmpty()) {
                isValid &= log52101(jsonPointer);
                continue; // Skip to next property pointer
              }
            } else {
              // Value is not a string (invalid format)
              isValid &= log52101(jsonPointer);
              continue;
            }
          } catch (Exception e) {
            // Malformed vCard property
            isValid &= log52101(jsonPointer);
            continue;
          }
        }

        if (property.equals(VCARD_PROPERTY_ADR)) {
          // Check if adr contains meaningful street (index 2) and city (index 3) values
          Set<String> adrPropertyPointers = getPointerFromJPath(entity, VCARD_ADR_PROPERTIES_PATH);
          for (String adrPropertyPointer : adrPropertyPointers) {
            try {
              ArrayNode adrProperty = (ArrayNode) RdapJson.query(entity, adrPropertyPointer);
              JsonNode adrValues = element(adrProperty, VCARD_ADR_VALUE_ARRAY_INDEX);
              if (!adrValues.isArray()) {
                throw new RdapJsonException("JSONArray[" + VCARD_ADR_VALUE_ARRAY_INDEX + "] is not a JSONArray.");
              }
              
              // Check street (index 2) - must be non-empty string
              if (adrValues.size() > ADR_STREET_INDEX) {
                JsonNode streetObj = adrValues.get(ADR_STREET_INDEX);
                if (streetObj.isString()) {
                  if (streetObj.asString().trim().isEmpty()) {
                    isValid &= log52101(jsonPointer);
                    break;
                  }
                } else {
                  // Street is not a string (invalid format)
                  isValid &= log52101(jsonPointer);
                  break;
                }
              } else {
                // Street index missing
                isValid &= log52101(jsonPointer);
                break;
              }
              
              // Check city (index 3) - must be non-empty string
              if (adrValues.size() > ADR_CITY_INDEX) {
                JsonNode cityObj = adrValues.get(ADR_CITY_INDEX);
                if (cityObj.isString()) {
                  if (cityObj.asString().trim().isEmpty()) {
                    isValid &= log52101(jsonPointer);
                    break;
                  }
                } else {
                  // City is not a string (invalid format)
                  isValid &= log52101(jsonPointer);
                  break;
                }
              } else {
                // City index missing
                isValid &= log52101(jsonPointer);
                break;
              }
            } catch (Exception e) {
              // Malformed adr property
              isValid &= log52101(jsonPointer);
              break;
            }
          }
        }
      }
    }
    return isValid;
  }

  private Set<String> getVcardPropertyPointers(ObjectNode entity, String property) {
    return getPointerFromJPath(entity, String.format(VCARD_ARRAY_PATH_TEMPLATE, property));
  }

  private boolean log52101(String jsonPointer) {
    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(ERROR_CODE_52101)
        .value(getResultValue(jsonPointer))
        .message(ERROR_MESSAGE_52101);

    results.add(builder.build(queryContext));
    return false;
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
