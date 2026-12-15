package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.node.ArrayNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ResponseValidationObsoleteProfile_2024 extends ProfileJsonValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidationObsoleteProfile_2024.class);
    private static final String FORBIDDEN_VALUE = "icann_rdap_response_profile_0";
    private static final String JSON_POINTER = "#/rdapConformance";

    private final QueryContext queryContext;

    public ResponseValidationObsoleteProfile_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_obsoleteProfile_Validation";
    }

    @Override
    protected boolean doValidate() {
        ArrayNode rdapConformance = RdapJson.optArray(json, "rdapConformance");

        if (rdapConformance == null) {
            logger.debug("The rdapConformance array is missing or null, skipping -62006 check.");
            return true;
        }

        for (int i = 0; i < rdapConformance.size(); i++) {
            if (FORBIDDEN_VALUE.equals(RdapJson.valueToString(rdapConformance.get(i)))) {
                results.add(RDAPValidationResult.builder()
                        .code(-62006)
                        .value(getResultValue(JSON_POINTER))
                        .message("The RDAP Conformance data structure includes " + FORBIDDEN_VALUE + ", which is obsolete.")
                        .build(queryContext));
                return false;
            }
        }

        return true;
    }
}