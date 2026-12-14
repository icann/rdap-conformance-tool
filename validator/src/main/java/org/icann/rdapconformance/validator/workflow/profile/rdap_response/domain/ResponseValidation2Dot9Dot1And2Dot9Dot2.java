package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain;

import java.util.HashSet;
import java.util.Set;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.rdap_response.HandleValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public final class ResponseValidation2Dot9Dot1And2Dot9Dot2 extends HandleValidation {

  // "config" and "queryContext" are inherited from HandleValidation
  public ResponseValidation2Dot9Dot1And2Dot9Dot2(QueryContext qctx) {
    super(qctx, -47201, "nameserver");
  }

  @Override
  public String getGroupName() {
    return "rdapResponseProfile_2_9_1_and_2_9_2_Validation";
  }

  @Override
  protected boolean doValidate() {
    boolean isValid = true;
    Set<String> nsWithoutStatus = new HashSet<>();
    boolean oneWithStatus = false;
    Set<String> nsWithoutHandle = new HashSet<>();
    boolean oneWithHandle = false;
    Set<String> jsonPointers = getPointerFromJPath("$.nameservers[*]");

    for (String jsonPointer : jsonPointers) {
      ObjectNode nameserver = (ObjectNode) RdapJson.query(json, jsonPointer);
      if (RdapJson.isNull(nameserver, "handle")) {
        nsWithoutHandle.add(jsonPointer);
      } else {
        oneWithHandle = true;
      }
      if (RdapJson.isNull(nameserver, "status")) {
        nsWithoutStatus.add(jsonPointer);
      } else {
        oneWithStatus = true;
      }
      isValid &= checkLdhName(jsonPointer);
      isValid &= checkHandles(jsonPointer);
      isValid &= checkStatuses(jsonPointer);
    }

    if ((oneWithHandle && !nsWithoutHandle.isEmpty()) || (oneWithStatus && !nsWithoutStatus
        .isEmpty())) {
      nsWithoutHandle.addAll(nsWithoutStatus);
      nsWithoutHandle.forEach(jsonPointer ->
          results.add(RDAPValidationResult.builder()
              .code(-47203)
              .value(getResultValue(jsonPointer))
              .message("The handle or status in the nameserver object is not included.")
              .build(queryContext)));
      isValid = false;
    }

    return isValid;
  }

  private boolean checkLdhName(String nameserverJsonPointer) {
    ObjectNode nameserver = (ObjectNode) RdapJson.query(json, nameserverJsonPointer);
    if (RdapJson.isNull(nameserver, "ldhName")) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(-47200)
          .value(getResultValue(nameserverJsonPointer))
          .message("A nameserver object without ldhName was found.");

      results.add(builder.build(queryContext));
      return false;
    }
    return true;
  }

  private boolean checkHandles(String nameserverJsonPointer) {
    boolean isValid = true;

    ObjectNode nameserver = (ObjectNode) RdapJson.query(json, nameserverJsonPointer);
    Set<String> jsonPointers = getPointerFromJPath(nameserver, "$.handle");
    for (String jsonPointer : jsonPointers) {
      isValid &= validateHandle(nameserverJsonPointer.concat(jsonPointer.substring(1)));
    }
    return isValid;
  }

  private boolean checkStatuses(String nameserverJsonPointer) {
    boolean isValid = true;

    ObjectNode nameserver = (ObjectNode) RdapJson.query(json, nameserverJsonPointer);
    Set<String> jsonPointers = getPointerFromJPath(nameserver, "$.status");
    for (String jsonPointer : jsonPointers) {
      isValid &= validateStatus(nameserverJsonPointer.concat(jsonPointer.substring(1)));
    }
    return isValid;
  }

  private boolean validateStatus(String statusJsonPointer) {
    Set<String> status = new HashSet<>();
    for (JsonNode s : (ArrayNode) RdapJson.query(json, statusJsonPointer)) {
      if (!s.isString()) {
        throw new ClassCastException("status value is not a String");
      }
      status.add(s.asString());
    }

    status.remove("associated");
    if ((status.contains("active") && status.size() > 1) ||
        (status.containsAll(Set.of("pending delete", "client delete prohibited")) ||
            status.containsAll(Set.of("pending delete", "server delete prohibited"))) ||
        (status.containsAll(Set.of("pending update", "client update prohibited")) ||
            status.containsAll(Set.of("pending update", "server update prohibited"))) ||
        (status.stream().filter(s -> Set
            .of("pending create", "pending delete", "pending renew", "pending transfer",
                "pending update").contains(s))
            .count() > 1)) {
      results.add(RDAPValidationResult.builder()
          .code(-47204)
          .value(getResultValue(statusJsonPointer))
          .message("The values of the status data structure does not comply with RFC5732.")
          .build(queryContext));
      return false;
    }
    return true;
  }

  @Override
  public boolean doLaunch() {
     return config.isGtldRegistrar() && queryType.equals(RDAPQueryType.DOMAIN);
  }
}
