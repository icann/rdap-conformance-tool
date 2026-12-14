package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain;

import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class ResponseValidation2Dot6Dot3_2024 extends ProfileJsonValidation {

    private final RDAPValidatorConfiguration config;
    private final RDAPQueryType queryType;
    private final QueryContext queryContext;
    private static final String NOT_FOUND = "not_found";

    public ResponseValidation2Dot6Dot3_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.config = qctx.getConfig();
        this.queryType = qctx.getQueryType();
        this.queryContext = qctx;
    }

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot6Dot3_2024.class);
    public static final String NOTICES_PATH = "$.notices[*]";
    private Set<String> noticePointersValue = null;

    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_6_3_Validation";
    }

    @Override
    public boolean doLaunch() {
        return queryType.equals(RDAPQueryType.DOMAIN);
    }

    @Override
    protected boolean doValidate() throws Exception {
        boolean isValid = true;
        noticePointersValue = getPointerFromJPath(NOTICES_PATH);
        var statusCodes = checkStatusCodeForNotices();
        isValid = statusCodes.isValid();
        if(isValid) {
            isValid = isStatusCodesDescriptionValidate(statusCodes);
             if(isValid) {
                isValid = hasStatusCodesLinksArray(statusCodes);
             }
        }

        return isValid;
    }

    private StatusCodeObjectToValidate checkStatusCodeForNotices() {
        ObjectNode statusCodeNotice = null;
        for (String noticeJsonPointer : noticePointersValue) {
            ObjectNode notice = (ObjectNode) RdapJson.query(json, noticeJsonPointer);
            JsonNode title = RdapJson.get(notice, "title");
            if(title.isString()) {
                String noticeTitle = title.asString();
                if(noticeTitle.trim().equalsIgnoreCase("Status Codes")) {
                    statusCodeNotice = notice;
                }
            }
        }

        if(Objects.isNull(statusCodeNotice)) {
            results.add(RDAPValidationResult.builder()
                    .code(-46601)
                    .value(getResultValue(noticePointersValue))
                    .message("The notice for Status Codes was not found.")
                    .build(queryContext));

            return new StatusCodeObjectToValidate(statusCodeNotice, false);
        }

        return new StatusCodeObjectToValidate(statusCodeNotice, true);
    }

    private boolean isStatusCodesDescriptionValidate(StatusCodeObjectToValidate statusCodeObject) {
        if(statusCodeObject.notice() == null) {
            return false;
        }

        if(RdapJson.get(statusCodeObject.notice(), "description") instanceof ArrayNode descriptions) {
            var noticeDescriptions = convertJsonArrayToArrayListOfStrings(descriptions);
            var statusDescription = noticeDescriptions.stream().filter(desc -> desc.trim().equalsIgnoreCase(
                    "For more information on domain status codes, please visit https://icann.org/epp"))
                    .findAny();
            if(statusDescription.isEmpty()) {
                results.add(RDAPValidationResult.builder()
                        .code(-46602)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for Status Codes does not have the proper description.")
                        .build(queryContext));
                return false;
            }
        } else {
            results.add(RDAPValidationResult.builder()
                    .code(-46602)
                    .value(getResultValue(noticePointersValue))
                    .message("The notice for Status Codes does not have the proper description.")
                    .build(queryContext));
            return false;
        }

        return true;
    }

    private boolean hasStatusCodesLinksArray(StatusCodeObjectToValidate statusCodeObject) {
        JsonNode linksArray;
        if(statusCodeObject.notice() == null) {
            return false;
        }

        // When links is not found throws an exception
        try {
            linksArray = RdapJson.get(statusCodeObject.notice(), "links");
        } catch (RdapJsonException e) {
            results.add(RDAPValidationResult.builder()
                    .code(-46603)
                    .value(getResultValue(noticePointersValue))
                    .message("The notice for Status Codes does not have links.")
                    .build(queryContext));
            return false;
        }

        if(linksArray instanceof ArrayNode links) {
            var noticelinks = convertJsonArrayToArrayListOfObjects(links);
            var statusLink = noticelinks.stream().filter(l -> l.href().trim().equalsIgnoreCase(
                    "https://icann.org/epp")).findAny();
            if(statusLink.isEmpty()) {
                results.add(RDAPValidationResult.builder()
                        .code(-46604)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for Status Codes does not have a link to the status codes.")
                        .build(queryContext));
                return false;
            }

            if(!statusLink.get().rel().equalsIgnoreCase("glossary")) {
                results.add(RDAPValidationResult.builder()
                        .code(-46605)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for Status Codes does not have a link relation type of glossary")
                        .build(queryContext));
                return false;
            }

            if(!statusLink.get().value().equals(this.config.getUri().toString())) {
                results.add(RDAPValidationResult.builder()
                        .code(-46606)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for Status Codes does not have a link value of the request URL.")
                        .build(queryContext));
                return false;
            }
        }

        return true;
    }

    public static List<String> convertJsonArrayToArrayListOfStrings(ArrayNode jsonArray) {
        List<String> list = new ArrayList<>();
        for (int i = 0; i < jsonArray.size(); i++) {
            JsonNode item = jsonArray.get(i);
            if (!item.isString()) {
                throw new RdapJsonException("JSONArray[" + i + "] is not a String.");
            }
            list.add(item.asString());
        }
        return list;
    }

    public static List<LinksObjectToValidate> convertJsonArrayToArrayListOfObjects(ArrayNode jsonArray) {
        List<LinksObjectToValidate> list = new ArrayList<>();
        for (int i = 0; i < jsonArray.size(); i++) {
            JsonNode item = jsonArray.get(i);
            if (!item.isObject()) {
                throw new RdapJsonException("JSONArray[" + i + "] is not a JSONObject.");
            }
            ObjectNode jsonObject = (ObjectNode) item;
            try {
                list.add(new LinksObjectToValidate(
                        getStringOrDefault(jsonObject, "value"),
                        getStringOrDefault(jsonObject, "rel"),
                        getStringOrDefault(jsonObject, "href")));
            } catch (Exception e) {
                logger.debug("Exception trying to convert LinksObjectToValidate {}", e.getMessage());
                list.add(new LinksObjectToValidate(NOT_FOUND, NOT_FOUND, NOT_FOUND));
            }
        }
        return list;
    }

    private static String getStringOrDefault(ObjectNode obj, String key) {
        try {
            return RdapJson.getString(obj, key);
        } catch (RdapJsonException e) {
            logger.debug("Exception trying to convert LinksObjectToValidate {}", e.getMessage());
            return NOT_FOUND;
        }
    }
}


record StatusCodeObjectToValidate(ObjectNode notice, boolean isValid){}
record LinksObjectToValidate(String value, String rel, String href){}
