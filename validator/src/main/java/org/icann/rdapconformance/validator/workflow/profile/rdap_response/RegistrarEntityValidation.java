package org.icann.rdapconformance.validator.workflow.profile.rdap_response;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.RegistrarEntityPublicIdsValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RegistrarId;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.node.ObjectNode;

public abstract class RegistrarEntityValidation extends
    RegistrarEntityPublicIdsValidation {

  private final RDAPDatasetService datasetService;


  // QueryContext constructor for production use
  public RegistrarEntityValidation(QueryContext queryContext,
      RDAPDatasetService datasetService, int code) {
    super(queryContext, code);
    this.datasetService = datasetService;
  }

  @Override
  protected boolean checkEntity(String entityJsonPointer) {
    boolean isValid = super.checkEntity(entityJsonPointer);
    isValid &= checkHandle(entityJsonPointer);
    return isValid;
  }

  private boolean checkHandle(String entityJsonPointer) {
    ObjectNode entity = (ObjectNode) RdapJson.query(json, entityJsonPointer);
    String handle = RdapJson.optString(entity, "handle", "");
    if (!isPositiveInteger(handle)) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(code - 2)
          .value(getResultValue(entityJsonPointer))
          .message("The handle of the entity with the registrar role is not a positive integer.");

      results.add(builder.build(queryContext));
      return false;
    }
    RegistrarId registrarId = datasetService.get(RegistrarId.class);
    if (!registrarId.containsId(Integer.parseInt(handle))) {
      RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
          .code(code -4)
          .value(getResultValue(entityJsonPointer))
          .message(
              "The handle references an IANA Registrar ID that does not exist in the registrarId.");

      results.add(builder.build(queryContext));
      return false;
    }
    return true;
  }

  @Override
  protected boolean checkPublicId(ObjectNode entity, String publicIdJsonPointer) {
    if (!super.checkPublicId(entity, publicIdJsonPointer)) {
      return false;
    }
    ObjectNode publicId = (ObjectNode) RdapJson.query(json, publicIdJsonPointer);
    String handle = RdapJson.optString(entity, "handle", "");
    if (isPositiveInteger(handle)) {
      // we would have another error if handle is not a positive integer
      String identifier = RdapJson.optString(publicId, "identifier", "");
      if (!handle.equals(identifier)) {
        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
            .code(code -3)
            .value(RdapJson.toLegacyString(entity))
            .message(
                "The identifier of the publicIds member of the entity with the registrar role "
                    + "is not equal to the handle member.");

        results.add(builder.build(queryContext));
        return false;
      }
    }
    return true;
  }
}
