package org.icann.rdapconformance.validator.workflow.profile;

import java.util.Set;
import java.util.stream.Collectors;
import org.icann.rdapconformance.validator.JpathUtil;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import org.icann.rdapconformance.validator.workflow.JsonCacheUtil;
import tools.jackson.databind.JsonNode;

public abstract class ProfileJsonValidation extends ProfileValidation {

  /**
   * Jackson view of the RDAP response (shared cached tree, must not be mutated).
   */
  protected final JsonNode json;
  private final JpathUtil jpathUtil;

  public ProfileJsonValidation(String rdapResponse, RDAPValidatorResults results) {
    super(results);
    // Use cached JSON parsing to avoid repeated parsing of the same RDAP response
    json = JsonCacheUtil.getCachedJsonNode(rdapResponse);
    if (!json.isObject()) {
      throw new RdapJsonException("A JSONObject text must begin with '{'");
    }
    jpathUtil = new JpathUtil(); // ready to dependency injection if needed sometimes
  }

  protected boolean exists(String jpath) {
    return jpathUtil.exists(json, jpath);
  }

  protected Set<String> getPointerFromJPath(String jpath) {
    return getPointerFromJPath(json, jpath);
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
