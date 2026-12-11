package org.icann.rdapconformance.validator.workflow.profile;

import java.util.Set;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.jcard.JcardCategoriesSchemas;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;

public abstract class RDAPProfileVcardArrayValidation extends ProfileJsonValidation {

  private final QueryContext queryContext;


  public RDAPProfileVcardArrayValidation(String rdapResponse, RDAPValidatorResults results,
      QueryContext queryContext) {
    super(rdapResponse, results);
    this.queryContext = queryContext;
  }

  @Override
  protected boolean doValidate() {
    Set<String> pointersFromJPath = getPointerFromJPath("$..entities..vcardArray");
    JcardCategoriesSchemas jcardCategoriesSchemas = new JcardCategoriesSchemas();
    boolean isValid = true;
    for (String jsonPointer : pointersFromJPath) {
      ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, jsonPointer);
      int vcardElementIndex = 0;
      for (JsonNode vcardElement : vcardArray) {
        if (vcardElement.isArray()) {
          try {
            ArrayNode vcardElementArray = (ArrayNode) vcardElement;
            int categoryArrayIndex = 0;
            for (JsonNode categoryArray : vcardElementArray) {
              ArrayNode categoryJsonArray = ((ArrayNode) categoryArray);
              String category = getString(categoryJsonArray, 0);
              String jsonExceptionPointer =
                  jsonPointer + "/" + vcardElementIndex + "/" + categoryArrayIndex;
              isValid &= validateVcardArray(category, categoryJsonArray, jsonExceptionPointer,
                  jcardCategoriesSchemas);
              categoryArrayIndex++;
            }
          } catch (Exception e) {
            RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
                .code(-12305)
                .value(getResultValue(jsonPointer))
                .message(
                    "The value for the JSON name value is not a syntactically valid vcardArray.");
            results.add(builder.build(queryContext));
          }
        }
        vcardElementIndex++;
      }
    }
    return isValid;
  }

  protected abstract boolean validateVcardArray(
      String category,
      ArrayNode categorieJsonArray,
      String jsonExceptionPointer,
      JcardCategoriesSchemas jcardCategoriesSchemas);

  /**
   * {@code JSONArray#get(index)}: fails when the index is out of range (JSON null is returned).
   */
  protected static JsonNode get(ArrayNode array, int index) {
    JsonNode value = array.get(index);
    if (value == null) {
      throw new RdapJsonException("JSONArray[" + index + "] not found.");
    }
    return value;
  }

  /**
   * {@code JSONArray#getString(index)}: fails unless the value is a JSON string.
   */
  protected static String getString(ArrayNode array, int index) {
    JsonNode value = get(array, index);
    if (!value.isString()) {
      throw new RdapJsonException("JSONArray[" + index + "] is not a String.");
    }
    return value.asString();
  }
}
