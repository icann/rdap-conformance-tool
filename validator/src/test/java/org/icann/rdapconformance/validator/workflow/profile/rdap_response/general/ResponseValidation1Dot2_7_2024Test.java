package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;

import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.junit.jupiter.api.Test;

public class ResponseValidation1Dot2_7_2024Test extends ProfileJsonValidationTestBase {

    public ResponseValidation1Dot2_7_2024Test() {
        super("/validators/profile/rdapConformance/valid.json",
                "rdapResponseProfile_1_2_7_Validation");
    }

    @Override
    public ProfileValidation getProfileValidation() {
        return new ResponseValidation1Dot2_7_2024(queryContext);
    }

    @Test
    public void testValid_BaseFixture_ShouldPass() {
        validateOk(results);
    }

    @Test
    public void testValid_NoRedactedMember_ShouldPass() {
        jsonObject.remove("redacted");
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_ReasonAbsent_ShouldPass() {
        // "reason" is optional — object without it is valid
        jsonObject.set("redacted", RdapJson.createArray()
                .add(RdapJson.createObject()
                        .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                        .put("method", "removal")));
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_ReasonWithDescriptionOnly_ShouldPass() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("reason", RdapJson.createObject().put("description", "Server policy"));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_ReasonWithAllAllowedKeys_ShouldPass() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("reason", RdapJson.createObject()
                        .put("lang", "en")
                        .put("type", "Server policy")
                        .put("description", "Data redacted for privacy"));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_RedactedNotArray_ShouldSkip() {
        jsonObject.put("redacted", "not an array");
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void test62005_ReasonIsString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .put("reason", "Server policy");
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62005, RdapJson.toLegacyString(redactedItem),
                "The 'reason' member is an object and may only contain the optional string 'lang', 'type', and 'description'.");
    }

    @Test
    public void test62005_ReasonIsArray_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("reason", RdapJson.createArray().add("Server policy"));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62005, RdapJson.toLegacyString(redactedItem),
                "The 'reason' member is an object and may only contain the optional string 'lang', 'type', and 'description'.");
    }

    @Test
    public void test62005_ReasonHasUnknownKey_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("reason", RdapJson.createObject()
                        .put("description", "Server policy")
                        .put("unknownKey", "value"));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62005, RdapJson.toLegacyString(redactedItem),
                "The 'reason' member is an object and may only contain the optional string 'lang', 'type', and 'description'.");
    }

    @Test
    public void test62005_ReasonDescriptionIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("reason", RdapJson.createObject().put("description", 123));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62005, RdapJson.toLegacyString(redactedItem),
                "The 'reason' member is an object and may only contain the optional string 'lang', 'type', and 'description'.");
    }

    @Test
    public void test62005_ReasonTypeIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("reason", RdapJson.createObject().set("type", RdapJson.createObject()));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62005, RdapJson.toLegacyString(redactedItem),
                "The 'reason' member is an object and may only contain the optional string 'lang', 'type', and 'description'.");
    }

    @Test
    public void test62005_ReasonLangIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("reason", RdapJson.createObject().put("lang", false));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62005, RdapJson.toLegacyString(redactedItem),
                "The 'reason' member is an object and may only contain the optional string 'lang', 'type', and 'description'.");
    }
}