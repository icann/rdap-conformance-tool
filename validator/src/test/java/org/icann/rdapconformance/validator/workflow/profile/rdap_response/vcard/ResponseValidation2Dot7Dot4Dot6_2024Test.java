package org.icann.rdapconformance.validator.workflow.profile.rdap_response.vcard;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.array;
import static org.icann.rdapconformance.validator.util.TestJson.object;

import static org.icann.rdapconformance.validator.schemavalidator.SchemaValidatorTest.getResource;

import org.apache.commons.lang3.StringUtils;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

public class ResponseValidation2Dot7Dot4Dot6_2024Test extends ProfileJsonValidationTestBase {

    static final String postalCodePointer =
            "#/entities/0/vcardArray/1/3:[\"adr\",{},\"text\",[\"\",\"Suite 1236\",\"4321 Rue Somewhere\",\"Quebec\",\"QC\",3,\"Canada\"]]";
    static final String namePointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"test\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String pathLangBadPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Postal Code\"},\"postPath\":\"$test\",\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String postPathNotExistingPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Postal Code\"},\"postPath\":\"$.status[*]\",\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String methodPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"test2\",\"name\":{\"type\":\"Registrant Postal Code\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";

    /*
        {
      "name": {
        "type": "Registrant Postal Code"
      },
      "postPath": "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]",
      "pathLang": "jsonpath",
      "method": "emptyValue",
      "reason": {
        "description": "Server policy"
      }
    },
     */

    public ResponseValidation2Dot7Dot4Dot6_2024Test() {
        super("/validators/profile/response_validations/vcard/valid_address_postal_code.json",
                "rdapResponseProfile_2_7_4_6_Validation");
    }

    @BeforeEach
    public void setUp() throws IOException {
        super.setUp();
    }

    public ProfileValidation getProfileValidation() {
        return new ResponseValidation2Dot7Dot4Dot6_2024(queryContext);
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot6_2024_No_Registrant() {
        ArrayNode roles = array(jsonObject, "entities", 0, "roles");
        roles.set(0, "registrar");
        validate();
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot6_2024_63600() {
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);

        postalCodeValue.set(5, 3);
        validate(-63600, postalCodePointer, "The postal code value of the adr property is required on the vcard for the registrant.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot6_2024_63601() {
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);

        postalCodeValue.set(5, StringUtils.EMPTY);
        object(redactedObject, "name").put("type", "test");
        validate(-63601, namePointer, "a redaction of type Registrant Postal Code is required.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot6_2024_63602_By_PathLang_NotValid() {
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");

        postalCodeValue.set(5, StringUtils.EMPTY);
        redactedObject.put("postPath", "$test");
        validate(-63602, pathLangBadPointer, "jsonpath is invalid for Registrant Postal Code.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot6_2024_63603_By_MissingPathLang_Bad_PrePath() {
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");

        postalCodeValue.set(5, StringUtils.EMPTY);
        redactedObject.remove("pathLang");
        redactedObject.put("postPath", "$.status[*]");
        validate(-63603, postPathNotExistingPointer, "jsonpath must evaluate to non-empty set for redaction by empty value of Registrant Postal Code.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot6_2024_63604_By_Method() {
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");

        postalCodeValue.set(5, StringUtils.EMPTY);
        redactedObject.put("method", "test2");
        validate(-63604, methodPointer, "Registrant Postal Code redaction method must be emptyValue");
    }

    @Test
    public void testRealWorldData_IcannOrgResponse_ShouldNotTriggerFalsePositive63601() throws Exception {
        // This test uses real-world RDAP data from icann.org to prevent regression
        // The issue was that mixed redacted objects (some with name.type, some with name.description)
        // caused exceptions that incorrectly triggered -63601 validation failures

        // Load real-world data from icann.org RDAP response
        String realWorldContent = getResource("/validators/profile/response_validations/vcard/icann_org_postal_code_real_world.json");
        jsonObject = RdapJson.parseObject(realWorldContent);

        // The real data has:
        // 1. registrant entity with empty postal code at adr[3][5]: ""
        // 2. redacted array with mixed objects:
        //    - Objects with name.type (e.g., "Registrant Postal Code", "Registry Domain ID") 
        //    - Objects with name.description (e.g., "Administrative Contact", "Technical Contact")
        // 3. Proper "Registrant Postal Code" redaction object exists at redacted[7]

        // Before the fix: Exception thrown when processing objects with name.description
        // caused immediate -63601 failure, preventing discovery of valid "Registrant Postal Code" redaction

        // After the fix: Code skips objects that cause exceptions and finds the valid redaction
        // This should pass without any validation errors
        validate();
    }

    @Test
    public void testMultiplePostalCodeProperties_OneEmptyOneWithValue_ShouldTriggerRedactionValidation() {
        // This test demonstrates the CORRECT behavior:
        // When there are multiple adr properties and ANY postal code is empty, 
        // redaction validations (-63601 to -63604) SHOULD be triggered to ensure
        // the empty postal code is properly redacted according to the specification.

        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);

        // Add a SECOND adr property with EMPTY postal code
        ArrayNode emptyPostalCodeAdr = RdapJson.createArray();
        emptyPostalCodeAdr.add("adr");           // [0] = property name
        emptyPostalCodeAdr.add(RdapJson.createObject()); // [1] = parameters
        emptyPostalCodeAdr.add("text");          // [2] = type
        ArrayNode emptyPostalCodeValue = RdapJson.createArray();
        emptyPostalCodeValue.add("");  // [0] = post-office-box
        emptyPostalCodeValue.add("");  // [1] = extended-address  
        emptyPostalCodeValue.add("");  // [2] = street-address
        emptyPostalCodeValue.add("");  // [3] = locality
        emptyPostalCodeValue.add("");  // [4] = region
        emptyPostalCodeValue.add("");  // [5] = postal-code (EMPTY)
        emptyPostalCodeValue.add("");  // [6] = country-name
        emptyPostalCodeAdr.add(emptyPostalCodeValue); // [3] = address array

        // Insert the empty postal code adr property into the vcard array
        vcardArray.add(emptyPostalCodeAdr);

        // The original adr property at index 3 still has postal code "G1V 2M2"
        // So we now have:
        // - adr[3][3][5] = "G1V 2M2" (has value)
        // - adr[8][3][5] = "" (empty - our newly added one)

        // According to the specification: "If the postal code value of the adr property above is present but empty, 
        // the following tests apply" - this means if ANY postal code is empty, trigger redaction validations.
        // The code should find the empty postal code and verify that proper redaction is configured.

        // Expected: Redaction validations should trigger and pass because the test data 
        // has proper "Registrant Postal Code" redaction configured in the redacted array
        validate(); // This should pass - redaction validations trigger and find proper configuration
    }

    @Test
    public void testPostalCodeWithNonStringValue_ShouldTrigger63600() {
        // Test the logic at line 55: if(vcardAddressValuesArray.get(5) instanceof String postalCode)
        // When postal code at index 5 is not a String, it should trigger -63600 validation error

        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);
        ArrayNode adrProperty = array(vcardArray, 3); // Get the existing adr property
        ArrayNode adrValues = array(adrProperty, 3);  // Get the address values array

        // Change the postal code from string to a number (non-string)
        adrValues.set(5, 12345); // Now adr[3][5] is an integer, not a string

        // Expected: Since postal code is not a string, it should trigger -63600 error
        // The value will show the modified postal code (12345 instead of original value)
        String expectedPointer = "#/entities/0/vcardArray/1/3:[\"adr\",{},\"text\",[\"\",\"Suite 1236\",\"4321 Rue Somewhere\",\"Quebec\",\"QC\",12345,\"Canada\"]]";
        validate(-63600, expectedPointer, "The postal code value of the adr property is required on the vcard for the registrant.");
    }

    @Test
    public void testMixedPostalCodeTypes_OnlyStringValuesProcessed() {
        // Test multiple adr properties with mixed postal code types - only string values should be processed

        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);

        // Add adr property with non-string postal code value (should be skipped)
        ArrayNode nonStringPostalCodeAdr = RdapJson.createArray();
        nonStringPostalCodeAdr.add("adr");
        nonStringPostalCodeAdr.add(RdapJson.createObject());
        nonStringPostalCodeAdr.add("text");
        ArrayNode nonStringPostalCodeValues = RdapJson.createArray();
        nonStringPostalCodeValues.add("");
        nonStringPostalCodeValues.add("");
        nonStringPostalCodeValues.add("");
        nonStringPostalCodeValues.add("");
        nonStringPostalCodeValues.add("");
        nonStringPostalCodeValues.add(999); // Non-string postal code
        nonStringPostalCodeValues.add("");
        nonStringPostalCodeAdr.add(nonStringPostalCodeValues);
        vcardArray.add(nonStringPostalCodeAdr);

        // Add adr property with empty string postal code (should trigger redaction validation)
        ArrayNode emptyStringPostalCodeAdr = RdapJson.createArray();
        emptyStringPostalCodeAdr.add("adr");
        emptyStringPostalCodeAdr.add(RdapJson.createObject());
        emptyStringPostalCodeAdr.add("text");
        ArrayNode emptyStringPostalCodeValues = RdapJson.createArray();
        emptyStringPostalCodeValues.add("");
        emptyStringPostalCodeValues.add("");
        emptyStringPostalCodeValues.add("");
        emptyStringPostalCodeValues.add("");
        emptyStringPostalCodeValues.add("");
        emptyStringPostalCodeValues.add(""); // Empty string postal code - should trigger validation
        emptyStringPostalCodeValues.add("");
        emptyStringPostalCodeAdr.add(emptyStringPostalCodeValues);
        vcardArray.add(emptyStringPostalCodeAdr);

        // Expected: Only the empty string postal code should trigger redaction validation
        // The non-string postal code should be ignored, redaction validation should proceed
        validate();
    }

    @Test
    public void testEmptyRedactedArray_ShouldTrigger63601() {
        // Test edge case where redacted array exists but is empty

        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, StringUtils.EMPTY); // Make postal code empty to trigger redaction validation

        // Clear the redacted array 
        jsonObject.set("redacted", RdapJson.createArray());

        // Expected: Should trigger -63601 because no "Registrant Postal Code" redaction found
        validate(-63601,
                "",  // Empty redacted array results in empty value
                "a redaction of type Registrant Postal Code is required.");
    }

    @Test
    public void testPostalCodeNotEmpty_ShouldNotTriggerRedactionValidations() {
        // Test that when postal code has a value, no redaction validations are triggered

        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "12345"); // Set postal code to non-empty value

        // Expected: Since postal code is not empty, no redaction validations should trigger
        // Test should pass without any validation errors
        validate();
    }

    @Test
    public void testNoAdrProperty_ShouldNotTriggerValidations() {
        // Test that when there's no adr property in vcard, no validations are triggered

        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);

        // Remove the adr property (it's at index 3)
        vcardArray.remove(3);

        // Expected: Since there's no adr property, no postal code validations should trigger
        // Test should pass without any validation errors
        validate();
    }

    @Test
    public void testMultiRoleRegistrant() throws java.io.IOException {
        // REGRESSION TEST: Verify multi-role entities are handled correctly after RCT-345 fix
        // Changed from @.roles[0]=='registrant' to @.roles contains 'registrant'

        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);

        // Test JSON has entity with roles: ["technical", "registrant"]
        // Now correctly found with 'contains' operator regardless of role position

        // Should pass validation with multi-role registrant entity
        validate(); // Should pass - registrant entity correctly found
    }

    @Test
    public void testPostalCodeNotEmptyAndRedactionExists_ShouldTrigger63605() {
        // Set postal code to a non-empty value
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "G1V 2M2"); // Non-empty postal code

        // Ensure redacted array contains a Registrant Postal Code redaction object
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");

        // Should trigger -63605
        validate(-63605,
                "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Postal Code\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}",
                "a redaction of type Registrant Postal Code was found but the postal code was not redacted.");
    }

    @Test
    public void testPostalCodeNotEmptyAndNoRedaction_ShouldNotTrigger63605() {
        // Set postal code to a non-empty value
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "G1V 2M2"); // Non-empty postal code

        // Remove all Registrant Postal Code redaction objects
        ArrayNode redactedArray = array(jsonObject, "redacted");
        for (int i = 0; i < redactedArray.size(); i++) {
            ObjectNode redactedObject = object(redactedArray, i);
            ObjectNode name = object(redactedObject, "name");
            if (name.has("type") && RdapJson.getString(name, "type").equals("Registrant Postal Code")) {
                name.put("type", "Other Redaction");
            }
        }

        // Should NOT trigger -63605 (no validation errors expected)
        validate();
    }

    @Test
    public void testRedactedObjectMissingNameProperty_ShouldNotFail() {
        // Add a redacted object with no 'name' property
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should not throw, should pass validation
        validate();
    }

    @Test
    public void testRedactedObjectMissingPostPathWithPathLang_ShouldNotFail() {
        // Redacted object with pathLang but missing postPath
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", "jsonpath");
        redactedObject.put("method", "emptyValue");
        redactedObject.remove("postPath");
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should not throw, should pass validation
        validate();
    }

    @Test
    public void testRedactedObjectMissingMethodProperty_ShouldNotFail() {
        // Redacted object with all properties except method
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", "jsonpath");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.remove("method");
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should not throw, should pass validation
        validate();
    }

    @Test
    public void testRedactedObjectIsNotJSONObject_ShouldNotFail() {
        // Add a redacted object that is a string
        array(jsonObject, "redacted").add("not-a-json-object");
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should not throw, should pass validation
        validate();
    }

    @Test
    public void testRedactedObjectMissingPathLangProperty_ShouldNotFail() {
        // Redacted object missing pathLang
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.remove("pathLang");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should not throw, should pass validation
        validate();
    }

    @Test
    public void testRedactedObjectMissingPostPathProperty_ShouldNotFail() {
        // Redacted object missing postPath
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", "jsonpath");
        redactedObject.remove("postPath");
        redactedObject.put("method", "emptyValue");
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should not throw, should pass validation
        validate();
    }

    @Test
    public void testRedactedObjectMissingMethodPropertyWithAllOtherValidations_ShouldNotFail() {
        // Redacted object missing method, all other validations pass
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", "jsonpath");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.remove("method");
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should not throw, should pass validation
        validate();
    }

    @Test
    public void testRedactedObjectWithNameDescriptionOnly_ShouldNotFail() {
        // Add a redacted object with only name.description
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("description", "Administrative Contact"));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should throw an error
        validate(-63601, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"description\":\"Administrative Contact\"}}", "a redaction of type Registrant Postal Code is required.");
    }

    @Test
    public void testPathLangIsJsonpath_ShouldCallValidatePostPath() {
        // pathLang is exactly "jsonpath"
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", "jsonpath");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (postPath is valid and non-empty)
        validate();
    }

    @Test
    public void testPathLangIsJsonpathWithSpaces_ShouldCallValidatePostPath() {
        // pathLang is " JSONPATH " (case-insensitive, with spaces)
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", " JSONPATH ");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (postPath is valid and non-empty)
        validate();
    }

    @Test
    public void testPathLangIsOtherString_ShouldReturnTrue() {
        // pathLang is a string but not "jsonpath"
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", "other");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsInteger_ShouldReturnTrue() {
        // pathLang is an integer
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", 123);
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsBoolean_ShouldReturnTrue() {
        // pathLang is a boolean
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.put("pathLang", true);
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsJSONArray_ShouldReturnTrue() {
        // pathLang is a ArrayNode
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.set("pathLang", RdapJson.createArray());
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsJSONObject_ShouldReturnTrue() {
        // pathLang is a ObjectNode
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.set("pathLang", RdapJson.createObject());
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsNull_ShouldReturnTrue() {
        // pathLang is null
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.putNull("pathLang");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangMissing_ShouldCallValidatePostPathInCatch() {
        // pathLang property is missing, should trigger catch block and call validatePostPathBasedOnPathLang
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant Postal Code");
        redactedObject.remove("pathLang");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][5]");
        redactedObject.put("method", "emptyValue");
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation (postPath is valid and non-empty)
        validate();
    }

    @Test
    public void testRedactedNameTypeMatches_ShouldExtractRedactedPostalCode() {
        // Add a redacted object with name.type matching "Registrant Postal Code"
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant Postal Code"));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation, redactedPostalCode is found
        validate();
    }

    @Test
    public void testRedactedNameTypeMatchesWithSpacesAndCase_ShouldExtractRedactedPostalCode() {
        // Add a redacted object with name.type matching "  registrant postal code  " (spaces, case-insensitive)
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "  registrant postal code  "));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should pass validation, redactedPostalCode is found
        validate();
    }

    @Test
    public void testRedactedNameTypeDoesNotMatch_ShouldNotExtractRedactedPostalCode() {
        // Add a redacted object with name.type not matching
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Other Redaction"));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should trigger -63601 (no Registrant Postal Code redaction found)
        validate(-63601, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Other Redaction\"}}", "a redaction of type Registrant Postal Code is required.");
    }

    @Test
    public void testRedactedNameTypeIsNonString_ShouldNotExtractRedactedPostalCode() {
        // Add a redacted object with name.type as integer
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", 123));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should trigger -63601 (no Registrant Postal Code redaction found)
        validate(-63601, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":123}}", "a redaction of type Registrant Postal Code is required.");
    }

    @Test
    public void testRedactedNameTypeMissing_ShouldCatchExceptionAndContinue() {
        // Add a redacted object with name missing type property
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject()); // no type property
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // Postal code is empty to trigger redaction validation
        ArrayNode postalCodeValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        postalCodeValue.set(5, "");
        // Should trigger -63601 (no Registrant Postal Code redaction found)
        validate(-63601, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{}}", "a redaction of type Registrant Postal Code is required.");
    }
}
