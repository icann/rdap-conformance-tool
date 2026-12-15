package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain.entities;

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

/**
 * 8.8.1.6
 */
public class ResponseValidation2Dot7Dot1DotXAndRelated6 extends
    ResponseValidation2Dot7Dot1DotXAndRelated {

  private final QueryContext queryContext;

  public ResponseValidation2Dot7Dot1DotXAndRelated6(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults(), queryContext.getQueryType(), queryContext.getConfig());
    this.queryContext = queryContext;
  }

  @Override
  protected boolean doValidateEntity(String jsonPointer, ObjectNode entity) {
    if (!getPointerFromJPath(entity, "[?(@.roles contains 'registrant')]").isEmpty()) {
      Set<String> adrPointers = getPointerFromJPath(entity, "vcardArray[1][?(@[0] == 'adr')]");
      for (String adrPointer : adrPointers) {
        ArrayNode adr = (ArrayNode) RdapJson.query(entity, adrPointer);
        JsonNode parameters = adr.get(1);
        if (parameters == null || !parameters.isObject()) {
          throw new RdapJsonException("JSONArray[1] is not a JSONObject.");
        }
        if (!parameters.has("cc")) {
          RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
              .code(-52105)
              .value(getResultValue(jsonPointer))
              .message("An entity with the registrant role without the CC parameter "
                  + "was found. See section 2.7.3.1 of the RDAP_Response_Profile_2_1.");

          results.add(builder.build(queryContext));
          return false;
        }
      }
    }

    return true;
  }
}
