package org.icann.rdapconformance.validator.workflow.profile.rdap_response.vcard;

import org.icann.rdapconformance.validator.CommonUtils;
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

public class ResponseValidation2Dot7Dot4Dot8_2024 extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot7Dot4Dot8_2024.class);
    public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'registrant')]";
    public static final String VCARD_VOICE_PATH = "$.entities[?(@.roles contains 'registrant')].vcardArray[1][?(@[1].type=='voice')]";
    private static final String TEL_PROPERTY = "tel";
    private static final String VOICE_TYPE = "voice";
    private static final String REGISTRANT_PHONE_TYPE = "Registrant Phone";
    private static final String REDACTED_PATH = "$.redacted[*]";
    private Set<String> redactedPointersValue = null;
    private boolean isValid = true;

    private final QueryContext queryContext;

    public ResponseValidation2Dot7Dot4Dot8_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_7_4_8_Validation";
    }

    @Override
    protected boolean doValidate() {
        return validateVcardVoiceInTelPropertyObject();
    }

    private boolean validateVcardVoiceInTelPropertyObject() {
        if(getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
            return true;
        }

        try {
            // Use custom method to find voice tel properties that handles both string and array types
            boolean hasVoiceTel = hasVoiceTelProperty();
            logger.debug("hasVoiceTel: {}", hasVoiceTel);

            if(!hasVoiceTel) {
                logger.debug("voice tel in vcard does not have values, validate redaction object");
                return validateRedactedArrayForNoVoiceValue();
            } else {
                logger.info("voice tel in vcard has values, validate no redaction object");
                return validateRedactedArrayForVoiceValue();
            }

        } catch (Exception e) {
            logger.debug("vcard voice is not found, validations for this case");
            return validateRedactedArrayForNoVoiceValue();
        }
    }
    
    private boolean validateRedactedArrayForVoiceValue() {
        ObjectNode redactedPhone = extractRedactedPhoneObject();
        if(Objects.nonNull(redactedPhone)) {
            results.add(RDAPValidationResult.builder()
                    .code(-63704)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registrant Phone was found but the phone was not redacted.")
                    .build(queryContext));

            return false;
        }
        return true;
    }

    private boolean validateRedactedArrayForNoVoiceValue() {
        ObjectNode redactedPhone = extractRedactedPhoneObject();
        if(Objects.isNull(redactedPhone)) {
            results.add(RDAPValidationResult.builder()
                    .code(-63700)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registrant Phone is required.")
                    .build(queryContext));

            return false;
        }

        return validateRedactedProperties(redactedPhone);
    }

    private ObjectNode extractRedactedPhoneObject() {
        ObjectNode redactedPhone = null;
        redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        for (String redactedJsonPointer : redactedPointersValue) {
            ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
            ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
            try {
                var nameValue = RdapJson.get(name, "type");
                if(textOf(nameValue) instanceof String redactedName) {
                    if(redactedName.trim().equalsIgnoreCase(REGISTRANT_PHONE_TYPE)) {
                        redactedPhone = redacted;
                        break; // Found the Registrant Phone redaction, no need to continue
                    }
                }
            } catch (Exception e) {
                // FIXED: Don't fail immediately when encountering an exception
                // Real-world redacted arrays contain mixed objects:
                // - Some have name.type (e.g., "Registrant Phone", "Registry Domain ID")
                // - Some have name.description (e.g., "Administrative Contact", "Technical Contact")
                // - The exception occurs when trying to extract "type" from objects that only have "description"
                // We should skip these objects and continue searching, not fail the entire validation
                logger.debug("Redacted object at {} does not have extractable type property, skipping: {}",
                           redactedJsonPointer, e.getMessage());
                continue; // Continue checking other redacted objects instead of failing
            }
        }
        return redactedPhone;
    }

    private boolean validateRedactedProperties(ObjectNode redactedPhone) {
        if(Objects.isNull(redactedPhone)) {
            logger.debug("redactedPhone object is null");
            return true;
        }

        JsonNode pathLangValue;

        // If the pathLang property is either absent or is present as a JSON string of “jsonpath” verify prePath
        try {
            logger.debug("Extracting pathLang...");
            pathLangValue = RdapJson.get(redactedPhone, "pathLang");
            if(textOf(pathLangValue) instanceof String pathLang) {
                if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
                    return validatePrePathBasedOnPathLang(redactedPhone);
                }
            }
            return true;
        } catch (Exception e) {
            logger.debug("pathLang is not found due to {}", e.getMessage());
            return validatePrePathBasedOnPathLang(redactedPhone);
        }
    }

    // Verify that the prePath property is either absent or is present with a valid JSONPath expression.
    private boolean validatePrePathBasedOnPathLang(ObjectNode redactedPhone) {
        if(Objects.isNull(redactedPhone)) {
            logger.debug("redactedPhone object for prePath validations is null");
            return true;
        }

        try {
            var prePathValue = RdapJson.get(redactedPhone, "prePath");
            logger.debug("prePath property is found, so verify value");
            if(textOf(prePathValue) instanceof String prePath) {
                try {
                    var prePathPointer = getPointerFromJPath(prePath);
                    logger.debug("prePath pointer with size {}", prePathPointer.size());
                    if(!prePathPointer.isEmpty()) {
                        results.add(RDAPValidationResult.builder()
                                .code(-63702)
                                .value(getResultValue(redactedPointersValue))
                                .message("jsonpath must evaluate to a zero set for redaction by removal of Registrant Phone.")
                                .build(queryContext));
                        isValid = false;
                        return validateMethodProperty(redactedPhone);
                    }
                } catch (Exception e) {
                    // prePath is not a valid JSONPath expression
                    results.add(RDAPValidationResult.builder()
                            .code(-63701)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath is invalid for Registrant Phone.")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("prePath property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return validateMethodProperty(redactedPhone);
    }

    // Verify that the method property is either absent or is present as is a JSON string of “removal”.
    private boolean validateMethodProperty(ObjectNode redactedPhone) {
        if(Objects.isNull(redactedPhone)) {
            logger.debug("redactedPhone object for method validations is null");
            return true;
        }

        try {
            var methodValue = RdapJson.get(redactedPhone, "method");
            logger.debug("method property is found, so verify value");
            if(textOf(methodValue) instanceof String method) {
                if(!method.trim().equalsIgnoreCase("removal")) {
                    results.add(RDAPValidationResult.builder()
                            .code(-63703)
                            .value(getResultValue(redactedPointersValue))
                            .message("Registrant Phone redaction method must be removal if present")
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
     * Custom method to check if registrant entity has tel property with voice type.
     * This method properly handles both string and array type parameters.
     */
    private boolean hasVoiceTelProperty() {
        try {
            // Get registrant entities
            Set<String> registrantEntities = getPointerFromJPath(ENTITY_ROLE_PATH);
            if (registrantEntities.isEmpty()) {
                return false;
            }

            // Check each registrant entity for voice tel properties
            for (String entityPointer : registrantEntities) {
                ObjectNode entity = (ObjectNode) RdapJson.query(json, entityPointer);
                ArrayNode vcardArray = RdapJson.optArray(entity, "vcardArray");

                if (vcardArray != null && vcardArray.size() > CommonUtils.ONE) {
                    ArrayNode vcardProperties = arrayAt(vcardArray, CommonUtils.ONE);

                    // Iterate through vcard properties to find tel properties
                    for (int i = CommonUtils.ZERO; i < vcardProperties.size(); i++) {
                        try {
                            ArrayNode property = arrayAt(vcardProperties, i);
                            if (property.size() >= 2 && TEL_PROPERTY.equals(stringAt(property, CommonUtils.ZERO))) {
                                ObjectNode params = objectAt(property, CommonUtils.ONE);
                                JsonNode type = params.get("type");

                                if (hasVoiceType(type)) {
                                    return true;
                                }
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
            logger.debug("Error checking for voice tel property: {}", e.getMessage());
            return false;
        }

        return false;
    }

    /**
     * Check if a type value contains "voice", handling both string and array cases.
     */
    private boolean hasVoiceType(JsonNode type) {
        if (type == null) {
            return false;
        }

        if (type.isString()) {
            return VOICE_TYPE.equals(type.asString());
        } else if (type instanceof ArrayNode) {
            ArrayNode typeArray = (ArrayNode) type;
            for (int i = CommonUtils.ZERO; i < typeArray.size(); i++) {
                try {
                    if (VOICE_TYPE.equals(stringAt(typeArray, i))) {
                        return true;
                    }
                } catch (Exception e) {
                    // Skip non-string elements
                    continue;
                }
            }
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
     * {@code JSONArray#getJSONObject(index)}.
     */
    private static ObjectNode objectAt(JsonNode array, int index) {
        if (element(array, index) instanceof ObjectNode value) {
            return value;
        }
        throw new RdapJsonException("JSONArray[" + index + "] is not a JSONObject.");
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
}
