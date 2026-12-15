package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.array;
import static org.icann.rdapconformance.validator.util.TestJson.object;

import static org.icann.rdapconformance.validator.schemavalidator.SchemaValidatorTest.getResource;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.junit.jupiter.api.Test;

public class ResponseValidation2Dot7Dot6Dot1_2024Test extends ProfileJsonValidationTestBase {
    public ResponseValidation2Dot7Dot6Dot1_2024Test() {
        super("/validators/profile/response_validations/vcard/valid_tech_name.json",
            "rdapResponseProfile_2_7_6_1_Validation");
    }

    public ProfileValidation getProfileValidation() {
        QueryContext generalContext = new QueryContext(
            queryContext.getQueryId(),
            queryContext.getConfig(),
            queryContext.getDatasetService(),
            queryContext.getQuery(),
            queryContext.getResults(),
            RDAPQueryType.DOMAIN
        );
        generalContext.setRdapResponseData(queryContext.getRdapResponseData());
        return new ResponseValidation2Dot7Dot6Dot1_2024(generalContext);
    }

    @Test
    public void test65000() {

        array(jsonObject, "entities", 0, "vcardArray", 1).remove(2);

        validate(-65000, "[\"vcard\",[[\"email\",{\"type\":\"work\"},\"text\",\"privacy@dnic.JewellaPrivacy.com\"],[\"version\",{},\"text\",\"4.0\"],[\"org\",{},\"text\",\"Example Inc.\"],[\"adr\",{},\"text\",[\"\",\"Suite 1234\",\"4321 Rue Somewhere\",\"Quebec\",\"QC\",\"G1V 2M2\",\"Canada\"]]]]",
            "The fn property is required on the vcard for the technical contact.");
    }

    @Test
    public void test65001() {
        object(jsonObject, "redacted", 0, "name").put("type", "dummy");

        validate(-65001, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"dummy\"},\"postPath\":\"$.entities[?(@.roles[0]=='technical')]\"}",
            "a redaction of type Tech Name is required.");
    }

    @Test
    public void test65002() {
        object(jsonObject, "redacted", 0).put("postPath", "$.store.book.[");
        validate(-65002, "{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Name\"},\"postPath\":\"$.store.book.[\"}",
            "jsonpath is invalid for Tech Name");
    }

    @Test
    public void test65003() {
        object(jsonObject, "redacted", 0).put("postPath", "$.store.book[");
        validate(-65003, "{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Name\"},\"postPath\":\"$.store.book[\"}",
            "jsonpath must evaluate to a non-empty set for redaction by empty value of Tech Name.");
    }

    @Test
    public void test65004() {
        object(jsonObject, "redacted", 0).put("method", "dummy");
        validate(-65004, "{\"reason\":{\"description\":\"Server policy\"},\"method\":\"dummy\",\"name\":{\"type\":\"Tech Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='technical')]\"}",
            "Tech Name redaction method must be emptyValue");
    }

    @Test
    public void testMalformedRedactedArray() throws java.io.IOException {
        // Load malformed JSON that has malformed redacted object at index 0 
        // but valid "Tech Name" redaction at index 2
        String malformedContent = getResource("/validators/profile/response_validations/vcard/malformed_redacted_test.json");
        jsonObject = RdapJson.parseObject(malformedContent);
        
        // This should not pass validation because "Tech Name" redaction exists at index 2,
        // even though index 0 has malformed "name": null. The fn property is preserved
        // since the "Tech Name" redaction uses emptyValue method, not removal.
        validate(-65005,
                "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":null,\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='technical')]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Email\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='work')]\"}",
                "a redaction of type Tech Name was found but tech name was not redacted.");
    }

    @Test
    public void testMultiRoleTechnical() throws java.io.IOException {
        // REGRESSION TEST: Verify multi-role entities are handled correctly after RCT-345 fix
        // Changed from @.roles[0]=='technical' to @.roles contains 'technical'
        
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);
        
        // Test JSON has entity with roles: ["technical", "registrant"]
        // Now correctly found with 'contains' operator regardless of role position
        
        // Should pass validation with multi-role technical entity
        validate(); // Should pass - technical entity correctly found
    }

    @Test
    public void testMultiRoleTechnical_ValidationActuallyRuns_EmptyFn() throws java.io.IOException {
        // NEGATIVE TEST: Ensure validation logic actually executes for multi-role technical entities
        // This test verifies the technical entity is found and fn validation logic runs
        
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);
        
        // Make fn empty to trigger validation
        ArrayNode fnValue = array(jsonObject, "entities", 0, "vcardArray", 1, 1);
        fnValue.set(3, ""); // Make fn empty
        
        // Remove "Tech Name" redaction to trigger -65001 
        object(jsonObject, "redacted", 1, "name").put("type", "test");
        
        // Expected: Should fail with -65001 because validation logic actually runs
        validate(-65001, 
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')][3]\",\"pathLang\":\"jsonpath\",\"prePath\":\"book\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"test\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}",
            "a redaction of type Tech Name is required.");
    }

    @Test
    public void testMultiRoleTechnical_ValidationRuns_InvalidPostPath() throws java.io.IOException {
        // NEGATIVE TEST: Ensure postPath validation runs for multi-role technical entities
        
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);
        
        // Add required Tech Name redaction with invalid postPath
        ArrayNode redactedArray = array(jsonObject, "redacted");
        ObjectNode techNameRedaction = RdapJson.createObject();
        techNameRedaction.set("reason", RdapJson.createObject().put("description", "Server policy"));
        techNameRedaction.put("method", "emptyValue");
        techNameRedaction.set("name", RdapJson.createObject().put("type", "Tech Name"));
        techNameRedaction.put("postPath", "$invalid[path"); // Invalid JSONPath
        redactedArray.add(techNameRedaction);
        
        // Make fn empty to trigger validation
        ArrayNode fnValue = array(jsonObject, "entities", 0, "vcardArray", 1, 1);
        fnValue.set(3, ""); // Make fn empty
        
        // Expected: Should fail with -65002 because validation logic runs and finds invalid JSONPath
        validate(-65002, RdapJson.toLegacyString(techNameRedaction), "jsonpath is invalid for Tech Name");
    }

    @Test
    public void test65005_TechNameRedactionPresentButFnNotEmpty() throws java.io.IOException {
        // Setup: technical entity with non-empty fn and Tech Name redaction present
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);
        // Ensure fn is non-empty
        ArrayNode fnValue = array(jsonObject, "entities", 0, "vcardArray", 1, 1);
        fnValue.set(3, "Multi Role User");
        // Add Tech Name redaction
        ArrayNode redactedArray = array(jsonObject, "redacted");
        ObjectNode techNameRedaction = RdapJson.createObject();
        techNameRedaction.set("reason", RdapJson.createObject().put("description", "Server policy"));
        techNameRedaction.put("method", "emptyValue");
        techNameRedaction.set("name", RdapJson.createObject().put("type", "Tech Name"));
        techNameRedaction.put("postPath", "$.entities[?(@.roles[0]=='technical')]");
        redactedArray.add(techNameRedaction);
        // Should trigger -65005
        validate(-65005, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')][3]\",\"pathLang\":\"jsonpath\",\"prePath\":\"book\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/3:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='technical')]\"}", "a redaction of type Tech Name was found but tech name was not redacted.");
    }

    @Test
    public void testNoRedactionNeededWhenFnNotEmpty() throws java.io.IOException {
        // Setup: technical entity with non-empty fn and NO Tech Name redaction
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);
        // Ensure fn is non-empty
        ArrayNode fnValue = array(jsonObject, "entities", 0, "vcardArray", 1, 1);
        fnValue.set(3, "Multi Role User");
        // Remove any Tech Name redaction if present
        ArrayNode redactedArray = array(jsonObject, "redacted");
        for (int i = redactedArray.size() - 1; i >= 0; i--) {
            ObjectNode red = object(redactedArray, i);
            if (red.has("name") && RdapJson.optString(object(red, "name"), "type").equalsIgnoreCase("Tech Name")) {
                redactedArray.remove(i);
            }
        }
        // Should pass validation (no error)
        validate();
    }

    @Test
    public void testMalformedRedactedObjectException() throws Exception {
        // Test to cover lines 57-58: Exception handling in redacted object processing
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);

        // Make fn empty to trigger redaction validation
        ArrayNode fnValue = array(jsonObject, "entities", 0, "vcardArray", 1, 1);
        fnValue.set(3, "");

        // Create malformed redacted object that will cause exception in name extraction
        ArrayNode redactedArray = array(jsonObject, "redacted");
        ObjectNode malformedRedaction = RdapJson.createObject();
        malformedRedaction.set("reason", RdapJson.createObject().put("description", "Server policy"));
        malformedRedaction.put("method", "emptyValue");
        // Create malformed name object - use array instead of object to cause ClassCastException
        malformedRedaction.set("name", RdapJson.createArray().add("Tech Name"));
        redactedArray.set(0, malformedRedaction); // Insert at beginning

        // Should trigger -65001 because the malformed redaction is skipped and no valid Tech Name found
        // Update expected value based on actual result
        validate(-65001, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":[\"Tech Name\"]}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}",
                 "a redaction of type Tech Name is required.");
    }

    @Test
    public void testFnValueAccessException() throws Exception {
        // Test to cover line 85: Exception when accessing fn value
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);

        // Modify the fn array to have insufficient elements (will cause IndexOutOfBoundsException on .get(3))
        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);
        ArrayNode fnArray = array(vcardArray, 1); // Get the fn property array
        // Remove elements so .get(3) will fail
        while (fnArray.size() > 2) {
            fnArray.remove(fnArray.size() - 1);
        }

        // Remove any existing Tech Name redactions to force -65001 error
        ArrayNode redactedArray = array(jsonObject, "redacted");
        for (int i = redactedArray.size() - 1; i >= 0; i--) {
            ObjectNode red = object(redactedArray, i);
            if (red.has("name") && RdapJson.optString(object(red, "name"), "type").equalsIgnoreCase("Tech Name")) {
                redactedArray.remove(i);
            }
        }

        // Should trigger -65001 because exception causes isFnEmpty=true, and no Tech Name redaction exists
        validate(-65001, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')][3]\",\"pathLang\":\"jsonpath\",\"prePath\":\"book\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}",
                 "a redaction of type Tech Name is required.");
    }

    @Test
    public void testPostPathAccessException() throws Exception {
        // Test to cover line 151: Exception when accessing postPath property
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);

        // Make fn empty to trigger redaction validation
        ArrayNode fnValue = array(jsonObject, "entities", 0, "vcardArray", 1, 1);
        fnValue.set(3, "");

        // Create Tech Name redaction without postPath property
        ArrayNode redactedArray = array(jsonObject, "redacted");
        ObjectNode techNameRedaction = RdapJson.createObject();
        techNameRedaction.set("reason", RdapJson.createObject().put("description", "Server policy"));
        techNameRedaction.put("method", "emptyValue");
        techNameRedaction.set("name", RdapJson.createObject().put("type", "Tech Name"));
        techNameRedaction.put("pathLang", "jsonpath");
        // Don't set postPath - this will cause JSONException when accessing it
        redactedArray.add(techNameRedaction);

        // Should trigger -65002 because postPath is null (due to exception)
        validate(-65002, RdapJson.toLegacyString(techNameRedaction), "jsonpath is invalid for Tech Name");
    }

    @Test
    public void testMethodAccessException() throws Exception {
        // Test to cover line 163: Exception when accessing method property
        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);

        // Make fn empty to trigger redaction validation
        ArrayNode fnValue = array(jsonObject, "entities", 0, "vcardArray", 1, 1);
        fnValue.set(3, "");

        // Create Tech Name redaction with valid postPath but without method property
        ArrayNode redactedArray = array(jsonObject, "redacted");
        ObjectNode techNameRedaction = RdapJson.createObject();
        techNameRedaction.set("reason", RdapJson.createObject().put("description", "Server policy"));
        techNameRedaction.set("name", RdapJson.createObject().put("type", "Tech Name"));
        techNameRedaction.put("pathLang", "jsonpath");
        techNameRedaction.put("postPath", "$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[0]=='fn')][3]");
        // Don't set method - this will cause JSONException when accessing it
        redactedArray.add(techNameRedaction);

        // Should trigger -65004 because method is null (due to exception)
        validate(-65004, RdapJson.toLegacyString(techNameRedaction), "Tech Name redaction method must be emptyValue");
    }
}
