package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain.entities;

import java.util.Objects;
import java.util.Set;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

    public class ResponseValidation2Dot7Dot5Dot1_2024 extends ProfileJsonValidation {

        public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'registrant')]";
        private static final String REDACTED_PATH = "$.redacted[*]";
        private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot7Dot5Dot1_2024.class);

        private final QueryContext queryContext;

    public ResponseValidation2Dot7Dot5Dot1_2024(QueryContext qctx) {
            super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryContext = qctx;
    }

        @Override
        public String getGroupName() {
            return "rdapResponseProfile_2_7_5_1_Validation";
        }

        @Override
        protected boolean doValidate() {
            if (getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
                logger.debug("no entity has the registrant role, skip validation");
                return true;
            }

            boolean isValid = true;

            ObjectNode redactedPhoneExt = null;
            Set<String> redactedPointersValue = getPointerFromJPath(REDACTED_PATH);

            for (String redactedJsonPointer : redactedPointersValue) {
                ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
                try {
                    ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
                    JsonNode type = RdapJson.get(name, "type");
                    if (type.isString()) {
                        String redactedName = type.asString();
                        if (redactedName.trim().equalsIgnoreCase("Registrant Phone Ext")) {
                            redactedPhoneExt = redacted;
                            break;
                        }
                    }
                } catch (Exception e) {
                    logger.debug("Skipping malformed redacted object: {}", e.getMessage());
                    continue;
                }
            }

            if (Objects.nonNull(redactedPhoneExt)) {
                JsonNode pathLang = null;
                try {
                    pathLang = RdapJson.get(redactedPhoneExt, "pathLang");
                } catch (RdapJsonException e) {
                    logger.debug("pathLang is absent: {}", e.getMessage());
                }

                if (pathLang == null || "jsonpath".equals(RdapJson.valueToString(pathLang))) {
                    logger.debug("pathLang is either absent or is 'jsonpath'");

                    JsonNode prePath = null;
                    try {
                        prePath = RdapJson.get(redactedPhoneExt, "prePath");
                    } catch (RdapJsonException e) {
                        logger.debug("prePath is absent: {}", e.getMessage());
                    }
                    logger.debug("prePath: {}", prePath);

                    if (prePath != null) {
                        // 63800 and 63801 validation
                        isValid = validatePrePath(RdapJson.valueToString(prePath), RdapJson.toLegacyString(redactedPhoneExt));
                    }
                }

                // 63802 validation
                JsonNode method = null;
                try {
                    method = RdapJson.get(redactedPhoneExt, "method");
                } catch (RdapJsonException e) {
                    logger.debug("method is absent: {}", e.getMessage());
                }

                logger.debug("method = {}", method);
                if (method != null && !"removal".equals(RdapJson.valueToString(method))) {
                    logger.debug("adding 63802, value = {}", redactedPhoneExt);
                    results.add(RDAPValidationResult.builder()
                        .code(-63802)
                        .value(RdapJson.toLegacyString(redactedPhoneExt))
                        .message("Registrant Phone Ext redaction method must be removal if present")
                        .build(queryContext));

                    isValid = false;
                }
            }

            return isValid;
        }



        private boolean validatePrePath(String prePath, String value) {
            if (!isValidJsonPath(prePath)) {
                // prePath is null or not a valid JSONPath
                logger.debug("adding 63800, value = {}", value);
                results.add(RDAPValidationResult.builder()
                    .code(-63800)
                    .value(value)
                    .message("jsonpath is invalid for Registrant Phone Ext")
                    .build(queryContext));

                return false;
            }

            Set<String> pointers = getPointerFromJPath(prePath);

            if (pointers != null && !pointers.isEmpty()) {
                logger.debug("adding 63801, value = {}", value);
                results.add(RDAPValidationResult.builder()
                    .code(-63801)
                    .value(value)
                    .message("jsonpath must evaluate to a zero set for redaction by removal of Registrant Phone Ext.")
                    .build(queryContext));

                return false;
            }
            return true;
        }
    }
