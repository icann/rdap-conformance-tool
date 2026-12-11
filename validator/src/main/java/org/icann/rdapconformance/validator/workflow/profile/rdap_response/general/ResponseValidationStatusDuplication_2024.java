package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import org.icann.rdapconformance.validator.JpathUtil;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

public class ResponseValidationStatusDuplication_2024 extends ProfileValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidationStatusDuplication_2024.class);
    private static final String STATUS_PATH = "$.status"; // top-level structure only
    private static final String STATUS = "status";
    private static final int ZERO = 0;
    private static final int ONE = 1;
    private final JpathUtil jpathUtil;
    private final JsonNode json;
    private final QueryContext queryContext;

    public ResponseValidationStatusDuplication_2024(QueryContext qctx) {
        super(qctx.getResults());
        this.jpathUtil = new JpathUtil();
        this.json = RdapJson.parseObject(qctx.getRdapResponseData());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "stdRdapStatusValidation";
    }

    @Override
    public boolean doValidate() {
        boolean isOK = true;
        try {
            // Check for duplicate status values within the status array
            Set<String> statusPaths = jpathUtil.getPointerFromJPath(json, STATUS_PATH);
            if (statusPaths.size() == ONE) {
                var statusList = RdapJson.getArray(json, STATUS);
                var seenStatuses = new HashSet<String>();
                var duplicateStatuses = new HashSet<String>();
                for (int i = ZERO; i < statusList.size(); i++) {
                    JsonNode statusNode = statusList.get(i);
                    if (!statusNode.isString()) {
                        throw new RdapJsonException("JSONArray[" + i + "] is not a String.");
                    }
                    String statusValue = statusNode.asString();
                    if (!seenStatuses.add(statusValue)) {
                        duplicateStatuses.add(statusValue);
                    }
                }
                for (String duplicateStatus : duplicateStatuses) {
                    results.add(RDAPValidationResult.builder()
                                                    .code(-11003)
                                                    .value(STATUS_PATH + ": " + duplicateStatus)
                                                    .message("A status value exists more than once in the status array")
                                                    .build(queryContext));
                    isOK = false;
                }
            }
        } catch (Exception e) {
            logger.debug("Exception during evaluation of status properties: {} \n\n details: {}", json, e);
            isOK = false;
        }
        return isOK;
    }
}