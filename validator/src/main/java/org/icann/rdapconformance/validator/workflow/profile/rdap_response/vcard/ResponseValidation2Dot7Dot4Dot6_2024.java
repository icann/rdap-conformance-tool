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

public class ResponseValidation2Dot7Dot4Dot6_2024 extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot7Dot4Dot6_2024.class);
    public static final String VCARD_ADDRESS_PATH = "$.entities[?(@.roles contains 'registrant')].vcardArray[1][?(@[0]=='adr')]";
    public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'registrant')]";
    private static final String REDACTED_PATH = "$.redacted[*]";
    private Set<String> redactedPointersValue = null;

    private final QueryContext queryContext;

    public ResponseValidation2Dot7Dot4Dot6_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_7_4_6_Validation";
    }

    @Override
    protected boolean doValidate() {
        return validateVcardPostalCodeAddressPropertyObject();
    }

    private boolean validateVcardPostalCodeAddressPropertyObject() {
        if(getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
            return true;
        }

        try {
            Set<String> vcardAddressPointersValue = getPointerFromJPath(VCARD_ADDRESS_PATH);
            logger.debug("vcardAddressPointersValue size: {}", vcardAddressPointersValue.size());

            if(vcardAddressPointersValue.isEmpty()) {
                logger.debug("address in vcard does not have values, no validations");
                return true;
            }

            for (String jsonPointer : vcardAddressPointersValue) {
                ArrayNode vcardAddressArray = (ArrayNode) RdapJson.query(json, jsonPointer);
                ArrayNode vcardAddressValuesArray = (ArrayNode) element(vcardAddressArray, 3);
                if(textOf(element(vcardAddressValuesArray, 5)) instanceof String postalCode) {
                    if(StringUtils.isEmpty(postalCode)) {
                        logger.info("postalCode address is present but empty, verify redacted array for empty value");
                        return validateRedactedArrayForEmptyPostalCodeValue();
                    } else {
                        logger.info("postalCode address is present and not empty, verify redacted array for not empty value");
                        return validateRedactedArrayForNotEmptyPostalCodeValue();
                    }
                } else {
                    logger.debug("postalCode address is not present");
                    results.add(RDAPValidationResult.builder()
                            .code(-63600)
                            .value(getResultValue(vcardAddressPointersValue))
                            .message("The postal code value of the adr property is required on the vcard for the registrant.")
                            .build(queryContext));
                    return false;
                }
            }

            return true;

        } catch (Exception e) {
            logger.debug("vcard address is not found, no validations for this case");
        }

        return true;
    }

    private boolean validateRedactedArrayForNotEmptyPostalCodeValue() {
        ObjectNode redactedPostalCode = extractRedactedPostalCodeObject();
        if(Objects.nonNull(redactedPostalCode)) {
            results.add(RDAPValidationResult.builder()
                    .code(-63605)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registrant Postal Code was found but the postal code was not redacted.")
                    .build(queryContext));

            return false;
        }
        return true;
    }

    private boolean validateRedactedArrayForEmptyPostalCodeValue() {
        ObjectNode redactedPostalCode = extractRedactedPostalCodeObject();
        if(Objects.isNull(redactedPostalCode)) {
            results.add(RDAPValidationResult.builder()
                    .code(-63601)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Registrant Postal Code is required.")
                    .build(queryContext));

            return false;
        }

        return validateRedactedProperties(redactedPostalCode);
    }

    private ObjectNode extractRedactedPostalCodeObject() {
        ObjectNode redactedPostalCode = null;
        redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        for (String redactedJsonPointer : redactedPointersValue) {
            ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
            ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
            try {
                var nameValue = RdapJson.get(name, "type");
                if(textOf(nameValue) instanceof String redactedName) {
                    if(redactedName.trim().equalsIgnoreCase("Registrant Postal Code")) {
                        redactedPostalCode = redacted;
                        break; // Found the Registrant Postal Code redaction, no need to continue
                    }
                }
            } catch (Exception e) {
                // FIXED: Don't fail immediately when encountering an exception
                // Real-world redacted arrays contain mixed objects:
                // - Some have name.type (e.g., "Registrant Postal Code", "Registry Domain ID")
                // - Some have name.description (e.g., "Administrative Contact", "Technical Contact")
                // - The exception occurs when trying to extract "type" from objects that only have "description"
                // We should skip these objects and continue searching, not fail the entire validation
                logger.debug("Redacted object at {} does not have extractable type property, skipping: {}",
                           redactedJsonPointer, e.getMessage());
                continue; // Continue checking other redacted objects instead of failing
            }
        }
        return redactedPostalCode;
    }

    private boolean validateRedactedProperties(ObjectNode redactedPostalCode) {
        if(Objects.isNull(redactedPostalCode)) {
            logger.debug("redactedPostalCode object is null");
            return true;
        }

        JsonNode pathLangValue;

        // If the pathLang property is either absent or is present as a JSON string of “jsonpath” verify postPath
        try {
            logger.debug("Extracting pathLang...");
            pathLangValue = RdapJson.get(redactedPostalCode, "pathLang");
            if(textOf(pathLangValue) instanceof String pathLang) {
                if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
                    return validatePostPathBasedOnPathLang(redactedPostalCode);
                }
            }
            return true;
        } catch (Exception e) {
            logger.debug("pathLang is not found due to {}", e.getMessage());
            return validatePostPathBasedOnPathLang(redactedPostalCode);
        }
    }

    // Verify that the postPath property is present with a valid JSONPath expression.
    private boolean validatePostPathBasedOnPathLang(ObjectNode redactedPostalCode) {
        if(Objects.isNull(redactedPostalCode)) {
            logger.debug("redactedPostalCode object for postPath validations is null");
            return true;
        }

        try {
            var postPathValue = RdapJson.get(redactedPostalCode, "postPath");
            logger.debug("postPath property is found, so verify value");
            if(textOf(postPathValue) instanceof String postPath) {
                try {
                    var postPathPointer = getPointerFromJPath(postPath);
                    logger.debug("postPath pointer with size {}", postPathPointer.size());
                    if(postPathPointer.isEmpty()) {
                        results.add(RDAPValidationResult.builder()
                                .code(-63603)
                                .value(getResultValue(redactedPointersValue))
                                .message("jsonpath must evaluate to non-empty set for redaction by empty value of Registrant Postal Code.")
                                .build(queryContext));
                        return false;
                    }
                } catch (Exception e) {
                    // postPath is not a valid JSONPath expression
                    results.add(RDAPValidationResult.builder()
                            .code(-63602)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath is invalid for Registrant Postal Code.")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("postPath property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return validateMethodProperty(redactedPostalCode);
    }

    // Verify that the method property is present as is a JSON string of “emptyValue”.
    private boolean validateMethodProperty(ObjectNode redactedPostalCode) {
        if(Objects.isNull(redactedPostalCode)) {
            logger.debug("redactedPostalCode object for method validations is null");
            return true;
        }

        try {
            var methodValue = RdapJson.get(redactedPostalCode, "method");
            logger.debug("method property is found, so verify value");
            if(textOf(methodValue) instanceof String method) {
                if(!method.trim().equalsIgnoreCase("emptyValue")) {
                    results.add(RDAPValidationResult.builder()
                            .code(-63604)
                            .value(getResultValue(redactedPointersValue))
                            .message("Registrant Postal Code redaction method must be emptyValue")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("message property is not found, no validations defined. Error: {}", e.getMessage());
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
}
