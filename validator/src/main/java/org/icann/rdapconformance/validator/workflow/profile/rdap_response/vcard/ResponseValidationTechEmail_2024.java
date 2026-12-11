package org.icann.rdapconformance.validator.workflow.profile.rdap_response.vcard;

import org.icann.rdapconformance.validator.CommonUtils;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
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

public class ResponseValidationTechEmail_2024 extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidationTechEmail_2024.class);
    public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'technical')]";
    private static final String EMAIL_PROPERTY = "email";
    private static final String TECH_EMAIL_TYPE = "Tech Email";
    private static final String REDACTED_PATH = "$.redacted[*]";
    private Set<String> redactedPointersValue = null;
    private boolean isValid = true;
    private final RDAPValidatorConfiguration configuration;

    private final QueryContext queryContext;

    public ResponseValidationTechEmail_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.configuration = qctx.getConfig();
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_Tech_Email_Validation";
    }

    @Override
    protected boolean doValidate() {
        return validateVcardEmailPropertyObject();
    }

    @Override
    public boolean doLaunch() {
        return configuration.isGtldRegistry();
    }

    private boolean validateVcardEmailPropertyObject() {
        if(getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
            return true;
        }

        try {
            // Use custom method to find email properties that handles both string and array types
            boolean hasEmail = hasEmailProperty();
            logger.debug("hasEmail: {}", hasEmail);

            if(!hasEmail) {
                logger.debug("email in vcard does not have values, validate redaction object needed");
                return validateRedactedArrayForNoEmailValue();
            } else {
                logger.debug("email in vcard has values, no redaction object validation needed");
                return validateRedactedArrayForEmailValue();
            }

        } catch (Exception e) {
            logger.debug("vcard email was not able to be extracted due to {}", e.getMessage());
        }

        return true;
    }

    public boolean validateRedactedArrayForEmailValue() {
        ObjectNode redactedEmail = extractRedactedEmailObjectNode();
        if(Objects.nonNull(redactedEmail)) {
            // First validate the redaction properties before reporting -65503
            boolean redactionValid = validateRedactedPropertiesNode(redactedEmail);

            // Only add -65503 if the redaction properties are valid
            // If redaction properties are invalid, the validateRedactedProperties method will have added appropriate errors
            if (redactionValid) {
                results.add(RDAPValidationResult.builder()
                        .code(-65503)
                        .value(getResultValue(redactedPointersValue))
                        .message("a redaction of type Tech Email was found but email was not redacted.")
                        .build(queryContext));
                return false;
            }

            // Return false as there were validation errors in redaction properties
            return false;
        }

        return true;
    }

    private boolean validateRedactedArrayForNoEmailValue() {
        ObjectNode redactedEmail = extractRedactedEmailObjectNode();
        if(Objects.isNull(redactedEmail)) {
            // For Tech Email, we don't require a redaction if email is not present
            // This differs from Registrant Email which requires redaction
            return true;
        }

        return validateRedactedPropertiesNode(redactedEmail);
    }

    private ObjectNode extractRedactedEmailObjectNode() {
        ObjectNode redactedEmail = null;
        redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        for (String redactedJsonPointer : redactedPointersValue) {
            ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
            try {
                ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
                var nameValue = RdapJson.get(name, "type");
                if(textOf(nameValue) instanceof String redactedName) {
                    if(redactedName.trim().equalsIgnoreCase(TECH_EMAIL_TYPE)) {
                        redactedEmail = redacted;
                        break; // Found the Tech Email redaction, no need to continue
                    }
                }
            } catch (Exception e) {
                // FIXED: Don't fail immediately when encountering an exception
                // Real-world redacted arrays contain mixed objects:
                // - Some have name.type (e.g., "Tech Email", "Registry Domain ID")
                // - Some have name.description (e.g., "Administrative Contact", "Technical Contact")
                // - The exception occurs when trying to extract "type" from objects that only have "description"
                // We should skip these objects and continue searching, not fail the entire validation
                logger.debug("Redacted object at {} does not have extractable type property, skipping: {}",
                           redactedJsonPointer, e.getMessage());
                continue; // Continue checking other redacted objects instead of failing
            }
        }
        return redactedEmail;
    }

    private boolean validateRedactedPropertiesNode(ObjectNode redactedEmail) {
        if(Objects.isNull(redactedEmail)) {
            logger.debug("redactedEmail object is null");
            return true;
        }

        JsonNode pathLangValue;

        // if the pathLang property is either absent or is present as a JSON string of "jsonpath",
        // then verify that the prePath property is either absent or is present with a valid JSONPath expression
        try {
            logger.debug("Extracting pathLang...");
            pathLangValue = RdapJson.get(redactedEmail, "pathLang");
            if(textOf(pathLangValue) instanceof String pathLang) {
                if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
                    return validatePrePathBasedOnPathLangNode(redactedEmail);
                }
            }
            return true;
        } catch (Exception e) {
            logger.debug("pathLang is not found due to {}", e.getMessage());
            return validatePrePathBasedOnPathLangNode(redactedEmail);
        }
    }

    // Verify that the prePath property is either absent or is present with a valid JSONPath expression.
    private boolean validatePrePathBasedOnPathLangNode(ObjectNode redactedEmail) {
        if(Objects.isNull(redactedEmail)) {
            logger.debug("redactedEmail object for prePath validations is null");
            return true;
        }

        try {
            var prePathValue = RdapJson.get(redactedEmail, "prePath");
            logger.debug("prePath property is found, so verify value");
            if(textOf(prePathValue) instanceof String prePath) {
                if(!isValidJsonPath(prePath)) {
                    logger.debug("prePath is not a valid JSONPath expression");
                    results.add(RDAPValidationResult.builder()
                            .code(-65500)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath is invalid for Tech Email")
                            .build(queryContext));
                    return false;
                }

                var prePathPointer = getPointerFromJPath(prePath);
                logger.debug("prePath pointer with size {}", prePathPointer.size());
                if(!prePathPointer.isEmpty()) {
                    results.add(RDAPValidationResult.builder()
                            .code(-65501)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath must evaluate to a zero set for redaction by removal of Tech Email.")
                            .build(queryContext));
                    isValid = false;
                    return validateMethodPropertyNode(redactedEmail);
                }
            }
        } catch (Exception e) {
            logger.debug("prePath property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return validateMethodPropertyNode(redactedEmail);
    }

    // Verify that the method property is either absent or is present as is a JSON string of "removal".
    private boolean validateMethodPropertyNode(ObjectNode redactedEmail) {
        if(Objects.isNull(redactedEmail)) {
            logger.debug("redactedEmail object for method validations is null");
            return true;
        }

        try {
            var methodValue = RdapJson.get(redactedEmail, "method");
            logger.debug("method property is found, so verify value");
            if(textOf(methodValue) instanceof String method) {
                if(!method.trim().equalsIgnoreCase("removal")) {
                    results.add(RDAPValidationResult.builder()
                            .code(-65502)
                            .value(getResultValue(redactedPointersValue))
                            .message("Tech Email redaction method must be removal if present")
                            .build(queryContext));
                    isValid = false;
                }
            }
        } catch (Exception e) {
            logger.debug("method property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return isValid;
    }

    /**
     * Custom method to check if technical entity has email property.
     * This method properly handles both string and array type parameters.
     */
    public boolean hasEmailProperty() {
        try {
            // Get technical entities
            Set<String> technicalEntities = getPointerFromJPath(ENTITY_ROLE_PATH);
            if (technicalEntities.isEmpty()) {
                return false;
            }

            // Check each technical entity with email properties
            for (String entityPointer : technicalEntities) {
                ObjectNode entity = (ObjectNode) RdapJson.query(json, entityPointer);
                ArrayNode vcardArray = RdapJson.optArray(entity, "vcardArray");

                if (vcardArray != null && vcardArray.size() > CommonUtils.ONE) {
                    ArrayNode vcardProperties = arrayAt(vcardArray, CommonUtils.ONE);

                    // Iterate through vcard properties to find email properties
                    for (int i = CommonUtils.ZERO; i < vcardProperties.size(); i++) {
                        try {
                            ArrayNode property = arrayAt(vcardProperties, i);
                            if (property.size() >= 2 && EMAIL_PROPERTY.equals(stringAt(property, CommonUtils.ZERO))) {
                                return true;
                            }
                        } catch (Exception e) {
                            // Skip malformed properties, continue searching
                            logger.debug("Skipping malformed vcard property at index {}: {}", i, e.getMessage());
                            continue;
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.debug("Error checking for email property: {}", e.getMessage());
            return false;
        }

        return false;
    }

    /**
     * {@code JSONArray#getJSONArray(index)}.
     */
    private static ArrayNode arrayAt(JsonNode array, int index) {
        if (element(array, index) instanceof ArrayNode value) {
            return value;
        }
        throw new RdapJsonException("JSONArray[" + index + "] is not a JSONArray.");
    }

    /**
     * {@code JSONArray#getString(index)}.
     */
    private static String stringAt(JsonNode array, int index) {
        JsonNode value = element(array, index);
        if (value.isString()) {
            return value.asString();
        }
        throw new RdapJsonException("JSONArray[" + index + "] is not a String.");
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
     * Test-facing org.json adapter; delegates to {@link #extractRedactedEmailObjectNode()}.
     */
    public org.json.JSONObject extractRedactedEmailObject() {
        ObjectNode node = extractRedactedEmailObjectNode();
        return node == null ? null : new org.json.JSONObject(RdapJson.toLegacyString(node));
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #validateRedactedPropertiesNode(ObjectNode)}.
     */
    public boolean validateRedactedProperties(org.json.JSONObject legacy) {
        return validateRedactedPropertiesNode(legacy == null ? null : RdapJson.parseObject(legacy.toString()));
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #validatePrePathBasedOnPathLangNode(ObjectNode)}.
     */
    public boolean validatePrePathBasedOnPathLang(org.json.JSONObject legacy) {
        return validatePrePathBasedOnPathLangNode(legacy == null ? null : RdapJson.parseObject(legacy.toString()));
    }

    /**
     * Test-facing org.json adapter; delegates to {@link #validateMethodPropertyNode(ObjectNode)}.
     */
    public boolean validateMethodProperty(org.json.JSONObject legacy) {
        return validateMethodPropertyNode(legacy == null ? null : RdapJson.parseObject(legacy.toString()));
    }
}
