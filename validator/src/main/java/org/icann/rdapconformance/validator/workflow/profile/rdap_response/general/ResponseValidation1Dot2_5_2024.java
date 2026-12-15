package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;

/**
 * Validates that every object in the "redacted" array has a "name" member,
 * and that "name" is a JSON object containing either "type" or "description"
 * (as JSON strings) but not both.
 * Error code -62003.
 */
public class ResponseValidation1Dot2_5_2024 extends ProfileJsonValidation {

    private static final int CODE = -62003;
    private static final String MESSAGE = "The 'name' must be an object with either the strings 'type' or 'description'";

    private final QueryContext queryContext;

    public ResponseValidation1Dot2_5_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_1_2_5_Validation";
    }

    @Override
    protected boolean doValidate() {
        // Only validate if "redacted" is present in the topmost object
        if (!json.has("redacted")) {
            return true;
        }

        JsonNode redactedArray = json.get("redacted");

        // If "redacted" is not a JSONArray, skip — handled by -62002
        if (!redactedArray.isArray()) {
            return true;
        }

        boolean isValid = true;

        for (int i = 0; i < redactedArray.size(); i++) {
            JsonNode redactedItem = redactedArray.get(i);

            // If element is not a JSONObject, skip — handled by -62002
            if (!redactedItem.isObject()) {
                continue;
            }

            if (!isValidNameMember(redactedItem)) {
                results.add(RDAPValidationResult.builder()
                        .code(CODE)
                        .value(RdapJson.toLegacyString(redactedItem))
                        .message(MESSAGE)
                        .build(queryContext));
                isValid = false;
            }
        }

        return isValid;
    }

    private boolean isValidNameMember(JsonNode redactedItem) {
        // "name" must be present
        if (!redactedItem.has("name")) {
            return false;
        }

        JsonNode name = redactedItem.get("name");

        // "name" must be a JSONObject
        if (!name.isObject()) {
            return false;
        }

        boolean hasType = name.has("type");
        boolean hasDescription = name.has("description");

        // Must have exactly one of "type" or "description" (not both, not neither)
        if (hasType == hasDescription) {
            return false;
        }

        // The present member's value must be a JSON string
        if (hasType) {
            return name.get("type").isString();
        } else {
            return name.get("description").isString();
        }
    }
}