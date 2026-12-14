package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import java.util.Set;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

/**
 * gTLD Profile v3 conformance: for every jCard "tel" property with a "voice" or "fax"
 * type parameter, the jCard value type (third element) must be "uri". Emits -66006 otherwise.
 *
 * <p>Looks at every vcardArray in the response, so it covers entity lookups (top-level
 * vcardArray), entities nested in other objects and entity search results.</p>
 */
public final class ResponseValidationGtldProfile3TelUri extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidationGtldProfile3TelUri.class);

    private static final String TEL = "tel";
    private static final String URI_VALUE_TYPE = "uri";
    private static final Set<String> PHONE_TYPES = Set.of("voice", "fax");

    private static final int PROPERTY_NAME = 0;
    private static final int PARAMETERS = 1;
    private static final int VALUE_TYPE = 2;

    private final QueryContext queryContext;

    public ResponseValidationGtldProfile3TelUri(QueryContext queryContext) {
        super(queryContext.getRdapResponseData(), queryContext.getResults());
        this.queryContext = queryContext;
    }

    @Override
    public String getGroupName() {
        return "gtldProfile3TelUri_Validation";
    }

    @Override
    protected boolean doValidate() {
        boolean isValid = true;
        for (String vcardArrayPointer : getPointerFromJPath("$..vcardArray")) {
            JsonNode vcardArray = RdapJson.query(json, vcardArrayPointer);
            if (vcardArray == null || !vcardArray.isArray()
                || vcardArray.size() < 2
                || !(vcardArray.get(1) instanceof JsonNode properties && properties.isArray())) {
                // Malformed jCard structures are reported by the schema validation (-12305).
                continue;
            }
            for (int i = 0; i < properties.size(); i++) {
                JsonNode property = properties.get(i);
                if (property.isArray() && isVoiceOrFaxTel(property)
                    && !isString(property.get(VALUE_TYPE), URI_VALUE_TYPE)) {
                    String pointer = vcardArrayPointer + "/1/" + i;
                    logger.debug("tel property at {} does not use the uri value type", pointer);
                    results.add(RDAPValidationResult.builder()
                        .code(-66006)
                        .value(pointer + ":" + RdapJson.toLegacyString(property))
                        .message("A voice or fax tel property must use the jCard uri value type.")
                        .build(queryContext));
                    isValid = false;
                }
            }
        }
        return isValid;
    }

    static boolean isVoiceOrFaxTel(JsonNode property) {
        JsonNode parameters = property.get(PARAMETERS);
        if (!isString(property.get(PROPERTY_NAME), TEL)
            || parameters == null || !parameters.isObject()) {
            return false;
        }
        JsonNode type = parameters.get("type");
        if (type != null && type.isArray()) {
            for (JsonNode t : type) {
                if (t.isString() && PHONE_TYPES.contains(t.asString())) {
                    return true;
                }
            }
            return false;
        }
        return type != null && type.isString() && PHONE_TYPES.contains(type.asString());
    }

    private static boolean isString(JsonNode node, String expected) {
        return node != null && node.isString() && expected.equals(node.asString());
    }
}
