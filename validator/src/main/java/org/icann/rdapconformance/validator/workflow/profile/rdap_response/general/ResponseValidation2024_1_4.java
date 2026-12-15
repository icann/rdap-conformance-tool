package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import org.icann.rdapconformance.validator.jcard.JcardCategoriesSchemas;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.RDAPProfileVcardArrayValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;

public class ResponseValidation2024_1_4 extends RDAPProfileVcardArrayValidation {

    public static final String ADDRESS_CATEGORY = "adr";
    private final QueryContext queryContext;

    public ResponseValidation2024_1_4(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults(), qctx);
        this.queryContext = qctx;
    }

    @Override
    public String getGroupName() {
        return "rdapResponseProfile2024_1_4_Validation";
    }

    @Override
    protected boolean validateVcardArray(String category, ArrayNode categoryJsonArray,
                                         String jsonExceptionPointer, JcardCategoriesSchemas jcardCategoriesSchemas) {
        if (category.equals(ADDRESS_CATEGORY)) {
            JsonNode address = categoryJsonArray.size() > 3 ? categoryJsonArray.get(3) : null;
            if (address != null && address.isArray()) {
                ArrayNode addressArray = (ArrayNode) address;
                if (addressArray.size() <= 6) {
                    // adr array too short — country name is missing → fail with -62100
                    results.add(RDAPValidationResult.builder()
                            .code(-62100)
                            .value(jsonExceptionPointer + ":" + RdapJson.toLegacyString(categoryJsonArray))
                            .message("All country names MUST be an empty string.")
                            .build(queryContext));
                    return false;
                }
                JsonNode countryObj = addressArray.get(6);
                if (!countryObj.isString() || !countryObj.asString().isEmpty()) {
                    results.add(RDAPValidationResult.builder()
                            .code(-62100)
                            .value(jsonExceptionPointer + ":" + RdapJson.toLegacyString(categoryJsonArray))
                            .message("All country names MUST be an empty string.")
                            .build(queryContext));
                    return false;
                }
            }
        }
        return true;
    }
}