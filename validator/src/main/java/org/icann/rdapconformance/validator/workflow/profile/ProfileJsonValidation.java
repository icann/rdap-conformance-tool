package org.icann.rdapconformance.validator.workflow.profile;

import java.util.Set;
import java.util.stream.Collectors;
import org.icann.rdapconformance.validator.JpathUtil;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.json.JSONObject;
import tools.jackson.databind.JsonNode;

public abstract class ProfileJsonValidation extends ProfileValidation {

  protected final JSONObject jsonObject;
  /**
   * Jackson view of the RDAP response (shared cached tree, must not be mutated).
   */
  protected final JsonNode json;
  private final JpathUtil jpathUtil;

  public ProfileJsonValidation(String rdapResponse, RDAPValidatorResults results) {
    super(results);
    // Use cached JSON parsing to avoid repeated parsing of the same RDAP response
    jsonObject = org.icann.rdapconformance.validator.workflow.JsonCacheUtil.getCachedJsonObject(rdapResponse);
    json = org.icann.rdapconformance.validator.workflow.JsonCacheUtil.getCachedJsonNode(rdapResponse);
    jpathUtil = new JpathUtil(); // ready to dependency injection if needed sometimes
  }

  protected boolean exists(String jpath) {
    return jpathUtil.exists(jsonObject, jpath);
  }

  protected Set<String> getPointerFromJPath(String jpath) {
    return getPointerFromJPath(jsonObject, jpath);
  }

  protected Set<String> getPointerFromJPath(JSONObject entity, String jpath) {
    return jpathUtil.getPointerFromJPath(entity, jpath);
  }

  protected Set<String> getPointerFromJPath(JsonNode entity, String jpath) {
    return jpathUtil.getPointerFromJPath(entity, jpath);
  }

  protected boolean exists(JsonNode node, String jpath) {
    return jpathUtil.exists(node, jpath);
  }

  public String getResultValue(String jsonPointer) {
    return jsonPointer + ":" + RdapJson.valueToString(RdapJson.query(json, jsonPointer));
  }

  public String getResultValue(Set<String> jsonPointers) {
    return jsonPointers.stream()
        .map(this::getResultValue)
        .sorted()
        .collect(Collectors.joining(", "));
  }

  public boolean isValidJsonPath(String jsonPath) {
    return jpathUtil.isValidJsonPath(jsonPath);
  }
}
