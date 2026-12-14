package org.icann.rdapconformance.validator.workflow.profile.tig_section.registry;

import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import java.util.regex.Pattern;

public final class TigValidation3Dot2_2024 extends ProfileJsonValidation {

    private final RDAPValidatorConfiguration config;
    private final RDAPQueryType queryType;
    private final org.icann.rdapconformance.validator.QueryContext queryContext;

    private static final Pattern DOMAIN_QUERY_PATTERN_FLEXIBLE = Pattern.compile("^https?://[^/]+/.*domain/.+$");
    
    // Error messages
    private static final String ERROR_23201_MESSAGE = "a value property must be specified and it must match the URI of the query.";
    private static final String ERROR_23202_MESSAGE = "the href property must be domain query as defined by Section 3.1.3 of RFC 9082.";
    
    // Field names
    private static final String LINKS_FIELD = "links";
    private static final String VALUE_FIELD = "value";
    private static final String REL_FIELD = "rel";
    private static final String HREF_FIELD = "href";
    private static final String ENTITIES_FIELD = "entities";
    private static final String PUBLIC_IDS_FIELD = "publicIds";
    private static final String IDENTIFIER_FIELD = "identifier";
    private static final String REL_RELATED = "related";
    
    // Excluded registrar IDs
    private static final String[] EXCLUDED_REGISTRAR_IDS = {"9994", "9995", "9996", "9997", "9998", "9999"};


    public TigValidation3Dot2_2024(org.icann.rdapconformance.validator.QueryContext queryContext) {
        super(queryContext.getRdapResponseData(), queryContext.getResults());
        this.config = queryContext.getConfig();
        this.queryType = queryContext.getQueryType();
        this.queryContext = queryContext;
    }

    @Override
    public String getGroupName() {
        return "tigSection_3_2_Validation";
    }

    @Override
    public boolean doValidate() {
        if (isExcludedRegistrarId()) {
            return true;
        }

        boolean isValid23201 = validate23201();
        boolean isValid23202 = validate23202();
        
        return isValid23201 && isValid23202;
    }
    
    private boolean validate23201() {
        boolean isValid = false;
        ArrayNode links = RdapJson.optArray(json, LINKS_FIELD);
        if (links != null) {
            for (JsonNode link : links) {
                ObjectNode l = (ObjectNode) link;
                if (RdapJson.optString(l, VALUE_FIELD).equals(this.config.getUri().toString())) {
                    isValid = true;
                }
            }
        } else {
            // if there is no link data structure, it will be reported by the original TigValidation3Dot2 using error code 23200
            isValid = true;
        }

        if(!isValid) {
            // links cannot be null here: a missing links array sets isValid = true above
            RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
                .code(-23201)
                .value(RdapJson.toLegacyString(links))
                .message(ERROR_23201_MESSAGE);

            results.add(builder.build(queryContext));
        }
        
        return isValid;
    }
    
    private boolean validate23202() {
        boolean isValid = true;
        ArrayNode links = RdapJson.optArray(json, LINKS_FIELD);
        
        if (links != null) {
            for (JsonNode link : links) {
                ObjectNode l = (ObjectNode) link;
                // Check links with rel="related" that have href (same as -23200 test)
                if (RdapJson.optString(l, REL_FIELD).equals(REL_RELATED) && l.has(HREF_FIELD)) {
                    String href = RdapJson.optString(l, HREF_FIELD);
                    if (href.isEmpty() || !DOMAIN_QUERY_PATTERN_FLEXIBLE.matcher(href).matches()) {
                        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
                            .code(-23202)
                            .value(RdapJson.toLegacyString(l))
                            .message(ERROR_23202_MESSAGE);

                        results.add(builder.build(queryContext));
                        isValid = false;
                    }
                }
            }
        }
        
        return isValid;
    }

    public boolean isExcludedRegistrarId() {
        boolean isExcluded = false;
        ArrayNode entities = RdapJson.optArray(json, ENTITIES_FIELD);
        if (entities != null) {
            for (JsonNode entitiesEntryObj : entities) {
                ObjectNode entitiesEntry = (ObjectNode) entitiesEntryObj;
                ArrayNode publicIds = RdapJson.optArray(entitiesEntry, PUBLIC_IDS_FIELD);
                if (publicIds != null) {
                    for (JsonNode publicIdsEntryObj : publicIds) {
                        ObjectNode publicIdsEntry = (ObjectNode) publicIdsEntryObj;
                        String identifier = RdapJson.optString(publicIdsEntry, IDENTIFIER_FIELD, "");
                        for (String excludedId : EXCLUDED_REGISTRAR_IDS) {
                            if (identifier.equals(excludedId)) {
                                isExcluded = true;
                                break;
                            }
                        }
                        if (isExcluded) break;
                    }
                }
                if (isExcluded) break;
            }
        }
        return isExcluded;
    }
    
    // Backward compatibility method
    public boolean isRegistrarId9999() {
        return isExcludedRegistrarId();
    }

    @Override
    public boolean doLaunch() {
        return config.isGtldRegistry() && queryType.equals(RDAPQueryType.DOMAIN);
    }
}