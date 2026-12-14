package org.icann.rdapconformance.validator.workflow.profile.rdap_response.vcard;

import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.utils.EmailValidator;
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

import java.util.*;
import java.util.stream.Stream;

import static org.icann.rdapconformance.validator.CommonUtils.ZERO;

public class ResponseValidation2Dot7Dot4Dot9_2024 extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot7Dot4Dot9_2024.class);
    public static final String VCARD_PATH = "$.entities[?(@.roles contains 'registrant')].vcardArray[1]";
    public static final String ENTITY_ROLE_PATH = "$.entities[?(@.roles contains 'registrant')]";
    private static final String REDACTED_PATH = "$.redacted[*]";
    public static final String VALUE = "value";
    private final RDAPValidatorConfiguration config;
    private  Set<String> vcardPointersValue = null;
    private Set<String> redactedPointersValue = null;
    private ObjectNode redactedRegistrantEmail = null;

    private final QueryContext queryContext;

    public ResponseValidation2Dot7Dot4Dot9_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.config = qctx.getConfig();
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_7_4_9_Validation";
    }

    @Override
    protected boolean doValidate() {
        return validateRedactedArrayForRegistrantEmailValue();
    }

    private boolean validateRedactedArrayForRegistrantEmailValue() {

        if(getPointerFromJPath(ENTITY_ROLE_PATH).isEmpty()) {
            return true;
        }

        redactedPointersValue = getPointerFromJPath(REDACTED_PATH);
        for (String redactedJsonPointer : redactedPointersValue) {
            ObjectNode redacted = (ObjectNode) RdapJson.query(json, redactedJsonPointer);
            try {
                ObjectNode name = (ObjectNode) RdapJson.get(redacted, "name");
                var nameValue = RdapJson.get(name, "type");
                if(textOf(nameValue) instanceof String redactedName) {
                    if(redactedName.trim().equalsIgnoreCase("Registrant Email")) {
                        redactedRegistrantEmail = redacted;
                    }
                }
            } catch (Exception e) {
                logger.debug("type property with value “Registrant Email” does not exist in redacted array, no validations");
                return true;
            }
        }

        if(Objects.isNull(redactedRegistrantEmail)) {
            logger.debug("redactedRegistrantEmail does not exist in redacted array, email validations");
            return validateEmailPropertyAtLeastOneVCard();
        }

        return validateVCardsNoBothValues();
    }

    private boolean validateEmailPropertyAtLeastOneVCard() {
        vcardPointersValue = getPointerFromJPath(VCARD_PATH);
        List<Map<String, String>> titles = new ArrayList<>();
        logger.debug("vcardVoicePointersValue size: {}", vcardPointersValue.size());

        for (String jsonPointer : vcardPointersValue) {
            ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, jsonPointer);
            var vcardList = convertJsonArrayToList(vcardArray);
            vcardList.forEach(t -> {
                if(textOf(element(t, ZERO)) instanceof String title) {
                    if(title.trim().equalsIgnoreCase("email")) {
                        titles.add(Map.of("title", title, VALUE, RdapJson.valueToString(element(t, 3))));
                    }
                }
            });

            EmailValidator emailValidator = new EmailValidator();
            // Check if ANY email is valid
            boolean hasValidEmail = titles.stream()
                .map(email -> email.get(VALUE))
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .anyMatch(emailValidator::validateEmail);

            if(titles.isEmpty() || !hasValidEmail) {
                results.add(RDAPValidationResult.builder()
                        .code(-64108)
                        .value(getResultValue(vcardPointersValue))
                        .message("An email must either be present and valid or redacted for the registrant")
                        .build(queryContext));
                return false;
            }
        }
        return true;
    }

    private boolean validateVCardsNoBothValues() {
        vcardPointersValue = getPointerFromJPath(VCARD_PATH);
        logger.debug("vcardVoicePointersValue size: {}", vcardPointersValue.size());

        for (String jsonPointer : vcardPointersValue) {
            Set<String> titles = new HashSet<>();
            ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, jsonPointer);
            var vcardList = convertJsonArrayToList(vcardArray);
            vcardList.forEach(t -> {
                if(textOf(element(t, 0)) instanceof String title) {
                    titles.add(title);
                }
            });

            if(titles.containsAll(Arrays.asList("contact-uri", "email"))) {
                results.add(RDAPValidationResult.builder()
                        .code(-64100)
                        .value(getResultValue(vcardPointersValue))
                        .message("a redaction of Registrant Email may not have both the email and contact-uri")
                        .build(queryContext));
                return false;
            }
        }

        return validateVCardAtLeastOne();
    }

    private boolean validateVCardAtLeastOne() {
        vcardPointersValue = getPointerFromJPath(VCARD_PATH);
        List<String> titles = new ArrayList<>();
        logger.debug("vcardVoicePointersValue size: {}", vcardPointersValue.size());

        for (String jsonPointer : vcardPointersValue) {
            ArrayNode vcardArray = (ArrayNode) RdapJson.query(json, jsonPointer);
            var vcardList = convertJsonArrayToList(vcardArray);
            vcardList.forEach(t -> {
                if(textOf(element(t, 0)) instanceof String title) {
                    titles.add(title);
                }
            });

            var atLeastOne = Stream.of("contact-uri", "email").anyMatch(titles::contains);
            if(!atLeastOne) {
                results.add(RDAPValidationResult.builder()
                        .code(-64101)
                        .value(getResultValue(vcardPointersValue))
                        .message("a redaction of Registrant Email must have either the email and contact-uri")
                        .build(queryContext));
                return false;
            }
        }

        return validateMethodProperty(titles);
    }

    // Verify that the method property is present as is a JSON string of “replacementValue”.
    private boolean validateMethodProperty(List<String> titles) {
        if(Objects.isNull(redactedRegistrantEmail)) {
            logger.debug("redactedRegistrantEmail object for method validations is null");
            return true;
        }

        try {
            var methodValue = RdapJson.get(redactedRegistrantEmail, "method");
            logger.debug("method property is found, so verify value");
            if(textOf(methodValue) instanceof String method) {
                if(!method.trim().equalsIgnoreCase("replacementValue")) {
                    results.add(RDAPValidationResult.builder()
                            .code(-64102)
                            .value(getResultValue(redactedPointersValue))
                            .message("Registrant Email redaction method must be replacementValue")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("method property is not found, no validations defined. Error: {}", e.getMessage());
        }

        if(titles.contains("email")) {
            return validateEmailRedactedProperties();
        } else if(titles.contains("contact-uri")) {
            return validateContactRedactedProperties();
        } else {
            return true;
        }
    }

    // If email exists in any VCard, following validations run
    private boolean validateEmailRedactedProperties() {
        if(Objects.isNull(redactedRegistrantEmail)) {
            logger.debug("redactedRegistrantEmail object is null");
            return true;
        }

        JsonNode pathLangValue;

        // If the pathLang property is either absent or is present as a JSON string of “jsonpath” verify postPath
        try {
            logger.debug("Extracting pathLang...");
            pathLangValue = RdapJson.get(redactedRegistrantEmail, "pathLang");
            if(textOf(pathLangValue) instanceof String pathLang) {
                if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
                    return validatePostPathBasedOnPathLang();
                }
            }
            return true;
        } catch (Exception e) {
            logger.debug("pathLang is not found due to {}", e.getMessage());
            return validatePostPathBasedOnPathLang();
        }
    }

    // Verify that the prePath property is either absent or is present with a valid JSONPath expression.
    private boolean validatePostPathBasedOnPathLang() {
        if(Objects.isNull(redactedRegistrantEmail)) {
            logger.debug("redactedRegistrantEmail object for postPath validations is null");
            return true;
        }

        try {
            var postPathValue = RdapJson.get(redactedRegistrantEmail, "postPath");
            logger.debug("postPath property is found, so verify value");
            if(textOf(postPathValue) instanceof String postPath) {
                try {
                    isValidJsonPath(postPath);
                    var postPathPointer = getPointerFromJPath(postPath);
                    logger.debug("postPath pointer with size {}", postPathPointer.size());
                    if(postPathPointer.isEmpty()) {
                        results.add(RDAPValidationResult.builder()
                                .code(-64104)
                                .value(getResultValue(redactedPointersValue))
                                .message("jsonpath must evaluate to a non-empty set for redaction by replacementvalue of Registrant Email.")
                                .build(queryContext));
                        return false;
                    }
                } catch (Exception e) {
                    // postPath is not a valid JSONPath expression
                    results.add(RDAPValidationResult.builder()
                            .code(-64103)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath is invalid for Registrant Email postPath")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("postPath property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return true;
    }

    // If contact uri exists in any VCard, following validations run
    private boolean validateContactRedactedProperties() {
        boolean replacementValidations;
        if(Objects.isNull(redactedRegistrantEmail)) {
            logger.debug("redactedRegistrantEmail object is null");
            return true;
        }

        JsonNode pathLangValue;

        // If the pathLang property is either absent or is present as a JSON string of “jsonpath” verify replacementPath
        try {
            logger.debug("Extracting pathLang...");
            pathLangValue = RdapJson.get(redactedRegistrantEmail, "pathLang");
            if(textOf(pathLangValue) instanceof String pathLang) {
                if (pathLang.trim().equalsIgnoreCase("jsonpath")) {
                    replacementValidations = validateReplacementPathBasedOnPathLang();
                    if(replacementValidations) {
                        return validatePrePathBasedOnPathLang();
                    } else {
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception e) {
            logger.debug("pathLang is not found due to {}", e.getMessage());
            replacementValidations =  validateReplacementPathBasedOnPathLang();
            if(replacementValidations) {
                return validatePrePathBasedOnPathLang();
            }
        }

        return replacementValidations;
    }

    // Verify that the prePath property is either absent or is present with a valid JSONPath expression.
    private boolean validateReplacementPathBasedOnPathLang() {
        if(Objects.isNull(redactedRegistrantEmail)) {
            logger.debug("redactedRegistrantEmail object for postPath validations is null");
            return true;
        }

        try {
            var replacementPathValue = RdapJson.get(redactedRegistrantEmail, "replacementPath");
            logger.debug("replacementPath property is found, so verify value");
            if(textOf(replacementPathValue) instanceof String replacementPath) {
                try {
                    isValidJsonPath(replacementPath);
                    var replacementPathPointer = getPointerFromJPath(replacementPath);
                    logger.debug("replacementPath pointer with size {}", replacementPathPointer.size());
                    if(replacementPathPointer.isEmpty()) {
                        results.add(RDAPValidationResult.builder()
                                .code(-64107)
                                .value(getResultValue(redactedPointersValue))
                                .message("jsonpath must evaluate to a non-empty set for redaction by replacementvalue of Registrant Email in replacementPath")
                                .build(queryContext));
                        return false;
                    }
                } catch (Exception e) {
                    // replacementPath is not a valid JSONPath expression
                    results.add(RDAPValidationResult.builder()
                            .code(-64105)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath is invalid for Registrant Email replacementPath")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("replacementPath property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return true;
    }

    private boolean validatePrePathBasedOnPathLang() {
        if(Objects.isNull(redactedRegistrantEmail)) {
            logger.debug("redactedRegistrantEmail object for prePath validations is null");
            return true;
        }

        try {
            var prePathValue = RdapJson.get(redactedRegistrantEmail, "prePath");
            logger.debug("prePathValue property is found, so verify value");
            if(textOf(prePathValue) instanceof String prePath) {
                try {
                    isValidJsonPath(prePath);
                    var prePathPointer = getPointerFromJPath(prePath);
                    logger.debug("prePath pointer with size {}", prePathPointer.size());
                } catch (Exception e) {
                    // prePath is not a valid JSONPath expression
                    results.add(RDAPValidationResult.builder()
                            .code(-64106)
                            .value(getResultValue(redactedPointersValue))
                            .message("jsonpath is invalid for Registrant Email prePath")
                            .build(queryContext));
                    return false;
                }
            }
        } catch (Exception e) {
            logger.debug("prePath property is not found, no validations defined. Error: {}", e.getMessage());
        }

        return true;
    }

    private List<ArrayNode> convertJsonArrayToList(ArrayNode jsonArray) {
        List<ArrayNode> arrayList = new ArrayList<>();
        for (int i = 0; i < jsonArray.size(); i++) {
            if(element(jsonArray, i) instanceof ArrayNode property) {
                arrayList.add(property);
            }
        }

        return arrayList;
    }

    @Override
    public boolean doLaunch() {
        return config.isGtldRegistrar();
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
