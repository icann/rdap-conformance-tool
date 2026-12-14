package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import java.util.Objects;
import java.util.Set;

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

import static org.icann.rdapconformance.validator.CommonUtils.THREE;
import static org.icann.rdapconformance.validator.CommonUtils.ZERO;

public class ResponseValidation2Dot7Dot6Dot1_2024 extends ProfileJsonValidation {

    public static final String ENTITY_TECHNICAL_ROLE_PATH = "$.entities[?(@.roles contains 'technical')]";
    public static final String VCARD_ARRAY_PATH = "$.entities[?(@.roles contains 'technical')].vcardArray";
    private static final String REDACTED_PATH = "$.redacted[*]";
    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot7Dot6Dot1_2024.class);
    public static final String FN = "fn";

    private final QueryContext queryContext;

    public ResponseValidation2Dot7Dot6Dot1_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_7_6_1_Validation";
    }

    @Override
    protected boolean doValidate() {
        if(getPointerFromJPath(ENTITY_TECHNICAL_ROLE_PATH).isEmpty()) {
            return true;
        }

        boolean isValid = true;

        // First, check if "Tech Name" redaction exists globally
        ObjectNode redactedTechName = null;
        Set<String> redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        for (String redactedJsonPointer : redactedPointersValue) {
            ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
            try {
                ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
                JsonNode type = RdapJson.get(name, "type");
                if (type.isString()) {
                    String redactedName = type.asString();
                    if (redactedName.trim().equalsIgnoreCase("Tech Name")) {
                        redactedTechName = redacted;
                        break;
                    }
                }
            } catch (Exception e) {
                logger.debug("Skipping malformed redacted object: {}", e.getMessage());
                continue;
            }
        }

        // Track validation state across all technical entities
        boolean anyTechEntityHasEmptyFn = false;
        boolean anyTechEntityHasNonEmptyFn = false;
        boolean anyTechEntityMissingFn = false;

        for (String vcardArrayPointer : getPointerFromJPath(VCARD_ARRAY_PATH)) {
            ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, vcardArrayPointer);

            boolean hasFn = false;
            boolean isFnEmpty = false;

            ArrayNode vcard = (ArrayNode) element(vcardArray, 1);

            for (int i = 0; i < vcard.size(); i++) {
                ArrayNode categoryArray = (ArrayNode) vcard.get(i);
                String property = RdapJson.valueToString(element(categoryArray, ZERO));

                if (FN.equals(property)) {
                    hasFn = true;

                    try {
                        isFnEmpty = RdapJson.valueToString(element(categoryArray, THREE)).isEmpty();
                    } catch (Exception e) {
                        isFnEmpty = true;
                    }

                    break;
                }
            }

            if (!hasFn) {
                logger.debug("adding 65000, value = {}", vcardArray);
                results.add(RDAPValidationResult.builder()
                    .code(-65000)
                    .value(RdapJson.toLegacyString(vcardArray))
                    .message("The fn property is required on the vcard for the technical contact.")
                    .build(queryContext));

                isValid = false;
                anyTechEntityMissingFn = true;
            } else {
                if (isFnEmpty) {
                    anyTechEntityHasEmptyFn = true;
                } else {
                    anyTechEntityHasNonEmptyFn = true;
                }
            }
        } // end of vCard loop

        // Now validate redaction based on the collective state of all technical entities
        if (!anyTechEntityMissingFn) {
            // Only check redaction if all technical entities have fn property

            if (anyTechEntityHasEmptyFn && Objects.isNull(redactedTechName)) {
                // At least one entity has empty fn, so Tech Name redaction is required
                logger.debug("adding 65001, value = {}", getResultValue(redactedPointersValue));
                results.add(RDAPValidationResult.builder()
                    .code(-65001)
                    .value(getResultValue(redactedPointersValue))
                    .message("a redaction of type Tech Name is required.")
                    .build(queryContext));

                isValid = false;
            } else if (anyTechEntityHasNonEmptyFn && !anyTechEntityHasEmptyFn && Objects.nonNull(redactedTechName)) {
                // All entities have non-empty fn, so Tech Name redaction should NOT exist
                logger.info("adding 65005, value = {}", getResultValue(redactedPointersValue));
                results.add(RDAPValidationResult.builder()
                        .code(-65005)
                        .value(getResultValue(redactedPointersValue))
                        .message("a redaction of type Tech Name was found but tech name was not redacted.")
                        .build(queryContext));

                isValid = false;
            } else if (anyTechEntityHasEmptyFn && Objects.nonNull(redactedTechName)) {
                // Tech Name redaction exists and is needed, validate its properties
                JsonNode pathLang = null;
                try {
                    pathLang = RdapJson.get(redactedTechName, "pathLang");
                } catch (RdapJsonException e) {
                    logger.debug("pathLang is absent: {}", e.getMessage());
                }

                if (pathLang == null || "jsonpath".equals(RdapJson.valueToString(pathLang))) {
                    logger.debug("pathLang is either absent or is 'jsonpath'");

                    JsonNode postPath = null;
                    try {
                        postPath = RdapJson.get(redactedTechName, "postPath");
                    } catch (RdapJsonException e) {
                        logger.debug("postPath is absent: {}", e.getMessage());
                    }
                    logger.debug("postPath: {}", postPath);
                    // 65002 and 65003 validation
                    isValid = validatePostPath(postPath, RdapJson.toLegacyString(redactedTechName)) && isValid;
                }

                // 65004 validation
                JsonNode method = null;
                try {
                    method = RdapJson.get(redactedTechName, "method");
                } catch (RdapJsonException e) {
                    logger.debug("method is absent: {}", e.getMessage());
                }

                logger.debug("method = {}", method);
                if (method == null || !"emptyValue".equals(RdapJson.valueToString(method))) {
                    logger.debug("adding 65004, value = {}", redactedTechName);
                    results.add(RDAPValidationResult.builder()
                        .code(-65004)
                        .value(RdapJson.toLegacyString(redactedTechName))
                        .message("Tech Name redaction method must be emptyValue")
                        .build(queryContext));

                    isValid = false;
                }
            }
        }

        return isValid;
    }

    private boolean validatePostPath(JsonNode postPath, String value) {
        if (postPath == null || !isValidJsonPath(RdapJson.valueToString(postPath))) {
            // postPath is null or not a valid JSONPath
            logger.debug("adding 65002, value = {}", value);
            results.add(RDAPValidationResult.builder()
                .code(-65002)
                .value(value)
                .message("jsonpath is invalid for Tech Name")
                .build(queryContext));

            return false;
        }

        Set<String> pointers = getPointerFromJPath(RdapJson.valueToString(postPath));

        if (pointers == null || pointers.isEmpty()) {
            logger.debug("adding 65003, value = {}", value);
            results.add(RDAPValidationResult.builder()
                .code(-65003)
                .value(value)
                .message("jsonpath must evaluate to a non-empty set for redaction by empty value of Tech Name.")
                .build(queryContext));

            return false;
        }
        return true;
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
