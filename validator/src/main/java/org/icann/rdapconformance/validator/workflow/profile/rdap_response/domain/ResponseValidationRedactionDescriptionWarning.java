package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ResponseValidationRedactionDescriptionWarning extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidationRedactionDescriptionWarning.class);

    private static final String REDACTED_PATH = "$.redacted[*]";

    private static final String MESSAGE_TEMPLATE =
            "A redaction object with a description of %s exists. " +
                    "This warning may be ignored if the redaction should not use the 'type' property.";

    private static final Map<String, Integer> DESCRIPTION_TO_CODE = new LinkedHashMap<>();
    static {
        DESCRIPTION_TO_CODE.put("Registry Domain ID", -65800);
        DESCRIPTION_TO_CODE.put("Registry Registrant ID", -65801);
        DESCRIPTION_TO_CODE.put("Registrant Name", -65802);
        DESCRIPTION_TO_CODE.put("Registrant Organization", -65803);
        DESCRIPTION_TO_CODE.put("Registrant Street", -65804);
        DESCRIPTION_TO_CODE.put("Registrant City", -65805);
        DESCRIPTION_TO_CODE.put("Registrant Postal Code", -65806);
        DESCRIPTION_TO_CODE.put("Registrant Phone", -65807);
        DESCRIPTION_TO_CODE.put("Registrant Phone Ext", -65808);
        DESCRIPTION_TO_CODE.put("Registrant Fax", -65809);
        DESCRIPTION_TO_CODE.put("Registrant Fax Ext", -65810);
        DESCRIPTION_TO_CODE.put("Registrant Email", -65811);
        DESCRIPTION_TO_CODE.put("Registry Tech ID", -65812);
        DESCRIPTION_TO_CODE.put("Tech Name", -65813);
        DESCRIPTION_TO_CODE.put("Tech Phone", -65814);
        DESCRIPTION_TO_CODE.put("Tech Phone Ext", -65815);
        DESCRIPTION_TO_CODE.put("Tech Email", -65816);
    }

    private final RDAPQueryType queryType;
    private final QueryContext queryContext;

    public ResponseValidationRedactionDescriptionWarning(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryType = qctx.getQueryType();
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_redaction_description_warning_Validation";
    }

    @Override
    public boolean doLaunch() {
        return queryType.equals(RDAPQueryType.DOMAIN);
    }

    @Override
    public boolean doValidate() {
        var redactedPointers = getPointerFromJPath(REDACTED_PATH);
        if (redactedPointers == null || redactedPointers.isEmpty()) {
            return true;
        }

        boolean isValid = true;

        for (String pointer : redactedPointers) {
            try {
                ObjectNode redacted = (ObjectNode) RdapJson.query(json, pointer);
                ObjectNode name = RdapJson.optObject(redacted, "name");
                if (name == null) continue;

                JsonNode descriptionObj = name.get("description");
                if (descriptionObj == null || !descriptionObj.isString()) continue;
                String description = descriptionObj.asString();

                Integer code = DESCRIPTION_TO_CODE.get(description.trim());
                if (code != null) {
                    results.add(RDAPValidationResult.builder()
                            .code(code)
                            .value(getResultValue(pointer))
                            .message(String.format(MESSAGE_TEMPLATE, description.trim()))
                            .build(queryContext));
                    isValid = false;
                }
            } catch (Exception e) {
                logger.debug("Redacted object at {} is malformed, skipping: {}", pointer, e.getMessage());
            }
        }

        return isValid;
    }
}