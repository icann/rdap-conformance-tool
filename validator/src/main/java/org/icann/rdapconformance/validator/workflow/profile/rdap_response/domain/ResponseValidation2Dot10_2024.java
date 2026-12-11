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

public class ResponseValidation2Dot10_2024 extends ProfileJsonValidation {

    private final RDAPValidatorConfiguration config;
    private final RDAPQueryType queryType;
    private final QueryContext queryContext;
    private static final String NOT_FOUND = "not_found";

    public ResponseValidation2Dot10_2024(QueryContext qctx) {
        super(qctx.getRdapResponseData(), qctx.getResults());
        this.config = qctx.getConfig();
        this.queryType = qctx.getQueryType();
        this.queryContext = qctx;
    }

    private static final Logger logger = LoggerFactory.getLogger(ResponseValidation2Dot10_2024.class);
    private static final String NOTICES_PATH = "$.notices[*]";
    private Set<String> noticePointersValue = null;


    @Override
    public String getGroupName() {
        return "rdapResponseProfile_2_10_Validation";
    }

    @Override
    public boolean doLaunch() {
        return queryType.equals(RDAPQueryType.DOMAIN);
    }

    @Override
    protected boolean doValidate() throws Exception {
        boolean isValid = true;
        noticePointersValue = getPointerFromJPath(NOTICES_PATH);
        var rddsInaccuracy = checkRDDSInaccuracyForNotices();
        isValid = rddsInaccuracy.isValid();
        if(isValid) {
            isValid = isInaccuracyComplaintDescriptionValidate(rddsInaccuracy);
            if(isValid) {
                isValid = hasInaccuracyComplaintLinksArray(rddsInaccuracy);
            }
        }

        return isValid;
    }

    private RDDSInaccuracyObjectToValidate checkRDDSInaccuracyForNotices() {
        ObjectNode inaccuracyComplaintNotice = null;
        for (String noticeJsonPointer : noticePointersValue) {
            ObjectNode notice = (ObjectNode) RdapJson.query(json, noticeJsonPointer);
            JsonNode title = RdapJson.get(notice, "title");
            if(title.isString()) {
                String noticeTitle = title.asString();
                if(noticeTitle.trim().equalsIgnoreCase("RDDS Inaccuracy Complaint Form")) {
                    inaccuracyComplaintNotice = notice;
                }
            }
        }

        if(Objects.isNull(inaccuracyComplaintNotice)) {
            results.add(RDAPValidationResult.builder()
                    .code(-46701)
                    .value(getResultValue(noticePointersValue))
                    .message("The notice for RDDS Inaccuracy Complaint Form was not found.")
                    .build(queryContext));

            return new RDDSInaccuracyObjectToValidate(inaccuracyComplaintNotice, false);
        }

        return new RDDSInaccuracyObjectToValidate(inaccuracyComplaintNotice, true);
    }

    private boolean isInaccuracyComplaintDescriptionValidate(RDDSInaccuracyObjectToValidate rddsInaccuracyObject) {
        if(rddsInaccuracyObject.notice() == null) {
            return false;
        }

        if(RdapJson.get(rddsInaccuracyObject.notice(), "description") instanceof ArrayNode descriptions) {
            var noticeDescriptions = convertJsonArrayToArrayListOfStrings(descriptions);
            var statusDescription = noticeDescriptions.stream().filter(desc -> desc.trim().equalsIgnoreCase(
                            "URL of the ICANN RDDS Inaccuracy Complaint Form: https://icann.org/wicf"))
                    .findAny();
            if(statusDescription.isEmpty()) {
                results.add(RDAPValidationResult.builder()
                        .code(-46702)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for RDDS Inaccuracy Complaint Form does not have the proper description.")
                        .build(queryContext));
                return false;
            }
        } else {
            results.add(RDAPValidationResult.builder()
                    .code(-46702)
                    .value(getResultValue(noticePointersValue))
                    .message("The notice for RDDS Inaccuracy Complaint Form does not have the proper description.")
                    .build(queryContext));
            return false;
        }

        return true;
    }

    private boolean hasInaccuracyComplaintLinksArray(RDDSInaccuracyObjectToValidate rddsInaccuracyObject) {
        JsonNode linksArray;
        if(rddsInaccuracyObject.notice() == null) {
            return false;
        }

        // When links is not found throws an exception
        try {
            linksArray = RdapJson.get(rddsInaccuracyObject.notice(), "links");
        } catch (RdapJsonException e) {
            results.add(RDAPValidationResult.builder()
                    .code(-46703)
                    .value(getResultValue(noticePointersValue))
                    .message("The notice for RDDS Inaccuracy Complaint Form does not have links.")
                    .build(queryContext));
            return false;
        }

        if(linksArray instanceof ArrayNode links) {
            var noticelinks = convertJsonArrayToArrayListOfObjects(links);
            var inaccuracyComplaintLink = noticelinks.stream().filter(l -> l.href().trim().equalsIgnoreCase(
                    "https://icann.org/wicf")).findAny();
            if(inaccuracyComplaintLink.isEmpty()) {
                results.add(RDAPValidationResult.builder()
                        .code(-46704)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for RDDS Inaccuracy Complaint Form does not have a link to the complaint form.")
                        .build(queryContext));
                return false;
            }

            if(!inaccuracyComplaintLink.get().rel().equalsIgnoreCase("help")) {
                results.add(RDAPValidationResult.builder()
                        .code(-46705)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for RDDS Inaccuracy Complaint Form does not have a link relation type of help")
                        .build(queryContext));
                return false;
            }

            if(!inaccuracyComplaintLink.get().value().equals(this.config.getUri().toString())) {
                results.add(RDAPValidationResult.builder()
                        .code(-46706)
                        .value(getResultValue(noticePointersValue))
                        .message("The notice for RDDS Inaccuracy Complaint Form does not have a link value of the request URL.")
                        .build(queryContext));
                return false;
            }
        }

        return true;
    }

    public static boolean isValidURL(String urlString) {
        try {
            URL url = new URL(urlString);
            url.toURI();
            return true;
        } catch (MalformedURLException | URISyntaxException e) {
            logger.info("url is invalid: {}", e.getMessage());
            return false;
        }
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
                        RdapJson.getString(jsonObject, "value"),
                        RdapJson.getString(jsonObject, "rel"),
                        RdapJson.getString(jsonObject, "href")));
            } catch (Exception e) {
                logger.debug("Exception trying to convert LinksObjectToValidate {}", e.getMessage());
                list.add(new LinksObjectToValidate(NOT_FOUND, NOT_FOUND, NOT_FOUND));
            }

        }
        return list;
    }
}


record RDDSInaccuracyObjectToValidate(ObjectNode notice, boolean isValid){}
