package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

public final class ResponseValidation2Dot10 extends ProfileJsonValidation {

  private final RDAPQueryType queryType;
  private final QueryContext queryContext;

  public ResponseValidation2Dot10(QueryContext qctx) {
    super(qctx.getRdapResponseData(), qctx.getResults());
    this.queryType = qctx.getQueryType();
    this.queryContext = qctx;
  }

  @Override
  public String getGroupName() {
    return "rdapResponseProfile_notices_included_Validation";
  }

  @Override
  protected boolean doValidate() {
    if (getPointerFromJPath("$.secureDNS").isEmpty()) {
      results.add(RDAPValidationResult.builder()
          .code(-46800)
          .value(RdapJson.toLegacyString(json))
          .message("A secureDNS member does not appear in the domain object.")
          .build(queryContext));
      return false;
    }

    if (getPointerFromJPath("$.secureDNS.delegationSigned").isEmpty()) {
      results.add(RDAPValidationResult.builder()
          .code(-46801)
          .value(RdapJson.toLegacyString(json))
          .message("The delegationSigned element does not exist.")
          .build(queryContext));
      return false;
    }

    ObjectNode secureDNS = RdapJson.getObject(json, "secureDNS");
    if (getBoolean(secureDNS, "delegationSigned") &&
        !secureDNS.has("dsData") &&
        !secureDNS.has("keyData")) {
      results.add(RDAPValidationResult.builder()
          .code(-46802)
          .value(RdapJson.toLegacyString(json))
          .message("delegationSigned value is true, but no dsData nor keyData "
              + "name/value pair exists.")
          .build(queryContext));
      return false;
    }

    return true;
  }

  @Override
  public boolean doLaunch() {
    return queryType.equals(RDAPQueryType.DOMAIN);
  }
  /**
   * {@code JSONObject#getBoolean(key)}: booleans or the strings "true"/"false" (any case).
   */
  private static boolean getBoolean(JsonNode object, String key) {
    JsonNode value = RdapJson.get(object, key);
    if (value.isBoolean()) {
      return value.booleanValue();
    }
    if (value.isString()) {
      if ("false".equalsIgnoreCase(value.asString())) {
        return false;
      }
      if ("true".equalsIgnoreCase(value.asString())) {
        return true;
      }
    }
    throw new RdapJsonException("JSONObject[" + RdapJson.quote(key) + "] is not a Boolean.");
  }
}
