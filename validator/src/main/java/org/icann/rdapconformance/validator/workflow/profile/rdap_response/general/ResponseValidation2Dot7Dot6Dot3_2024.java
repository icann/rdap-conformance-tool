package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import java.util.Objects;
import java.util.Set;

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

public final class ResponseValidation2Dot7Dot6Dot3_2024 extends ProfileJsonValidation {

    public static final String ENTITY_TECHNICAL_ROLE_PATH = "$.entities[?(@.roles contains 'technical')]";
    public static final String VCARD_ARRAY_PATH = "$.entities[?(@.roles contains 'technical')].vcardArray";
    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot7Dot6Dot3_2024.class);
    private static final String REDACTED_PATH = "$.redacted[*]";
    private boolean emailExists = false;
    private boolean contactUrlExists = false;
    private final RDAPValidatorConfiguration config;

    private final QueryContext queryContext;

    public ResponseValidation2Dot7Dot6Dot3_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.config = qctx.getConfig();
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_7_6_3_Validation";
    }

    @Override
    protected boolean doValidate() {
        if(getPointerFromJPath(ENTITY_TECHNICAL_ROLE_PATH).isEmpty()) {
            return true;
        }

        boolean isValid = true;

        ObjectNode redactedTechEmail = null;
        Set<String> redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        for (String redactedJsonPointer : redactedPointersValue) {
            ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
            try {
                ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
                JsonNode type = RdapJson.get(name, "type");
                if (type.isString()) {
                    String redactedName = type.asString();
                    if (redactedName.trim().equalsIgnoreCase("Tech Email")) {
                        redactedTechEmail = redacted;
                        break;
                    }
                }
            } catch (Exception e) {
                logger.debug("Skipping malformed redacted object: {}", e.getMessage());
                continue;
            }
        }

        if (!Objects.isNull(redactedTechEmail)) {
            // 65200 and 65201 validation
            isValid = validateEmailAndContactUri(getPointerFromJPath(VCARD_ARRAY_PATH));

            // 65202 validation
            JsonNode method = null;
            try {
                method = RdapJson.get(redactedTechEmail, "method");
            } catch (RdapJsonException e) {
                logger.debug("method is absent: {}", e.getMessage());
            }
            logger.debug("method = {}", method);
            if (method == null || !"replacementValue".equals(RdapJson.valueToString(method))) {
                results.add(RDAPValidationResult.builder()
                    .code(-65202)
                    .value(RdapJson.toLegacyString(redactedTechEmail))
                    .message("Tech Email redaction method must be replacementValue")
                    .build(queryContext));

                isValid = false;
            }

            JsonNode pathLang = null;
            try {
                pathLang = RdapJson.get(redactedTechEmail, "pathLang");
            } catch (RdapJsonException e) {
                logger.debug("pathLang is absent: {}", e.getMessage());
            }

            logger.debug("pathLang: {}", pathLang);
            if (pathLang == null || "jsonpath".equals(RdapJson.valueToString(pathLang))) {
                logger.debug("pathLang is either absent or is 'jsonpath'");

                if (emailExists) {
                    // 65203 and 65204 validation
                    JsonNode postPath = null;
                    try {
                        postPath = RdapJson.get(redactedTechEmail, "postPath");
                    } catch (RdapJsonException e) {
                        logger.debug("postPath is absent: {}", e.getMessage());
                    }
                    logger.debug("postPath: {}", postPath);
                    if (postPath != null) {
                        isValid = validatePostPath(RdapJson.valueToString(postPath), RdapJson.toLegacyString(redactedTechEmail)) && isValid;
                    }
                }

                if (contactUrlExists) {
                    // 65206 validation
                    JsonNode prePath = null;
                    try {
                        prePath = RdapJson.get(redactedTechEmail, "prePath");
                    } catch (RdapJsonException e) {
                        logger.debug("prePath is absent: {}", e.getMessage());
                    }
                    logger.debug("prePath: {}", prePath);
                    if (prePath != null) {
                        isValid = validatePrePath(RdapJson.valueToString(prePath), RdapJson.toLegacyString(redactedTechEmail)) && isValid;
                    }

                    // 65205 and 65207 validation
                    JsonNode replacementPath = null;
                    try {
                        replacementPath = RdapJson.get(redactedTechEmail, "replacementPath");
                    } catch (RdapJsonException e) {
                        logger.debug("replacementPath is absent: {}", e.getMessage());
                    }

                    logger.debug("replacementPath: {}", replacementPath);
                    if (replacementPath != null) {
                        isValid = validateReplacementPath(RdapJson.valueToString(replacementPath), RdapJson.toLegacyString(redactedTechEmail)) && isValid;
                    }
                }
            }
        } else {
            logger.debug("there is no Tech Email redaction, skip all validations for 2_7_6_3_Validation");
        }

        return isValid;
    }


    private boolean validateEmailAndContactUri(Set<String> vcardArrayPointerValue) {
        boolean isValid = true;

        for (String vcardArrayPointer : vcardArrayPointerValue) {
            logger.debug("vcardArrayPointer: {}", vcardArrayPointer);

            ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, vcardArrayPointer);

            boolean hasEmail = false;
            boolean hasContactUri = false;

            ArrayNode vcard = (ArrayNode) element(vcardArray, 1);

            for (int i = 0; i < vcard.size(); i++) {
                ArrayNode categoryArray = (ArrayNode) vcard.get(i);
                String property = RdapJson.valueToString(element(categoryArray, 0));

                if ("email".equals(property)) {
                    hasEmail = true;
                    emailExists = true;
                }

                if ("contact-uri".equals(property)) {
                    hasContactUri = true;
                    contactUrlExists = true;
                }
            }

            if (hasEmail && hasContactUri) {
                logger.debug("adding 65200, value = {}", vcardArray);
                results.add(RDAPValidationResult.builder()
                    .code(-65200)
                    .value(RdapJson.toLegacyString(vcardArray))
                    .message("a redaction of Tech Email may not have both the email and contact-uri")
                    .build(queryContext));

                isValid = false;
            }

            if (!hasEmail && !hasContactUri) {
                logger.debug("adding 65201, value = {}", vcardArray);
                results.add(RDAPValidationResult.builder()
                    .code(-65201)
                    .value(RdapJson.toLegacyString(vcardArray))
                    .message("a redaction of Tech Email must have either the email or contact-uri")
                    .build(queryContext));

                isValid = false;
            }
        }

        return isValid;
    }

    private boolean validatePostPath(String postPath, String value) {
        if (!isValidJsonPath(postPath)) {
            // postPath is not a valid JSONPath
            logger.debug("adding 65203, value = {}", value);
            results.add(RDAPValidationResult.builder()
                .code(-65203)
                .value(value)
                .message("jsonpath is invalid for Tech Email postPath")
                .build(queryContext));

            return false;
        }

        Set<String> pointers = getPointerFromJPath(postPath);

        if (pointers == null || pointers.isEmpty()) {
            logger.debug("adding 65204, value = {}", value);
            results.add(RDAPValidationResult.builder()
                .code(-65204)
                .value(value)
                .message("jsonpath must evaluate to a non-empty set for redaction by replacementValue of Tech Email.")
                .build(queryContext));

            return false;
        }
        return true;
    }

    private boolean validateReplacementPath(String replacementPath, String value) {
        if (!isValidJsonPath(replacementPath)) {
            // replacementPath is not a valid JSONPath
            logger.debug("adding 65205, value = {}", value);
            results.add(RDAPValidationResult.builder()
                .code(-65205)
                .value(value)
                .message("jsonpath is invalid for Tech Email replacementPath")
                .build(queryContext));

            return false;
        }
        Set<String> pointers = getPointerFromJPath(replacementPath);

        if (pointers == null || pointers.isEmpty()) {
            logger.debug("adding 65207, value = {}", value);
            results.add(RDAPValidationResult.builder()
                .code(-65207)
                .value(value)
                .message("jsonpath must evaluate to a non-empty set for redaction by replacementValue of Tech Email in replacementPath")
                .build(queryContext));

            return false;
        }

        return true;
    }

    private boolean validatePrePath(String prePath, String value) {
        if (!isValidJsonPath(prePath)) {
            // prePath is not a valid JSONPath
            logger.debug("adding 65206, value = {}", value);
            results.add(RDAPValidationResult.builder()
                .code(-65206)
                .value(value)
                .message("jsonpath is invalid for Tech Email prePath")
                .build(queryContext));

            return false;
        }

        return true;
    }

    @Override
    public boolean doLaunch() {
        return config.isGtldRegistrar();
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
