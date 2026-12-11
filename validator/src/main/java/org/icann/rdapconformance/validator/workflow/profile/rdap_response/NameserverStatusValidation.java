package org.icann.rdapconformance.validator.workflow.profile.rdap_response;

import java.util.HashSet;
import java.util.Set;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.node.ArrayNode;

public abstract class NameserverStatusValidation extends ProfileJsonValidation {

  protected final RDAPQueryType queryType;
  final int code;
  private final QueryContext queryContext;

  // QueryContext constructor for production use
  public NameserverStatusValidation(QueryContext queryContext, int code) {
    super(queryContext.getRdapResponseData(), queryContext.getResults());
    this.queryType = queryContext.getQueryType();
    this.code = code;
    this.queryContext = queryContext;
  }

  public boolean validateStatus(String statusJsonPointer) {
    Set<String> status = new HashSet<>();
    ArrayNode statusJson = (ArrayNode) RdapJson.query(json, statusJsonPointer);
    if (null == statusJson) {
      return true;
    }
    statusJson.forEach(s -> {
      if (!s.isString()) {
        throw new ClassCastException("JSON value is not a String");
      }
      status.add(s.asString());
    });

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
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(code)
          .value(getResultValue(statusJsonPointer))
          .message("The values of the status data structure does not comply with RFC5732.");

      results.add(builder.build(queryContext));
      return false;
    }
    return true;
  }

}
