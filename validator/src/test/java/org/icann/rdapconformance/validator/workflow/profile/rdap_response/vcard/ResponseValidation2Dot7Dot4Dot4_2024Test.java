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
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.IOException;

public class ResponseValidation2Dot7Dot4Dot4_2024Test extends ProfileJsonValidationTestBase {

    static final String cityPointer =
            "#/entities/0/vcardArray/1/3:[\"adr\",{},\"text\",[\"\",\"Suite 1236\",\"4321 Rue Somewhere\",3,\"QC\",\"G1V 2M2\",\"Canada\"]]";
    static final String namePointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"test\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String pathLangBadPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant City\"},\"postPath\":\"$test\",\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String postPathNotExistingPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant City\"},\"postPath\":\"$.status[*]\",\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String methodPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"test2\",\"name\":{\"type\":\"Registrant City\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";

    public ResponseValidation2Dot7Dot4Dot4_2024Test() {
        super("/validators/profile/response_validations/vcard/valid_address_city.json",
                "rdapResponseProfile_2_7_4_4_Validation");
    }

    @BeforeEach
    public void setUp() throws IOException {
        super.setUp();
    }

    public ProfileValidation getProfileValidation() {
        return new ResponseValidation2Dot7Dot4Dot4_2024(queryContext);
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot4_2024_No_Registrant() {
        ArrayNode roles = array(jsonObject, "entities", 0, "roles");
        roles.set(0, "registrar");
        validate();
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot4_2024_63500() {
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);

        cityValue.set(3, 3);
        validate(-63500, cityPointer, "The city value of the adr property is required on the vcard for the registrant.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot4_2024_63501() {
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);

        cityValue.set(3, StringUtils.EMPTY);
        object(redactedObject, "name").put("type", "test");
        validate(-63501, namePointer, "a redaction of type Registrant City is required.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot4_2024_63502_By_PathLang_NotValid() {
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant City");

        cityValue.set(3, StringUtils.EMPTY);
        redactedObject.put("postPath", "$test");
        validate(-63502, pathLangBadPointer, "jsonpath is invalid for Registrant City.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot4_2024_63503_By_MissingPathLang_Bad_PrePath() {
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant City");

        cityValue.set(3, StringUtils.EMPTY);
        redactedObject.remove("pathLang");
        redactedObject.put("postPath", "$.status[*]");
        validate(-63503, postPathNotExistingPointer, "jsonpath must evaluate to non-empty set for redaction by empty value of Registrant City.");
    }

    @Test
    public void ResponseValidation2Dot7Dot4Dot4_2024_63504_By_Method() {
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant City");

        cityValue.set(3, StringUtils.EMPTY);
        redactedObject.put("method", "test2");
        validate(-63504, methodPointer, "Registrant City redaction method must be emptyValue.");
    }

    @Test
    public void testRealWorldData_IcannOrgResponse_ShouldNotTriggerFalsePositive63501() throws Exception {
        // This test uses real-world RDAP data from icann.org to prevent regression
        // The issue was that mixed redacted objects (some with name.type, some with name.description)
        // caused exceptions that incorrectly triggered -63501 validation failures
        
        // Load real-world data from icann.org RDAP response
        String realWorldContent = getResource("/validators/profile/response_validations/vcard/icann_org_city_real_world.json");
        jsonObject = RdapJson.parseObject(realWorldContent);
        
        // The real data has:
        // 1. registrant entity with empty city at adr[3][3]: ""
        // 2. redacted array with mixed objects:
        //    - Objects with name.type (e.g., "Registrant City", "Registry Domain ID") 
        //    - Objects with name.description (e.g., "Administrative Contact", "Technical Contact")
        // 3. Proper "Registrant City" redaction object exists at redacted[6]
        
        // Before the fix: Exception thrown when processing objects with name.description
        // caused immediate -63501 failure, preventing discovery of valid "Registrant City" redaction
        
        // After the fix: Code skips objects that cause exceptions and finds the valid redaction
        // This should pass without any validation errors
        validate();
    }

    @Test
    public void testMultipleCityProperties_OneEmptyOneWithValue_ShouldTriggerRedactionValidation() {
        // This test demonstrates the CORRECT behavior:
        // When there are multiple adr properties and ANY city is empty, 
        // redaction validations (-63501 to -63504) SHOULD be triggered to ensure
        // the empty city is properly redacted according to the specification.
        
        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);
        
        // Add a SECOND adr property with EMPTY city
        ArrayNode emptyCityAdr = RdapJson.createArray();
        emptyCityAdr.add("adr");           // [0] = property name
        emptyCityAdr.add(RdapJson.createObject()); // [1] = parameters
        emptyCityAdr.add("text");          // [2] = type
        ArrayNode emptyCityValue = RdapJson.createArray();
        emptyCityValue.add("");  // [0] = post-office-box
        emptyCityValue.add("");  // [1] = extended-address  
        emptyCityValue.add("");  // [2] = street-address
        emptyCityValue.add("");  // [3] = locality/city (EMPTY)
        emptyCityValue.add("");  // [4] = region
        emptyCityValue.add("");  // [5] = postal-code
        emptyCityValue.add("");  // [6] = country-name
        emptyCityAdr.add(emptyCityValue); // [3] = address array
        
        // Insert the empty city adr property into the vcard array
        vcardArray.add(emptyCityAdr);
        
        // The original adr property at index 3 still has city "Quebec"
        // So we now have:
        // - adr[3][3][3] = "Quebec" (has value)
        // - adr[8][3][3] = "" (empty - our newly added one)
        
        // According to the specification: "If the city value of the adr property above is present but empty, 
        // the following tests apply" - this means if ANY city is empty, trigger redaction validations.
        // The code should find the empty city and verify that proper redaction is configured.
        
        // Expected: Redaction validations should trigger and pass because the test data 
        // has proper "Registrant City" redaction configured in the redacted array
        validate(); // This should pass - redaction validations trigger and find proper configuration
    }

    @Test
    public void testCityWithNonStringValue_ShouldTrigger63500() {
        // Test the logic at line 54: if(vcardAddressValuesArray.get(3) instanceof String city)
        // When city at index 3 is not a String, it should trigger -63500 validation error
        
        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);
        ArrayNode adrProperty = array(vcardArray, 3); // Get the existing adr property
        ArrayNode adrValues = array(adrProperty, 3);  // Get the address values array
        
        // Change the city from string to a number (non-string)
        adrValues.set(3, 12345); // Now adr[3][3] is an integer, not a string
        
        // Expected: Since city is not a string, it should trigger -63500 error
        // The value will show the modified city (12345 instead of original value)
        String expectedPointer = "#/entities/0/vcardArray/1/3:[\"adr\",{},\"text\",[\"\",\"Suite 1236\",\"4321 Rue Somewhere\",12345,\"QC\",\"G1V 2M2\",\"Canada\"]]";
        validate(-63500, expectedPointer, "The city value of the adr property is required on the vcard for the registrant.");
    }

    @Test 
    public void testMixedCityTypes_OnlyStringValuesProcessed() {
        // Test multiple adr properties with mixed city types - only string values should be processed
        
        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);
        
        // First, modify the EXISTING adr property (at index 3) to have a non-string city
        // This ensures the non-string city is processed first in the validation loop
        ArrayNode existingAdrProperty = array(vcardArray, 3); // Get existing adr property
        ArrayNode existingAdrValues = array(existingAdrProperty, 3); // Get address values array
        existingAdrValues.set(3, 999); // Change city from "Quebec" to integer 999
        
        // Add adr property with empty string city (should be reached after -63500 triggers)
        ArrayNode emptyStringCityAdr = RdapJson.createArray();
        emptyStringCityAdr.add("adr");
        emptyStringCityAdr.add(RdapJson.createObject());
        emptyStringCityAdr.add("text");
        ArrayNode emptyStringCityValues = RdapJson.createArray();
        emptyStringCityValues.add("");
        emptyStringCityValues.add("");
        emptyStringCityValues.add("");
        emptyStringCityValues.add(""); // Empty string city 
        emptyStringCityValues.add("");
        emptyStringCityValues.add("");
        emptyStringCityValues.add("");
        emptyStringCityAdr.add(emptyStringCityValues);
        vcardArray.add(emptyStringCityAdr);
        
        // Expected: The non-string city should trigger -63500 error first
        // Since validation stops at first error, we expect -63500 for the non-string city
        // The value will contain both adr properties that were found by the JSONPath query
        String expectedValue = "#/entities/0/vcardArray/1/3:[\"adr\",{},\"text\",[\"\",\"Suite 1236\",\"4321 Rue Somewhere\",999,\"QC\",\"G1V 2M2\",\"Canada\"]], #/entities/0/vcardArray/1/7:[\"adr\",{},\"text\",[\"\",\"\",\"\",\"\",\"\",\"\",\"\"]]";
        validate(-63500, expectedValue, "The city value of the adr property is required on the vcard for the registrant.");
    }

    @Test
    public void testEmptyRedactedArray_ShouldTrigger63501() {
        // Test edge case where redacted array exists but is empty
        
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, StringUtils.EMPTY); // Make city empty to trigger redaction validation
        
        // Clear the redacted array 
        jsonObject.set("redacted", RdapJson.createArray());
        
        // Expected: Should trigger -63501 because no "Registrant City" redaction found
        validate(-63501, 
            "",  // Empty redacted array results in empty value
            "a redaction of type Registrant City is required.");
    }

    @Test
    public void testCityNotEmpty_ShouldNotTriggerRedactionValidations() {
        // Test that when city has a value, no redaction validations are triggered
        
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "Los Angeles"); // Set city to non-empty value
        
        // Expected: Since city is not empty, no redaction validations should trigger
        // Test should pass without any validation errors
        validate();
    }

    @Test
    public void testNoAdrProperty_ShouldNotTriggerValidations() {
        // Test that when there's no adr property in vcard, no validations are triggered
        
        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);
        
        // Remove the adr property (it's at index 3)
        vcardArray.remove(3);
        
        // Expected: Since there's no adr property, no city validations should trigger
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
    public void testRedactedNameTypeMatches_ShouldExtractRedactedCity() {
        // Add a redacted object with name.type matching "Registrant City"
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // City is empty to trigger redaction validation
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation, redactedCity is found
        validate();
    }

    @Test
    public void testRedactedNameTypeMatchesWithSpacesAndCase_ShouldExtractRedactedCity() {
        // Add a redacted object with name.type matching "  registrant city  " (spaces, case-insensitive)
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "  registrant city  "));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // City is empty to trigger redaction validation
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation, redactedCity is found
        validate();
    }

    @Test
    public void testRedactedNameTypeDoesNotMatch_ShouldNotExtractRedactedCity() {
        // Add a redacted object with name.type not matching
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Other Redaction"));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // City is empty to trigger redaction validation
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should trigger -63501 (no Registrant City redaction found)
        validate(-63501, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Other Redaction\"}}", "a redaction of type Registrant City is required.");
    }

    @Test
    public void testRedactedNameTypeIsNonString_ShouldNotExtractRedactedCity() {
        // Add a redacted object with name.type as integer
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", 123));
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // City is empty to trigger redaction validation
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should trigger -63501 (no Registrant City redaction found)
        validate(-63501, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":123}}", "a redaction of type Registrant City is required.");
    }

    @Test
    public void testRedactedNameTypeMissing_ShouldCatchExceptionAndContinue() {
        // Add a redacted object with name missing type property
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject()); // no type property
        redactedObject.set("reason", RdapJson.createObject().put("description", "Server policy"));
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        // City is empty to trigger redaction validation
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should trigger -63501 (no Registrant City redaction found)
        validate(-63501, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Tech Phone\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{}}", "a redaction of type Registrant City is required.");
    }

    @Test
    public void testRedactedArrayForNotEmptyCityValue_ShouldTrigger63505() {
        // City is not empty and redacted object exists
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "New York"); // Non-empty city
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);
        object(redactedObject, "name").put("type", "Registrant City");
        // Should trigger -63505
        validate(-63505, "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant City\"},\"prePath\":\"$.entities[?(@.roles[0]=='technical')].vcardArray[1][?(@[1].type=='voice')]\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}", "a redaction of type Registrant City was found but the city was not redacted.");
    }

    @Test
    public void testMalformedVcardAddressArray_ShouldCatchExceptionAndReturnTrue() {
        // Simulate a malformed vcard address array (missing index 3)
        ArrayNode vcardArray = array(jsonObject, "entities", 0, "vcardArray", 1);
        ArrayNode adrProperty = array(vcardArray, 3);
        // Remove index 3 from adrProperty to cause get(3) to throw an exception
        adrProperty.remove(3);
        // Should not throw, should log and return true (no validation error)
        validate();
    }

    @Test
    public void testPathLangIsJsonpath_ShouldCallValidatePostPath() {
        // pathLang is exactly "jsonpath"
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.put("pathLang", "jsonpath");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (postPath is valid and non-empty)
        validate();
    }

    @Test
    public void testPathLangIsJsonpathWithSpaces_ShouldCallValidatePostPath() {
        // pathLang is " JSONPATH " (case-insensitive, with spaces)
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.put("pathLang", " JSONPATH ");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (postPath is valid and non-empty)
        validate();
    }

    @Test
    public void testPathLangIsOtherString_ShouldReturnTrue() {
        // pathLang is a string but not "jsonpath"
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.put("pathLang", "other");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsInteger_ShouldReturnTrue() {
        // pathLang is an integer
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.put("pathLang", 123);
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsBoolean_ShouldReturnTrue() {
        // pathLang is a boolean
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.put("pathLang", true);
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsJSONArray_ShouldReturnTrue() {
        // pathLang is a ArrayNode
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.set("pathLang", RdapJson.createArray());
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsJSONObject_ShouldReturnTrue() {
        // pathLang is a ObjectNode
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.set("pathLang", RdapJson.createObject());
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangIsNull_ShouldReturnTrue() {
        // pathLang is null
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        redactedObject.putNull("pathLang");
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (returns true, does not call validatePostPathBasedOnPathLang)
        validate();
    }

    @Test
    public void testPathLangMissing_ShouldCallValidatePostPathInCatch() {
        // pathLang property is missing, should trigger catch block and call validatePostPathBasedOnPathLang
        ObjectNode redactedObject = RdapJson.createObject();
        redactedObject.set("name", RdapJson.createObject().put("type", "Registrant City"));
        // Do not set pathLang property
        redactedObject.put("postPath", "$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][3]");
        redactedObject.put("method", "emptyValue");
        array(jsonObject, "redacted").add(redactedObject);
        ArrayNode cityValue = array(jsonObject, "entities", 0, "vcardArray", 1, 3, 3);
        cityValue.set(3, "");
        // Should pass validation (postPath is valid and non-empty)
        validate();
    }


}
