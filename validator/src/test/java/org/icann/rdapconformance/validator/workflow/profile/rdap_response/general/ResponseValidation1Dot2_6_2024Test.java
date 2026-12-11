package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;

import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.junit.jupiter.api.Test;

public class ResponseValidation1Dot2_6_2024Test extends ProfileJsonValidationTestBase {

    public ResponseValidation1Dot2_6_2024Test() {
        super("/validators/profile/rdapConformance/valid.json",
                "rdapResponseProfile_1_2_6_Validation");
    }

    @Override
    public ProfileValidation getProfileValidation() {
        return new ResponseValidation1Dot2_6_2024(queryContext);
    }

    @Test
    public void testValid_BaseFixture_ShouldPass() {
        // Base fixture has valid redacted array — should pass
        validateOk(results);
    }

    @Test
    public void testValid_NoRedactedMember_ShouldPass() {
        jsonObject.remove("redacted");
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_AllStringMembers_ShouldPass() {
        jsonObject.set("redacted", RdapJson.createArray()
                .add(RdapJson.createObject()
                        .set("name", RdapJson.createObject().put("description", "Registry Domain ID"))
                        .put("method", "removal")
                        .put("prePath", "$.handle")
                        .put("pathLang", "jsonpath")));
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_OptionalMembersAbsent_ShouldPass() {
        // None of the optional string members are present — should pass
        jsonObject.set("redacted", RdapJson.createArray()
                .add(RdapJson.createObject()
                        .set("name", RdapJson.createObject().put("type", "Registrant Name"))));
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void testValid_RedactedNotArray_ShouldSkip() {
        // Not a ArrayNode — handled by -62002, this validator skips
        jsonObject.put("redacted", "not an array");
        updateQueryContextJsonData();
        validateOk(results);
    }

    @Test
    public void test62004_MethodIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .put("method", 123);
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62004, RdapJson.toLegacyString(redactedItem),
                "The members 'postPath', 'pathLang', 'prePath', 'replacementPath', and 'method' must be strings.");
    }

    @Test
    public void test62004_PrePathIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("prePath", RdapJson.createObject());
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62004, RdapJson.toLegacyString(redactedItem),
                "The members 'postPath', 'pathLang', 'prePath', 'replacementPath', and 'method' must be strings.");
    }

    @Test
    public void test62004_PostPathIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .set("postPath", RdapJson.createArray());
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62004, RdapJson.toLegacyString(redactedItem),
                "The members 'postPath', 'pathLang', 'prePath', 'replacementPath', and 'method' must be strings.");
    }

    @Test
    public void test62004_PathLangIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .put("pathLang", false);
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62004, RdapJson.toLegacyString(redactedItem),
                "The members 'postPath', 'pathLang', 'prePath', 'replacementPath', and 'method' must be strings.");
    }

    @Test
    public void test62004_ReplacementPathIsNotString_ShouldFail() {
        ObjectNode redactedItem = RdapJson.createObject()
                .set("name", RdapJson.createObject().put("type", "Registrant Name"))
                .put("replacementPath", 99.9);
        jsonObject.set("redacted", RdapJson.createArray().add(redactedItem));

        validate(-62004, RdapJson.toLegacyString(redactedItem),
                "The members 'postPath', 'pathLang', 'prePath', 'replacementPath', and 'method' must be strings.");
    }
}