package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import java.util.Set;
import org.icann.rdapconformance.validator.JpathUtil;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ResponseValidationLinkElements_2024 extends ProfileValidation {

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidationLinkElements_2024.class);
    private final JpathUtil jpathUtil;
    private final JsonNode json;
    private final QueryContext queryContext;

    public ResponseValidationLinkElements_2024(QueryContext qctx) {
        super(qctx.getResults());
        this.jpathUtil = new JpathUtil();
        this.json = RdapJson.parseObject(qctx.getRdapResponseData());
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "stdRdapLinksValidation";
    }

    @Override
    public boolean doValidate() {
        boolean isOK  = true;
        Set<String> linksJsonPointers = jpathUtil.getPointerFromJPath(json, "$..links");
        for (String jsonPointer : linksJsonPointers) {
            try {
                ArrayNode links = (ArrayNode) RdapJson.query(json, jsonPointer);
                for (int i = 0; i < links.size(); i++) {
                    JsonNode link = links.get(i);
                    if (!link.isObject()) {
                        throw new RdapJsonException("JSONArray[" + i + "] is not a JSONObject.");
                    }
                    if (!link.has("value")) {
                        results.add(RDAPValidationResult.builder()
                                                        .code(-10612)
                                                        .value(jsonPointer + "/" + i + "/value:" + RdapJson.toLegacyString(link))
                                                        .message("A 'value' property does not exist in the link object.")
                                                        .build(queryContext));
                        isOK = false;
                    }
                    if (!link.has("rel")) {
                        results.add(RDAPValidationResult.builder()
                                                        .code(-10613)
                                                        .value(jsonPointer + "/" + i + "/rel:" + RdapJson.toLegacyString(link))
                                                        .message("A 'rel' property does not exist in the link object.")
                                                        .build(queryContext));
                        isOK = false;
                    }
                }
            } catch (Exception e) {
                logger.debug("Exception during evaluation of link properties: {} \n\n details: {}", RdapJson.query(json, jsonPointer), e);
            }
        }
        return isOK;
    }
}