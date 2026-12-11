package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;

import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.junit.jupiter.api.Test;

public class ResponseValidation1Dot2_5_2024Test extends ProfileJsonValidationTestBase {

    public ResponseValidation1Dot2_5_2024Test() {
        super("/validators/profile/rdapConformance/valid.json",
                "rdapResponseProfile_1_2_5_Validation");
    }

    @Override
    public ProfileValidation getProfileValidation() {
        return new ResponseValidation1Dot2_5_2024(queryContext);
    }

    @Test
    public void testValid_NoRedactedMember_ShouldPass() {
        jsonObject.remove("redacted");
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_NameWithDescriptionOnly_ShouldPass() {
        jsonObject.set("redacted", RdapJson.createArray()
                .add(RdapJson.createObject().set("name",
                        RdapJson.createObject().put("description", "Registry Domain ID"))));
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_NameWithTypeOnly_ExplicitTest_ShouldPass() {
        jsonObject.set("redacted", RdapJson.createArray()
                .add(RdapJson.createObject().set("name",
                        RdapJson.createObject().put("type", "Registrant Name"))));
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void test62003_MissingNameMember_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject().set("reason",
                RdapJson.createObject().put("description", "Server policy"));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62003, RdapJson.toLegacyString(redactedItem),
                "The 'name' must be an object with either the strings 'type' or 'description'");
    }

    @Test
    public void test62003_NameIsString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject().put("name", "Registrant Name");
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62003, RdapJson.toLegacyString(redactedItem),
                "The 'name' must be an object with either the strings 'type' or 'description'");
    }

    @Test
    public void test62003_NameHasBothTypeAndDescription_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject().set("name",
                RdapJson.createObject()
                        .put("type", "Registrant Name")
                        .put("description", "Registry Domain ID"));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62003, RdapJson.toLegacyString(redactedItem),
                "The 'name' must be an object with either the strings 'type' or 'description'");
    }

    @Test
    public void test62003_NameIsEmptyObject_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject().set("name", RdapJson.createObject());
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62003, RdapJson.toLegacyString(redactedItem),
                "The 'name' must be an object with either the strings 'type' or 'description'");
    }

    @Test
    public void testValid_RedactedNotArray_ShouldSkip() {
        // Not a ArrayNode — handled by -62002, this validator skips
        jsonObject.put("redacted", "not an array");
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void test62003_NameHasBothKeysOneNonString_ShouldFail() {
        // Both keys present — fails on key exclusivity regardless of value types
        ObjectNode redactedItem = RdapJson.createObject().set("name",
                RdapJson.createObject()
                        .put("type", "Registrant Name")
                        .put("description", 123));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62003, RdapJson.toLegacyString(redactedItem),
                "The 'name' must be an object with either the strings 'type' or 'description'");
    }

    @Test
    public void test62003_NameTypeIsNonString_ShouldFail() {
        // Only "type" present but value is not a string
        ObjectNode redactedItem = RdapJson.createObject().set("name",
                RdapJson.createObject().put("type", 123));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62003, RdapJson.toLegacyString(redactedItem),
                "The 'name' must be an object with either the strings 'type' or 'description'");
    }

    @Test
    public void test62003_NameDescriptionIsNonString_ShouldFail() {
        // Only "description" present but value is not a string
        ObjectNode redactedItem = RdapJson.createObject().set("name",
                RdapJson.createObject().set("description", RdapJson.createObject()));
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62003, RdapJson.toLegacyString(redactedItem),
                "The 'name' must be an object with either the strings 'type' or 'description'");
    }
}