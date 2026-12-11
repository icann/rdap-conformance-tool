package org.icann.rdapconformance.validator.workflow.profile.tig_section.general;

import static org.icann.rdapconformance.validator.CommonUtils.HTTP;

import java.util.Set;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public class TigValidation3Dot3And3Dot4_2024 extends ProfileJsonValidation {
    private final RDAPValidatorConfiguration config;
    private final QueryContext queryContext;

    public TigValidation3Dot3And3Dot4_2024(QueryContext queryContext) {
        super(queryContext.getRdapResponseData(), queryContext.getResults());
        this.config = queryContext.getConfig();
        this.queryContext = queryContext;
    }

    @Override
    public String getGroupName() {
        return "tigSection_3_3_and_3_4_Validation";
    }

    @Override
    public boolean doValidate() {
        boolean is61200Valid = false;
        boolean is61201Valid = true;
        boolean is61202Valid = true;

        Set<String> linksInTopMostNotices = getPointerFromJPath("$.notices[*].links");

        for (String jsonPointer : linksInTopMostNotices) {
            ArrayNode links = (ArrayNode) RdapJson.query(json, jsonPointer);

            for (JsonNode link : links) {
                ObjectNode l = (ObjectNode) link;

                if (RdapJson.optString(l, "rel").equals("terms-of-service")) {
                    is61200Valid = true;

                    if (!RdapJson.optString(l, "href").startsWith(HTTP)) {
                        is61201Valid = false;

                        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
                            .code(-61201)
                            .value(RdapJson.toLegacyString(l))
                            .message("This link must have an href.");

                        results.add(builder.build(queryContext));
                    }


                    if (!RdapJson.optString(l, "value").equals(this.config.getUri().toString())) {
                        is61202Valid = false;

                        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
                            .code(-61202)
                            .value(RdapJson.toLegacyString(l))
                            .message("This link must have a value that is the same as the queried URI.");

                        results.add(builder.build(queryContext));
                    }
                }
            }
        }

        if (!is61200Valid) {
            RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
                .code(-61200)
                .value(RdapJson.toLegacyString(json))
                .message("The response must have one notice to the terms of service.");

            results.add(builder.build(queryContext));
        }

        return is61200Valid && is61201Valid && is61202Valid;
    }
}
