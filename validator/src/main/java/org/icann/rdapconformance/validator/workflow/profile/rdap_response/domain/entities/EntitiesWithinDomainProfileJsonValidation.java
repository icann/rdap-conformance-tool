package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain.entities;

import java.util.Set;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.node.ObjectNode;

public abstract class EntitiesWithinDomainProfileJsonValidation extends ProfileJsonValidation {

  protected final RDAPQueryType queryType;
  protected final RDAPValidatorConfiguration config;

  public EntitiesWithinDomainProfileJsonValidation(
      String rdapResponse,
      RDAPValidatorResults results,
      RDAPQueryType queryType,
      RDAPValidatorConfiguration config) {
    super(rdapResponse, results);
    this.queryType = queryType;
    this.config = config;
  }

  @Override
  protected boolean doValidate() {
    Set<String> entityJsonPointers = getPointerFromJPath("$..entities[?("
        + "@.roles contains 'registrant' || "
        + "@.roles contains 'administrative' || "
        + "@.roles contains 'technical' || "
        + "@.roles contains 'billing'"
        + ")]");

    boolean isValid = true;
    for (String jsonPointer : entityJsonPointers) {
      ObjectNode entity = (ObjectNode) RdapJson.query(json, jsonPointer);


      isValid &= doValidateEntity(jsonPointer, entity);
    }
    return isValid;
  }

  protected abstract boolean doValidateEntity(String jsonPointer, ObjectNode entity);

}
