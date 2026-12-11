package org.icann.rdapconformance.validator.workflow.profile.rdap_response.nameserver;

import java.util.Set;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.rdap_response.RegistrarEntityValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.node.ObjectNode;

public final class ResponseValidation4Dot3 extends RegistrarEntityValidation {

  public ResponseValidation4Dot3(QueryContext qctx) {
    super(qctx, qctx.getDatasetService(), -49200);
  }

  @Override
  public String getGroupName() {
    return "rdapResponseProfile_4_3_Validation";
  }

  protected boolean checkEntity(String entityJsonPointer) {
    ObjectNode entity = (ObjectNode) RdapJson.query(json, entityJsonPointer);
    String handle = RdapJson.optString(entity, "handle", "");
    if (!handle.equals("not applicable")) {
      return super.checkEntity(entityJsonPointer);
    } else {
      Set<String> publicIdsJsonPointers = getPointerFromJPath(entity, "$.publicIds[*]");
      if (!publicIdsJsonPointers.isEmpty()) {
        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
            .code(-49205)
            .value(getResultValue(entityJsonPointer))
            .message("A publicIds member is included in the entity with the registrar role.");

        results.add(builder.build(queryContext));
        return false;
      }
      return true;
    }
  }


  @Override
  public boolean doLaunch() {
    return getRegistrarEntitiesJsonPointers().size() > 0 && queryType
        .equals(RDAPQueryType.NAMESERVER);
  }
}
