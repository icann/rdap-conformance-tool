package org.icann.rdapconformance.validator.workflow.profile.rdap_response.nameserver;

import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.QueryContext;
import tools.jackson.databind.JsonNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;

public final class ResponseValidation4Dot1Handle_2024 extends ProfileJsonValidation {
    private final RDAPQueryType queryType;

    private final QueryContext queryContext;

    public ResponseValidation4Dot1Handle_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());

        this.queryType = qctx.getQueryType();
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_4_1_Validation";
    }

    @Override
    protected boolean doValidate() {
        String handle = "";

        JsonNode obj = RdapJson.query(json, "#/handle");
        if (obj != null) {
            // have to use .toString() instead of cast (String),
            // because if the value is JSONObject.NULL, it won't cast
            // added testValidate_HandleIsNull_AddErrorCode unit test for this
            handle = RdapJson.valueToString(obj);
        }

        if (handle != null && handle.endsWith("-ICANNRST")) {
            results.add(RDAPValidationResult.builder()
                .code(-49104)
                .value(getResultValue("#/handle"))
                .message(
                    "The globally unique identifier in the nameserver object handle is using an EPPROID reserved for testing by ICANN.")
                .build(queryContext));

            return false;
        }

        return true;
    }

    @Override
    public boolean doLaunch() {
        return queryType.equals(RDAPQueryType.NAMESERVER);
    }
}
