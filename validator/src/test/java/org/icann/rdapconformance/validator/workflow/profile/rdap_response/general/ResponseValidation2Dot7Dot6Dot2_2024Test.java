package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.array;
import static org.icann.rdapconformance.validator.util.TestJson.object;

import static org.assertj.core.api.Assertions.assertThat;
import static org.icann.rdapconformance.validator.schemavalidator.SchemaValidatorTest.getResource;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

public class ResponseValidation2Dot7Dot6Dot2_2024Test extends ProfileJsonValidationTestBase {

    static final String telPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"test\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String pathLangPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"test\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Phone\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"test\"}";
    static final String pathLangObjectPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Phone\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":{}}";
    static final String pathLangMissingPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Phone\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"prePath\":\"$test\"}";
    static final String prePathExistingPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Tech Phone\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"prePath\":\"$.redacted[*]\"}";
    static final String methodPointer =
            "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"test\",\"name\":{\"type\":\"Tech Phone\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}";
    static final String telPointer1 = "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"name\":{\"type\":\"Tech Phone\"}}";
    static final String telPointer2 = "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"name\":{\"type\":\"Other\"}}, #/redacted/4:{\"name\":{\"type\":\"Tech Phone\"}}";
    static final String telPointer3 = "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"extra\":\"value\",\"name\":{\"type\":\"Tech Phone\"}}";
    static final String telPointer4 = "#/redacted/0:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Name\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='fn')][3]\",\"pathLang\":\"jsonpath\"}, #/redacted/1:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"removal\",\"name\":{\"type\":\"Registrant Organization\"},\"pathLang\":\"jsonpath\",\"prePath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='org')]\"}, #/redacted/2:{\"reason\":{\"description\":\"Server policy\"},\"method\":\"emptyValue\",\"name\":{\"type\":\"Registrant Street\"},\"postPath\":\"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\"pathLang\":\"jsonpath\"}, #/redacted/3:{\"name\":{\"type\":\"TECH PHONE\"}}, #/redacted/4:{\"name\":{\"type\":\"tech phone\"}}";


    public ResponseValidation2Dot7Dot6Dot2_2024Test() {
        super("/validators/profile/response_validations/vcard/valid.json",
                "rdapResponseProfile_2_7_6_2_Validation");
    }

    @BeforeEach
    public void setUp() throws IOException {
        super.setUp();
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
        return new ResponseValidation2Dot7Dot6Dot2_2024(generalContext);

    }

    @Test
    public void ResponseValidation2Dot7Dot6Dot2_2024_No_Technical() {
        ArrayNode roles = array(jsonObject, "entities", 1, "roles");
        roles.set(0, "registrar");
        validate();
    }

    // TESTS FOR -65100 FALSE POSITIVE BUG FIX (voice array type parameters)
    // These tests verify the fix for the bug where technical entities with valid 
    // voice tel properties using array type parameters (e.g., ["voice", "work"]) 
    // were incorrectly triggering -65100 errors
    
    @Test
    public void testTechnicalVoiceWithArrayType_ShouldNotTrigger65100() {
        // This test demonstrates the bug fix working correctly:
        // Technical entity HAS a valid voice tel property with type ["voice", "work"]
        // This should NOT trigger -65100 (which requires Tech Phone redaction when voice is missing)
        // Before the fix, the JSONPath couldn't detect array type parameters
        
        String jsonResponse;
        try {
            jsonResponse = getResource("/validators/profile/rdap_response/technical/technical_voice_array_type.json");
        } catch (IOException e) {
            throw new RuntimeException("Failed to load test JSON", e);
        }
        jsonObject = RdapJson.parseObject(jsonResponse);
        
        ProfileValidation validation = getProfileValidation();
        boolean isValid = validation.validate();
        
        // The validation should pass (return true) because voice tel IS present
        assertThat(isValid).as("Validation should pass because technical entity HAS voice tel property").isTrue();
    }

    @Test 
    public void testTechnicalVoiceWithArrayType_WithoutHandle() {
        // Test the original bug scenario - handle validation is separate 
        String jsonResponse;
        try {
            jsonResponse = getResource("/validators/profile/rdap_response/technical/technical_voice_array_type.json");
        } catch (IOException e) {
            throw new RuntimeException("Failed to load test JSON", e);
        }
        jsonObject = RdapJson.parseObject(jsonResponse);
        
        // Remove handle to test missing handle scenario  
        removeKey("$.['entities'][0]['handle']");
        
        validate();
    }

    // These tests target specific code paths and edge cases to improve code coverage
    // They cover error handling, malformed data, and various input combinations
    @Test
    public void testTechnicalEntity_WithVoiceTypeAsArray_MultipleValues() {
        // Test case where type is an array with multiple values including "voice"
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(jsonObject, "redacted").remove(0);
        array(technicalEntity, "roles").set(0, "technical");
        
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        // Set type as array with multiple values
        params.set("type", RdapJson.createArray().add("voice").add("work").add("home"));
        
        validate();
    }

    @Test
    public void testTechnicalEntity_WithVoiceTypeAsArray_NoVoice() {
        // Test case where type is an array but doesn't contain "voice"
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        // Set type as array without "voice"
        params.set("type", RdapJson.createArray().add("work").add("home"));
        
        // Remove existing redacted array to trigger -65100
        jsonObject.remove("redacted");
        
        // This should require Tech Phone redaction
        validate(-65100, "", "a redaction of type Tech Phone is required.");
    }
    
    @Test 
    public void testTechnicalEntity_WithMalformedVcardProperty() {
        // Test case with malformed vcard property to trigger catch block in hasTechnicalVoiceTelProperty
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        ArrayNode vcardProps = array(technicalEntity, "vcardArray", 1);
        
        // Add malformed property - not an array but an object
        vcardProps.add(RdapJson.createObject().put("invalid", "structure"));
        
        // Remove original tel with voice to trigger redaction requirement
        vcardProps.remove(4);
        
        // Remove existing redacted array to trigger -65100
        jsonObject.remove("redacted");
        
        validate(-65100, "", "a redaction of type Tech Phone is required.");
    }
    
    @Test
    public void testTechnicalEntity_WithNonStringInTypeArray() {
        // Test case where type array contains non-string elements (exception handling)
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(jsonObject, "redacted").remove(0);
        array(technicalEntity, "roles").set(0, "technical");
        
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        
        // Set type as array with mixed types including non-strings
        ArrayNode typeArray = RdapJson.createArray();
        typeArray.add(123); // number
        typeArray.add(RdapJson.createObject()); // object
        typeArray.add("voice"); // string at the end
        params.set("type", typeArray);
        
        validate();
    }
    
    @Test
    public void testTechnicalEntity_WithEmptyTypeArray() {
        // Test case where type is an empty array
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        
        // Set type as empty array
        params.set("type", RdapJson.createArray());
        
        // Remove existing redacted array to trigger -65100
        jsonObject.remove("redacted");
        
        validate(-65100, "", "a redaction of type Tech Phone is required.");
    }
    
    @Test
    public void testTechnicalEntity_WithNullVcardArray() {
        // Test case where vcardArray is missing
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        // Remove vcardArray entirely
        technicalEntity.remove("vcardArray");
        
        // Remove existing redacted array to trigger -65100
        jsonObject.remove("redacted");
        
        validate(-65100, "", "a redaction of type Tech Phone is required.");
    }
    
    @Test
    public void testTechnicalEntity_WithShortVcardArray() {
        // Test case where vcardArray doesn't have enough elements
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        // Replace with vcardArray that only has the "vcard" string
        technicalEntity.set("vcardArray", RdapJson.createArray().add("vcard"));
        
        // Remove existing redacted array to trigger -65100
        jsonObject.remove("redacted");
        
        validate(-65100, "", "a redaction of type Tech Phone is required.");
    }
    
    @Test
    public void testTechnicalEntity_WithInvalidTelProperty() {
        // Test case with tel property that isn't properly formed
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        ArrayNode vcardProps = array(technicalEntity, "vcardArray", 1);
        
        // Replace tel property with one that has too few elements
        vcardProps.set(4, RdapJson.createArray().add("tel"));
        
        // Remove existing redacted array to trigger -65100
        jsonObject.remove("redacted");
        
        validate(-65100, "", "a redaction of type Tech Phone is required.");
    }
    
    @Test
    public void testTechnicalEntity_WithTypeAsUnexpectedObject() {
        // Test case where type is neither string nor array (covers else branch in hasVoiceType)
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        
        // Set type as a number or boolean (unexpected type)
        params.put("type", 42);
        
        // Remove existing redacted array to trigger -65100
        jsonObject.remove("redacted");
        
        validate(-65100, "", "a redaction of type Tech Phone is required.");
    }
    
    @Test
    public void testRedactedArray_WithMalformedNameObject() {
        // Test redacted array exception handling with various malformed entries
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        
        // Remove tel voice
        ArrayNode vcardProps = array(technicalEntity, "vcardArray", 1);
        vcardProps.remove(4);
        
        // Add redacted array with various malformed entries to trigger exception handling
        ArrayNode redactedArray = RdapJson.createArray();
        
        // Add entry without name property at all
        redactedArray.add(RdapJson.createObject().put("method", "removal"));
        
        // Add entry with name as string instead of object
        redactedArray.add(RdapJson.createObject().put("name", "invalid"));
        
        // Add entry with name object but no type
        redactedArray.add(RdapJson.createObject().set("name", RdapJson.createObject().put("description", "something")));
        
        // Add entry with name.type as non-string
        redactedArray.add(RdapJson.createObject().set("name", RdapJson.createObject().put("type", 123)));
        
        jsonObject.set("redacted", redactedArray);
        
        validate(-65100, "#/redacted/0:{\"method\":\"removal\"}, #/redacted/1:{\"name\":\"invalid\"}, #/redacted/2:{\"name\":{\"description\":\"something\"}}, #/redacted/3:{\"name\":{\"type\":123}}", "a redaction of type Tech Phone is required.");
    }

    @Test
    public void ResponseValidation2Dot7Dot6Dot2_2024_65100() {
        ObjectNode telVoiceObject = object(jsonObject, "entities", 1, "vcardArray", 1, 4, 1);
        ObjectNode redactedObject = object(jsonObject, "redacted", 0);

        telVoiceObject.remove("type");
        object(redactedObject, "name").put("type", "test");
        validate(-65100, telPointer, "a redaction of type Tech Phone is required.");
    }

    @Test
    public void ResponseValidation2Dot7Dot6Dot2_2024_65101() {
        String redactedTechPhone = "{\n" +
                "  \"reason\" : {\n" +
                "    \"description\" : \"Server policy\"\n" +
                "  },\n" +
                "  \"method\" : \"emptyValue\",\n" +
                "  \"name\" : {\n" +
                "    \"type\" : \"Tech Phone\"\n" +
                "  },\n" +
                "  \"postPath\" : \"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\n" +
                "  \"pathLang\" : \"jsonpath\"\n" +
                "}";
        ObjectNode telVoiceObject = object(jsonObject, "entities", 1, "vcardArray", 1, 4, 1);
        array(jsonObject, "redacted").add(RdapJson.parseObject(redactedTechPhone));
        object(jsonObject, "redacted", 0, "name").put("type", "test");
        ObjectNode redactedObject = object(jsonObject, "redacted", 3);

        telVoiceObject.remove("type");
        redactedObject.put("pathLang", "test");
        validate(-65101, pathLangPointer, "jsonpath is invalid for Tech Phone.");
    }

    @Test
    public void ResponseValidation2Dot7Dot6Dot2_2024_65101_By_PathLangObject() {
        String redactedTechPhone = "{\n" +
                "  \"reason\" : {\n" +
                "    \"description\" : \"Server policy\"\n" +
                "  },\n" +
                "  \"method\" : \"emptyValue\",\n" +
                "  \"name\" : {\n" +
                "    \"type\" : \"Tech Phone\"\n" +
                "  },\n" +
                "  \"postPath\" : \"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\n" +
                "  \"pathLang\" : \"jsonpath\"\n" +
                "}";
        ObjectNode telVoiceObject = object(jsonObject, "entities", 1, "vcardArray", 1, 4, 1);
        array(jsonObject, "redacted").add(RdapJson.parseObject(redactedTechPhone));
        ObjectNode redactedObject = object(jsonObject, "redacted", 3);

        telVoiceObject.remove("type");
        redactedObject.set("pathLang", RdapJson.createObject());
        validate(-65101, pathLangObjectPointer, "jsonpath is invalid for Tech Phone.");
    }

    @Test
    public void ResponseValidation2Dot7Dot6Dot2_2024_65101_By_MissingPathLang_Bad_PrePath() {
        String redactedTechPhone = "{\n" +
                "  \"reason\" : {\n" +
                "    \"description\" : \"Server policy\"\n" +
                "  },\n" +
                "  \"method\" : \"emptyValue\",\n" +
                "  \"name\" : {\n" +
                "    \"type\" : \"Tech Phone\"\n" +
                "  },\n" +
                "  \"postPath\" : \"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\n" +
                "  \"pathLang\" : \"jsonpath\"\n" +
                "}";
        ObjectNode telVoiceObject = object(jsonObject, "entities", 1, "vcardArray", 1, 4, 1);
        array(jsonObject, "redacted").add(RdapJson.parseObject(redactedTechPhone));
        ObjectNode redactedObject = object(jsonObject, "redacted", 3);

        telVoiceObject.remove("type");
        redactedObject.remove("pathLang");
        redactedObject.put("prePath", "$test");
        validate(-65101, pathLangMissingPointer, "jsonpath is invalid for Tech Phone.");
    }

    @Test
    public void ResponseValidation2Dot7Dot6Dot2_2024_65102_By_MissingPathLang_Bad_PrePath() {
        String redactedTechPhone = "{\n" +
                "  \"reason\" : {\n" +
                "    \"description\" : \"Server policy\"\n" +
                "  },\n" +
                "  \"method\" : \"emptyValue\",\n" +
                "  \"name\" : {\n" +
                "    \"type\" : \"Tech Phone\"\n" +
                "  },\n" +
                "  \"postPath\" : \"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\n" +
                "  \"pathLang\" : \"jsonpath\"\n" +
                "}";
        ObjectNode telVoiceObject = object(jsonObject, "entities", 1, "vcardArray", 1, 4, 1);
        array(jsonObject, "redacted").add(RdapJson.parseObject(redactedTechPhone));
        ObjectNode redactedObject = object(jsonObject, "redacted", 3);

        telVoiceObject.remove("type");
        redactedObject.remove("pathLang");
        redactedObject.put("prePath", "$.redacted[*]");
        validate(-65102, prePathExistingPointer, "jsonpath must evaluate to a zero set for redaction by removal of Tech Phone.");
    }

    @Test
    public void ResponseValidation2Dot7Dot6Dot2_2024_65103_By_Method() {
        String redactedTechPhone = "{\n" +
                "  \"reason\" : {\n" +
                "    \"description\" : \"Server policy\"\n" +
                "  },\n" +
                "  \"method\" : \"emptyValue\",\n" +
                "  \"name\" : {\n" +
                "    \"type\" : \"Tech Phone\"\n" +
                "  },\n" +
                "  \"postPath\" : \"$.entities[?(@.roles[0]=='registrant')].vcardArray[1][?(@[0]=='adr')][3][:3]\",\n" +
                "  \"pathLang\" : \"jsonpath\"\n" +
                "}";
        ObjectNode telVoiceObject = object(jsonObject, "entities", 1, "vcardArray", 1, 4, 1);
        array(jsonObject, "redacted").add(RdapJson.parseObject(redactedTechPhone));
        ObjectNode redactedObject = object(jsonObject, "redacted", 3);

        telVoiceObject.remove("type");
        redactedObject.put("method", "test");
        validate(-65103, methodPointer, "Tech Phone redaction method must be removal if present");
    }

    @Test
    public void testMalformedRedactedArray() throws java.io.IOException {
        // Load malformed JSON that has malformed redacted object at index 0 
        // but valid "Tech Phone" redaction at index 1
        String malformedContent = getResource("/validators/profile/response_validations/vcard/malformed_redacted_test.json");
        jsonObject = RdapJson.parseObject(malformedContent);
        
        // This should pass validation because "Tech Phone" redaction exists at index 1,
        // even though index 0 has malformed "name": null  
        validate(); // Should NOT generate -65100 error
    }

    @Test
    public void testMultiRoleTechnical() throws java.io.IOException {
        // REGRESSION TEST: Verify multi-role entities are handled correctly after RCT-345 fix
        // Changed from @.roles[0]=='technical' to @.roles contains 'technical'

        String multiRoleContent = getResource("/validators/profile/response_validations/vcard/valid_org_multi_role.json");
        jsonObject = RdapJson.parseObject(multiRoleContent);
        array(jsonObject, "redacted").remove(2);

        // Test JSON has entity with roles: ["technical", "registrant"]
        // Now correctly found with 'contains' operator regardless of role position
        // Should pass validation with multi-role technical entity
        validate(); // Should pass - technical entity correctly found
    }

    @Test
    public void testTechnicalVoiceTel_NoRedactedTechPhone_ShouldPass() {
        // Technical entity with voice tel, no redacted Tech Phone
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        // Ensure tel property with type "voice" exists
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        params.put("type", "voice");
        // Remove any redacted Tech Phone
        ArrayNode redacted = RdapJson.optArray(jsonObject, "redacted");
        if (redacted != null) {
            for (int i = redacted.size() - 1; i >= 0; i--) {
                ObjectNode obj = object(redacted, i);
                if (obj.has("name") && RdapJson.optString(object(obj, "name"), "type").equalsIgnoreCase("Tech Phone")) {
                    redacted.remove(i);
                }
            }
        }
        validate(); // Should pass, no error
    }

    @Test
    public void testTechnicalVoiceTel_WithRedactedTechPhone_ShouldFail65104() {
        // Technical entity with voice tel, redacted Tech Phone present
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        params.put("type", "voice");
        // Add a redacted Tech Phone
        ArrayNode redacted = RdapJson.optArray(jsonObject, "redacted");
        if (redacted == null) {
            redacted = RdapJson.createArray();
            jsonObject.set("redacted", redacted);
        }
        ObjectNode techPhoneRedaction = RdapJson.createObject();
        techPhoneRedaction.set("name", RdapJson.createObject().put("type", "Tech Phone"));
        redacted.add(techPhoneRedaction);
        validate(-65104, telPointer1, "a redaction of type Tech Phone was found but tech phone was not redacted.");
    }

    @Test
    public void testTechnicalVoiceTel_MultipleRedactedEntries_OneTechPhone_ShouldFail65104() {
        // Technical entity with voice tel, multiple redacted entries, one is Tech Phone
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        params.put("type", "voice");
        ArrayNode redacted = RdapJson.optArray(jsonObject, "redacted");
        if (redacted == null) {
            redacted = RdapJson.createArray();
            jsonObject.set("redacted", redacted);
        }
        // Add unrelated redacted
        redacted.add(RdapJson.createObject().set("name", RdapJson.createObject().put("type", "Other")));
        // Add valid Tech Phone redacted
        redacted.add(RdapJson.createObject().set("name", RdapJson.createObject().put("type", "Tech Phone")));
        validate(-65104, telPointer2, "a redaction of type Tech Phone was found but tech phone was not redacted.");
    }

    @Test
    public void testTechnicalVoiceTel_RedactedTechPhoneWithExtraFields_ShouldFail65104() {
        // Technical entity with voice tel, redacted Tech Phone with extra/malformed fields
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        params.put("type", "voice");
        ArrayNode redacted = RdapJson.optArray(jsonObject, "redacted");
        if (redacted == null) {
            redacted = RdapJson.createArray();
            jsonObject.set("redacted", redacted);
        }
        ObjectNode techPhoneRedaction = RdapJson.createObject();
        techPhoneRedaction.set("name", RdapJson.createObject().put("type", "Tech Phone"));
        techPhoneRedaction.put("extra", "value"); // extra field
        redacted.add(techPhoneRedaction);
        validate(-65104, telPointer3, "a redaction of type Tech Phone was found but tech phone was not redacted.");
    }

    @Test
    public void testTechnicalVoiceTel_RedactedTechPhoneTypeCaseInsensitive_ShouldFail65104() {
        // Technical entity with voice tel, redacted Tech Phone with type case variations
        ObjectNode technicalEntity = object(jsonObject, "entities", 1);
        array(technicalEntity, "roles").set(0, "technical");
        ArrayNode telProperty = array(technicalEntity, "vcardArray", 1, 4);
        ObjectNode params = object(telProperty, 1);
        params.put("type", "voice");
        ArrayNode redacted = RdapJson.optArray(jsonObject, "redacted");
        if (redacted == null) {
            redacted = RdapJson.createArray();
            jsonObject.set("redacted", redacted);
        }
        // Add Tech Phone with different case
        redacted.add(RdapJson.createObject().set("name", RdapJson.createObject().put("type", "TECH PHONE")));
        redacted.add(RdapJson.createObject().set("name", RdapJson.createObject().put("type", "tech phone")));
        validate(-65104, telPointer4, "a redaction of type Tech Phone was found but tech phone was not redacted.");
    }
}
