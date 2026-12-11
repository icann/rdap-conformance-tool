package org.icann.rdapconformance.validator.workflow.profile.rdap_response.entity;

import org.icann.rdapconformance.validator.CommonUtils;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain.entities.EntityRegistryLookupService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.EPPRoid;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.Set;

import static org.icann.rdapconformance.validator.CommonUtils.DASH;

public final class ResponseValidationRegistrantHandle_2024 extends ProfileJsonValidation {
  private static final Logger logger = LoggerFactory.getLogger(ResponseValidationRegistrantHandle_2024.class);
  public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'registrant')]";
  public static final String ENTITY_REGISTRANT_HANDLE_PATH = "$.entities[?(@.roles contains 'registrant')].handle";
  private static final String REDACTED_PATH = "$.redacted[*]";
  private Set<String> redactedPointersValue = null;
  private final RDAPDatasetService datasetService;
  private final RDAPValidatorConfiguration config;
  private final RDAPQueryType queryType;
  private final EntityRegistryLookupService entityLookupService;
  private final QueryContext queryContext;

  public ResponseValidationRegistrantHandle_2024(QueryContext qctx) {
    super(qctx.getRdapResponseData(), qctx.getResults());
    this.config = qctx.getConfig();
    this.datasetService = qctx.getDatasetService();
    this.queryType = qctx.getQueryType();
    this.entityLookupService = new EntityRegistryLookupService(qctx.getDatasetService(), qctx.getConfig());
    this.queryContext = qctx;
  }

  @Override
  public String getGroupName() {
    return "rdapResponseProfile_registrant_handle_Validation";
  }

  @Override
  public boolean doLaunch() {
    return queryType.equals(RDAPQueryType.DOMAIN);
  }

  @Override
  public boolean doValidate() {
    return validateEntityPropertyObject();
  }

  private boolean validateEntityPropertyObject() {
    if (getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
      return true;
    }

    boolean isValid = true;
    try {
      Set<String> entityHandleJsonPointers = getPointerFromJPath(ENTITY_ROLE_PATH);

      if (getPointerFromJPath(ENTITY_REGISTRANT_HANDLE_PATH).isEmpty()) {
        logger.info("Handle is NOT in the entity object with the registrant, redacted validations");
        return validateRedactedArrayForHandle();
      }

      // Retrieve EPPRoid dataset once before the loop — it is invariant across iterations
      EPPRoid eppRoid = datasetService.get(EPPRoid.class);

      for (String jsonPointer : entityHandleJsonPointers) {
        ObjectNode entity = (ObjectNode) RdapJson.query(json, jsonPointer);
        if (textOf(RdapJson.get(entity, "handle")) instanceof String handle) {

          // For registrars: Only validate entities that exist in the domain registry
          if (config.isGtldRegistrar()) {
            String domainName = getDomainName();

            if (domainName != null) {
              boolean entityExistsInRegistry = entityLookupService.isEntityInThickRegistry(handle, domainName);

              if (!entityExistsInRegistry) {
                logger.debug("Skipping validation for registrant entity {} - not found in registry for domain {}",
                        handle, domainName);
                continue;
              }

              logger.debug("Registrant entity {} found in registry for domain {} - proceeding with validation",
                      handle, domainName);
            }
          }

          if (!handle.matches(CommonUtils.HANDLE_PATTERN)) {
            results.add(RDAPValidationResult.builder()
                    .code(-63100)
                    .value(getResultValue(entityHandleJsonPointers))
                    .message("The handle of the registrant does not comply with the format "
                            + "(\\w|_){1,80}-\\w{1,8} specified in RFC5730.")
                    .build(queryContext));
            isValid = false;
          } else {
            String roid = handle.substring(handle.indexOf(DASH) + 1);
            if (eppRoid.isInvalid(roid)) {
              results.add(RDAPValidationResult.builder()
                      .code(-63101)
                      .value(getResultValue(entityHandleJsonPointers))
                      .message("The globally unique identifier in the registrant handle is not registered in EPPROID.")
                      .build(queryContext));
              isValid = false;
            }
          }
        }
      }

      ObjectNode redactedHandleName = extractRedactedHandle();
      if (Objects.nonNull(redactedHandleName)) {
        results.add(RDAPValidationResult.builder()
                .code(-63106)
                .value(getResultValue(redactedPointersValue))
                .message("a redaction of type Registry Registrant ID was found but the registrant handle was not redacted.")
                .build(queryContext));
        isValid = false;
      }
    } catch (Exception e) {
      logger.debug("Entity handle is not found, next validations, Error: {}", e.getMessage());
      return validateRedactedArrayForHandle();
    }

    return isValid;
  }

  private boolean validateRedactedArrayForHandle() {
    ObjectNode redactedHandleName = extractRedactedHandle();

    if (Objects.isNull(redactedHandleName)) {
      results.add(RDAPValidationResult.builder()
              .code(-63102)
              .value(getResultValue(redactedPointersValue))
              .message("a redaction of type Registry Registrant ID is required.")
              .build(queryContext));
      return false;
    }

    return validateRedactedProperties(redactedHandleName);
  }

  private ObjectNode extractRedactedHandle() {
    ObjectNode redactedHandleName = null;
    redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
    for (String redactedJsonPointer : redactedPointersValue) {
      ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
      ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
      try {
        var nameValue = RdapJson.get(name, "type");
        if (textOf(nameValue) instanceof String redactedName) {
          if (redactedName.trim().equalsIgnoreCase("Registry Registrant ID")) {
            redactedHandleName = redacted;
            break;
          }
        }
      } catch (Exception e) {
        // FIXED: Don't fail immediately when encountering an exception
        // Real-world redacted arrays contain mixed objects:
        // - Some have name.type (e.g., "Registry Registrant ID", "Registrant Phone")
        // - Some have name.description (e.g., "Administrative Contact", "Technical Contact")
        // - The exception occurs when trying to extract "type" from objects that only have "description"
        // We should skip these objects and continue searching, not fail the entire validation
        logger.debug("Redacted object at {} does not have extractable type property, skipping: {}",
                redactedJsonPointer, e.getMessage());
      }
    }
    return redactedHandleName;
  }

  private boolean validateRedactedProperties(ObjectNode redactedHandleName) {
    if (Objects.isNull(redactedHandleName)) {
      logger.info("redactedHandleName object is null");
      return true;
    }

    // If the pathLang property is either absent or is present as a JSON string of “jsonpath” verify prePath
    try {
      logger.info("Extracting pathLang...");
      JsonNode pathLangValue = RdapJson.get(redactedHandleName, "pathLang");
      if (textOf(pathLangValue) instanceof String pathLang) {
        if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
          return validatePostPathBasedOnPathLangNode(redactedHandleName);
        }
      }
      return true;
    } catch (Exception e) {
      logger.debug("pathLang is not found due to {}", e.getMessage());
      return validatePostPathBasedOnPathLangNode(redactedHandleName);
    }
  }

  // Verify that the prePath property is either absent or is present with a valid JSONPath expression.
  private boolean validatePostPathBasedOnPathLangNode(ObjectNode redactedRegistrantName) {
    if (Objects.isNull(redactedRegistrantName)) {
      logger.info("redactedRegistrantName object for postPath validations is null");
      return true;
    }

    try {
      var prePathValue = RdapJson.get(redactedRegistrantName, "prePath");
      logger.info("prePath property is found, so verify value");
      if (textOf(prePathValue) instanceof String prePath) {
        if (!isValidJsonPath(prePath)) {
          logger.info("prePath is not a valid JSONPath expression");
          results.add(RDAPValidationResult.builder()
                  .code(-63103)
                  .value(getResultValue(redactedPointersValue))
                  .message("jsonpath is invalid for Registry Registrant ID.")
                  .build(queryContext));
          return false;
        }

        var prePathPointer = getPointerFromJPath(prePath);
        logger.info("prePath pointer with size {}", prePathPointer.size());

        if (prePathPointer != null && !prePathPointer.isEmpty()) {
          results.add(RDAPValidationResult.builder()
                  .code(-63104)
                  .value(RdapJson.toLegacyString(redactedRegistrantName))
                  .message("jsonpath must evaluate to a zero set for redaction by removal of Registry Registrant ID.")
                  .build(queryContext));
          return false;
        }
      }
    } catch (Exception e) {
      logger.debug("prePath property is not found, no validations defined. Error: {}", e.getMessage());
    }

    JsonNode method = null;
    try {
      method = RdapJson.get(redactedRegistrantName, "method");
    } catch (Exception e) {
      logger.info("method is absent: {}", e.getMessage());
    }

    if (method != null && !"removal".equals(RdapJson.valueToString(method))) {
      results.add(RDAPValidationResult.builder()
              .code(-63105)
              .value(RdapJson.toLegacyString(redactedRegistrantName))
              .message("Registry Registrant ID redaction method must be removal if present")
              .build(queryContext));
      return false;
    }

    return true;
  }

  /**
   * Extracts the domain name from the RDAP response.
   * @return Domain name (ldhName or unicodeName), or null if not found
   */
  private String getDomainName() {
    try {
      // Try ldhName first, then unicodeName as fallback
      if (json.has("ldhName")) {
        return RdapJson.getString(json, "ldhName");
      }
      if (json.has("unicodeName")) {
        return RdapJson.getString(json, "unicodeName");
      }
      return null;
    } catch (Exception e) {
      logger.debug("Error extracting domain name from response: {}", e.getMessage());
      return null;
    }
  }

    /**
     * Raw string of a JSON string node, {@code null} for any other value (legacy {@code instanceof String} check).
     */
    private static String textOf(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #validatePostPathBasedOnPathLangNode(ObjectNode)}.
     */
    public boolean validatePostPathBasedOnPathLang(org.json.JSONObject legacy) {
        return validatePostPathBasedOnPathLangNode(legacy == null ? null : RdapJson.parseObject(legacy.toString()));
    }
}
