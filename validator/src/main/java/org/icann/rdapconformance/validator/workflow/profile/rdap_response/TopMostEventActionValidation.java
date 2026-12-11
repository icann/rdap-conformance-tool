package org.icann.rdapconformance.validator.workflow.profile.rdap_response;

import java.util.Objects;
import java.util.Set;
import org.icann.rdapconformance.validator.EventAction;
import org.icann.rdapconformance.validator.QueryContext;
import tools.jackson.databind.JsonNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;

public abstract class TopMostEventActionValidation extends ProfileJsonValidation {

  protected final RDAPQueryType queryType;
  final int code;
  final String message;
  private final EventAction eventAction;
  private final QueryContext queryContext;

  // QueryContext constructor for production use
  public TopMostEventActionValidation(QueryContext queryContext, int code, String message, EventAction eventAction) {
    super(queryContext.getRdapResponseData(), queryContext.getResults());
    this.queryContext = queryContext;
    this.queryType = queryContext.getQueryType();
    this.eventAction = eventAction;
    this.code = code;
    this.message = message;
  }


  @Override
  protected boolean doValidate() {
    Set<String> eventActionsPath = getPointerFromJPath("$.events[*].eventAction");
    for (String jsonPointer : eventActionsPath) {
      JsonNode eventActionNode = RdapJson.query(json, jsonPointer);
      if (eventActionNode != null && !eventActionNode.isString()) {
        throw new ClassCastException("eventAction value is not a String");
      }
      String eventAction = eventActionNode == null ? null : eventActionNode.asString();
      if (Objects.equals(this.eventAction.type, eventAction)) {
        return true;
      }
    }

    RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
        .code(code)
        .value(json.has("events") ? RdapJson.valueToString(json.get("events")) : "[]")
        .message(message);

    results.add(builder.build(queryContext));
    return false;
  }
}
