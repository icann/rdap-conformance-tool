package org.icann.rdapconformance.validator.workflow.profile.rdap_response.vcard;

import org.apache.commons.lang3.StringUtils;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.Set;

public class ResponseValidation2Dot7Dot4Dot1_2024 extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot7Dot4Dot1_2024.class);
    public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'registrant')]";
    public static final String VCARD_FN_PATH = "$.entities[?(@.roles contains 'registrant')].vcardArray[1][?(@[0]=='fn')]";
    public static final String VCARD_PATH = "$.entities[?(@.roles contains 'registrant')].vcardArray[1]";
    private static final String REDACTED_PATH = "$.redacted[*]";
    private Set<String> vcardFnPointersValue = null;
    private Set<String> vcardPointersValue = null;
    private Set<String> redactedPointersValue = null;

    private final QueryContext queryContext;

    public ResponseValidation2Dot7Dot4Dot1_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_7_4_1_Validation";
    }

    @Override
    protected boolean doValidate() {
        return validateVcardFnPropertyObject();
    }

    private boolean validateVcardFnPropertyObject() {
        if(getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
            return true;
        }

        try {
            vcardFnPointersValue = getPointerFromJPath(VCARD_FN_PATH);
            vcardPointersValue = getPointerFromJPath(VCARD_PATH);
            redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
            logger.debug("vcardFnPointersValue size: {}", vcardFnPointersValue.size());

            if(vcardFnPointersValue.isEmpty()) {
                logger.debug("fn in vcard does not have values, validate redaction object");
                results.add(RDAPValidationResult.builder()
                        .code(-63200)
                        .value(getResultValue(vcardPointersValue))
                        .message("The fn property is required on the vcard for the registrant.")
                        .build(queryContext));
                return false;
            } else {
                for (String jsonPointer : vcardFnPointersValue) {
                    ArrayNode vcardFnArray = (ArrayNode) RdapJson.query(json, jsonPointer);
                    if(textOf(element(vcardFnArray, 3)) instanceof String fnValue) {
                        if(StringUtils.isEmpty(fnValue)) {
                            return validateRedactedArrayForFnValue();
                        } else {
                            return validateRedactedArrayForNotEmptyFnValue();
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.debug("vcard fn is not found, no validations for this case, Error: {}", e.getMessage());
            // If we can't find/parse the vcard fn property, we can't validate it
            // This should not be treated as an error - just return true to skip validation
            return true;
        }

        return true;
    }

    private boolean validateRedactedArrayForNotEmptyFnValue() {
        var redactedRegistrantName = extractRedactedRegistrantNameNode();
        if(Objects.nonNull(redactedRegistrantName)) {
            results.add(RDAPValidationResult.builder()
                    .code(-63205)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registrant Name was found but registrant fn property was not redacted.")
                    .build(queryContext));
            return false;
        }

        return true;
    }

    private boolean validateRedactedArrayForFnValue() {
        var redactedRegistrantName = extractRedactedRegistrantNameNode();
        if(Objects.isNull(redactedRegistrantName)) {
            results.add(RDAPValidationResult.builder()
                    .code(-63201)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registrant Name is required.")
                    .build(queryContext));

            return false;
        }

        return validateRedactedPropertiesNode(redactedRegistrantName);
    }

    private ObjectNode extractRedactedRegistrantNameNode() {
        ObjectNode redactedRegistrantName = null;
        if (redactedPointersValue == null) {
            redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        }
        for (String redactedJsonPointer : redactedPointersValue) {
            ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
            try {
                ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
                var nameValue = RdapJson.get(name, "type");
                if(textOf(nameValue) instanceof String redactedName) {
                    if(redactedName.trim().equalsIgnoreCase("Registrant Name")) {
                        redactedRegistrantName = redacted;
                        break; // Found the Registrant Name redaction, no need to continue
                    }
                }
            } catch (Exception e) {
                // FIXED: Don't fail immediately when encountering an exception
                // Real-world redacted arrays contain mixed objects:
                // - Some have name.type (e.g., "Registrant Name", "Registry Domain ID")
                // - Some have name.description (e.g., "Administrative Contact", "Technical Contact")
                // - The exception occurs when trying to extract "type" from objects that only have "description"
                // We should skip these objects and continue searching, not fail the entire validation
                logger.debug("Redacted object at {} does not have extractable type property, skipping: {}",
                           redactedJsonPointer, e.getMessage());
                continue; // Continue checking other redacted objects instead of failing
            }

        }
        return redactedRegistrantName;
    }

    private boolean validateRedactedPropertiesNode(ObjectNode redactedRegistrantName) {
        if(Objects.isNull(redactedRegistrantName)) {
            logger.debug("redactedRegistrantName object is null");
            return true;
        }

        JsonNode pathLangValue;

        // If the pathLang property is either absent or is present as a JSON string of “jsonpath” verify postPath
        try {
            logger.debug("Extracting pathLang...");
            pathLangValue = RdapJson.get(redactedRegistrantName, "pathLang");
            if(textOf(pathLangValue) instanceof String pathLang) {
                if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
                    return validatePostPathBasedOnPathLangNode(redactedRegistrantName);
                }
            }
            return true;
        } catch (Exception e) {
            logger.debug("pathLang is not found due to {}", e.getMessage());
            return validatePostPathBasedOnPathLangNode(redactedRegistrantName);
        }
    }

    // Verify that the postPath property is either absent or is present with a valid JSONPath expression.
    private boolean validatePostPathBasedOnPathLangNode(ObjectNode redactedRegistrantName) {
        if(Objects.isNull(redactedRegistrantName)) {
            logger.debug("redactedRegistrantName object for postPath validations is null");
            return true;
        }

        try {
            var postPathValue = RdapJson.get(redactedRegistrantName, "postPath");
            logger.debug("postPath property is found, so verify value");
            if(textOf(postPathValue) instanceof String postPath) {
                try {
                    var postPathPointer = getPointerFromJPath(postPath);
                    logger.debug("postPath pointer with size {}", postPathPointer.size());
                    if(postPathPointer.isEmpty()) {
                        results.add(RDAPValidationResult.builder()
                                .code(-63203)
                                .value(getResultValue(redactedPointersValue))
                                .message("jsonpath must evaluate to non-empty set for redaction by empty value of Registrant Name.")
                                .build(queryContext));
                        return false;
                    }
                } catch (Exception e) {
                    logger.debug("postPath is not a valid JSONPath expression, Error: {}", e.getMessage());
                    results.add(RDAPValidationResult.builder()
                            .code(-63202)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath is invalid for Registrant Name.")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("postPath property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return validateMethodPropertyNode(redactedRegistrantName);
    }

    // Verify that the method property is either absent or is present as is a JSON string of “emptyValue”.
    private boolean validateMethodPropertyNode(ObjectNode redactedRegistrantName) {
        if(Objects.isNull(redactedRegistrantName)) {
            logger.debug("redactedPhone object for method validations is null");
            return true;
        }

        try {
            var methodValue = RdapJson.get(redactedRegistrantName, "method");
            logger.debug("method property is found, so verify value");
            if(textOf(methodValue) instanceof String method) {
                if(!method.trim().equalsIgnoreCase("emptyValue")) {
                    results.add(RDAPValidationResult.builder()
                            .code(-63204)
                            .value(getResultValue(redactedPointersValue))
                            .message("Registrant Name redaction method must be emptyValue.")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("method property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return true;
    }

    /**
     * Raw string of a JSON string node, {@code null} for any other value (legacy {@code instanceof String} check).
     */
    private static String textOf(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }

    /**
     * {@code JSONArray#get(index)}: fails when the index is out of range.
     */
    private static JsonNode element(JsonNode array, int index) {
        JsonNode value = array.get(index);
        if (value == null) {
            throw new RdapJsonException("JSONArray[" + index + "] not found.");
        }
        return value;
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #extractRedactedRegistrantNameNode()}.
     */
    private org.json.JSONObject extractRedactedRegistrantName() {
        ObjectNode node = extractRedactedRegistrantNameNode();
        return node == null ? null : new org.json.JSONObject(RdapJson.toLegacyString(node));
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #validateRedactedPropertiesNode(ObjectNode)}.
     */
    private boolean validateRedactedProperties(org.json.JSONObject legacy) {
        return validateRedactedPropertiesNode(legacy == null ? null : RdapJson.parseObject(legacy.toString()));
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #validatePostPathBasedOnPathLangNode(ObjectNode)}.
     */
    private boolean validatePostPathBasedOnPathLang(org.json.JSONObject legacy) {
        return validatePostPathBasedOnPathLangNode(legacy == null ? null : RdapJson.parseObject(legacy.toString()));
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #validateMethodPropertyNode(ObjectNode)}.
     */
    private boolean validateMethodProperty(org.json.JSONObject legacy) {
        return validateMethodPropertyNode(legacy == null ? null : RdapJson.parseObject(legacy.toString()));
    }
}
