package org.icann.rdapconformance.validator.workflow.profile.rdap_response.entity;

import org.icann.rdapconformance.validator.CommonUtils;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.EPPRoid;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.Set;

import static org.icann.rdapconformance.validator.CommonUtils.DASH;

public final class ResponseValidationTechHandle_2024 extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidationTechHandle_2024.class);

    public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'technical')]";
    public static final String ENTITY_TECH_HANDLE_PATH = "$.entities[?(@.roles contains 'technical')].handle";
    private static final String REDACTED_PATH = "$.redacted[*]";
    public static final String REGISTRY_TECH_ID = "Registry Tech ID";

    private Set<String> redactedPointersValue = null;
    private final RDAPQueryType queryType;
    private final RDAPDatasetService datasetService;
    private final QueryContext queryContext;

    public ResponseValidationTechHandle_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryType = qctx.getQueryType();
        this.datasetService = qctx.getDatasetService();
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_tech_handle_Validation";
    }

    @Override
    public boolean doLaunch() {
        return queryType.equals(RDAPQueryType.DOMAIN);
    }

    @Override
    public boolean doValidate() {
        if (getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
            return true;
        }

        // -65703: no handle present — verify the required redaction exists
        if (getPointerFromJPath(ENTITY_TECH_HANDLE_PATH).isEmpty()) {
            logger.info("Handle is NOT in the technical entity, verifying redacted array");
            return validateRedactedArrayForHandle();
        }

        boolean isValid = true;
        Set<String> entityPointers = getPointerFromJPath(ENTITY_ROLE_PATH);

        // Retrieve EPPRoid dataset once before the loop — it is invariant across iterations
        EPPRoid eppRoid = datasetService.get(EPPRoid.class);

        for (String jsonPointer : entityPointers) {
            ObjectNode entity = (ObjectNode) RdapJson.query(json, jsonPointer);

            if (!entity.has("handle")) {
                continue;
            }

            JsonNode handleObj = RdapJson.get(entity, "handle");
            if (textOf(handleObj) instanceof String handle) {
                if (!handle.matches(CommonUtils.HANDLE_PATTERN)) {
                    // -65700: format does not comply with RFC5730
                    results.add(RDAPValidationResult.builder()
                            .code(-65700)
                            .value(handle)
                            .message("The handle of the technical entity does not comply with the format "
                                    + "(\\w|_){1,80}-\\w{1,8} specified in RFC5730.")
                            .build(queryContext));
                    isValid = false;
                } else {
                    // -65701: format is valid, now check EPPROID
                    String roid = handle.substring(handle.indexOf(DASH) + 1);
                    if (eppRoid.isInvalid(roid)) {
                        results.add(RDAPValidationResult.builder()
                                .code(-65701)
                                .value(handle)
                                .message("The globally unique identifier in the technical entity handle is not registered in EPPROID.")
                                .build(queryContext));
                        isValid = false;
                    }
                }
            }
        }

        // -65702: handle is present but a "Registry Tech ID" redaction also exists
        ObjectNode redactedTechId = extractRedactedTechId();
        if (Objects.nonNull(redactedTechId)) {
            results.add(RDAPValidationResult.builder()
                    .code(-65702)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registry Tech ID was found but the technical handle was not redacted.")
                    .build(queryContext));
            isValid = false;
        }

        return isValid;
    }

    private boolean validateRedactedArrayForHandle() {
        ObjectNode redactedTechId = extractRedactedTechId();

        if (Objects.isNull(redactedTechId)) {
            results.add(RDAPValidationResult.builder()
                    .code(-65703)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registry Tech ID is required.")
                    .build(queryContext));
            return false;
        }

        return validateRedactedProperties(redactedTechId);
    }

    private boolean validateRedactedProperties(ObjectNode redactedTechId) {
        // If pathLang is absent or is "jsonpath", verify prePath
        try {
            JsonNode pathLangValue = RdapJson.get(redactedTechId, "pathLang");
            if (textOf(pathLangValue) instanceof String pathLang) {
                if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
                    if (isPrePathInvalid(redactedTechId)) {
                        return false;
                    }
                }
            }
        } catch (Exception e) {
            // pathLang is absent — still need to validate prePath
            logger.debug("pathLang is not found due to {}", e.getMessage());
            if (isPrePathInvalid(redactedTechId)) {
                return false;
            }
        }

        // -65706: method must be absent or "removal"
        JsonNode method = redactedTechId.get("method");

        if (method != null && !"removal".equals(RdapJson.valueToString(method))) {
            results.add(RDAPValidationResult.builder()
                    .code(-65706)
                    .value(RdapJson.toLegacyString(redactedTechId))
                    .message("Registry Tech ID redaction method must be removal if present.")
                    .build(queryContext));
            return false;
        }

        return true;
    }

    private boolean isPrePathInvalid(ObjectNode redactedTechId) {
        if (!redactedTechId.has("prePath")) {
            return false; // no prePath → valid, not invalid
        }

        JsonNode prePathValue = RdapJson.get(redactedTechId, "prePath");

        if (!(textOf(prePathValue) instanceof String prePath)) {
            results.add(RDAPValidationResult.builder()
                    .code(-65704)
                    .value(RdapJson.toLegacyString(redactedTechId))
                    .message("jsonpath is invalid for Registry Tech ID")
                    .build(queryContext));
            return true; // invalid
        }

        if (!isValidJsonPath(prePath)) {
            results.add(RDAPValidationResult.builder()
                    .code(-65704)
                    .value(RdapJson.toLegacyString(redactedTechId))
                    .message("jsonpath is invalid for Registry Tech ID")
                    .build(queryContext));
            return true; // invalid
        }

        var prePathPointer = getPointerFromJPath(prePath);
        if (prePathPointer != null && !prePathPointer.isEmpty()) {
            results.add(RDAPValidationResult.builder()
                    .code(-65705)
                    .value(RdapJson.toLegacyString(redactedTechId))
                    .message("jsonpath must evaluate to a zero set for redaction removal of Registry Tech ID.")
                    .build(queryContext));
            return true; // invalid
        }

        return false; // all good, not invalid
    }

    private ObjectNode extractRedactedTechId() {
        ObjectNode redactedTechId = null;
        redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        for (String redactedJsonPointer : redactedPointersValue) {
            try {
                ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
                ObjectNode name = RdapJson.optObject(redacted, "name");
                if (name == null) {
                    logger.debug("Redacted object at {} has no 'name' object, skipping", redactedJsonPointer);
                    continue;
                }
                var nameValue = name.get("type");
                if (textOf(nameValue) instanceof String redactedName) {
                    if (redactedName.trim().equalsIgnoreCase(REGISTRY_TECH_ID)) {
                        redactedTechId = redacted;
                        break;
                    }
                }
            } catch (Exception e) {
                logger.debug("Redacted object at {} is malformed, skipping: {}",
                        redactedJsonPointer, e.getMessage());
            }
        }
        return redactedTechId;
    }

    /**
     * Raw string of a JSON string node, {@code null} for any other value (legacy {@code instanceof String} check).
     */
    private static String textOf(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }
}
