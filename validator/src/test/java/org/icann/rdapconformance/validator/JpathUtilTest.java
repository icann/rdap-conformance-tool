package org.icann.rdapconformance.validator;

import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.util.TestJson;
import tools.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

public class JpathUtilTest {

    private JpathUtil jpathUtil;
    private ObjectNode testJsonObject;
    private String testJsonString;

    @BeforeEach
    public void setUp() {
        jpathUtil = new JpathUtil();
        
        testJsonObject = RdapJson.createObject();
        testJsonObject.put("name", "example.com");
        testJsonObject.set("status", TestJson.wrap(new String[]{"active", "ok"}));
        
        ObjectNode contact = RdapJson.createObject();
        contact.put("email", "admin@example.com");
        testJsonObject.set("contact", contact);
        
        testJsonString = RdapJson.toLegacyString(testJsonObject);
    }
    
    @Test
    public void testConstructor() {
        JpathUtil util = new JpathUtil();
        
        assertThat(util).isNotNull();
    }
    
    @Test
    public void testOutOfRangeArrayIndex_DoesNotMatch() {
        String json = "{\"a\":[1,2],\"e\":[{\"roles\":[\"registrant\"],\"v\":[],\"handle\":\"h\"}]}";

        assertThat(jpathUtil.getPointerFromJPath(json, "$.a[5]")).isEmpty();
        assertThat(jpathUtil.getPointerFromJPath(json, "$.a[-5]")).isEmpty();
        // Intentionally preserved: the original json-smart provider also returns "#/a/-1"
        // (RFC 6901 has no negative indexes); changing it would alter RDAP result values.
        assertThat(jpathUtil.getPointerFromJPath(json, "$.a[-1]")).containsExactly("#/a/-1");
        assertThat(jpathUtil.getPointerFromJPath(json, "$.e[?(@.roles[99999])].handle")).isEmpty();
        assertThat(jpathUtil.getPointerFromJPath(json, "$.e[?(@.roles contains 'registrant')].v[1]"))
            .isEmpty();
    }

    @Test
    public void testJsonNodeOverloads() {
        tools.jackson.databind.JsonNode node = org.icann.rdapconformance.validator.json.RdapJson.parse(
            "{\"a\":[{\"b\":1},{\"b\":2}]}");

        assertThat(jpathUtil.getPointerFromJPath(node, "$.a[*].b"))
            .containsExactlyInAnyOrder("#/a/0/b", "#/a/1/b");
        assertThat(jpathUtil.exists(node, "$.a[1]")).isTrue();
        assertThat(jpathUtil.exists(node, "$.a[2]")).isFalse();
    }

    @Test
    public void testExists_JSONObject_ExistingPath() {
        boolean exists = jpathUtil.exists(RdapJson.parse(testJsonString), "$.name");
        
        assertThat(exists).isTrue();
    }
    
    @Test
    public void testExists_JSONObject_NonExistingPath() {
        boolean exists = jpathUtil.exists(RdapJson.parse(testJsonString), "$.nonexistent");
        
        assertThat(exists).isFalse();
    }
    
    @Test
    public void testExists_String_ExistingPath() {
        boolean exists = jpathUtil.exists(testJsonString, "$.name");
        
        assertThat(exists).isTrue();
    }
    
    @Test
    public void testExists_String_NonExistingPath() {
        boolean exists = jpathUtil.exists(testJsonString, "$.nonexistent");
        
        assertThat(exists).isFalse();
    }
    
    @Test
    public void testExists_NestedPath() {
        boolean exists = jpathUtil.exists(RdapJson.parse(testJsonString), "$.contact.email");
        
        assertThat(exists).isTrue();
    }
    
    @Test
    public void testExists_ArrayPath() {
        boolean exists = jpathUtil.exists(RdapJson.parse(testJsonString), "$.status[0]");
        
        assertThat(exists).isTrue();
    }
    
    @Test
    public void testGetPointerFromJPath_JSONObject() {
        Set<String> pointers = jpathUtil.getPointerFromJPath(RdapJson.parse(testJsonString), "$.name");
        
        assertThat(pointers).isNotEmpty();
        assertThat(pointers).contains("#/name");
    }
    
    @Test
    public void testGetPointerFromJPath_String() {
        Set<String> pointers = jpathUtil.getPointerFromJPath(testJsonString, "$.name");
        
        assertThat(pointers).isNotEmpty();
        assertThat(pointers).contains("#/name");
    }
    
    @Test
    public void testGetPointerFromJPath_NestedPath() {
        Set<String> pointers = jpathUtil.getPointerFromJPath(RdapJson.parse(testJsonString), "$.contact.email");
        
        assertThat(pointers).isNotEmpty();
        assertThat(pointers).contains("#/contact/email");
    }
    
    @Test
    public void testGetPointerFromJPath_ArrayPath() {
        Set<String> pointers = jpathUtil.getPointerFromJPath(RdapJson.parse(testJsonString), "$.status[*]");
        
        assertThat(pointers).isNotEmpty();
        assertThat(pointers).contains("#/status/0");
        assertThat(pointers).contains("#/status/1");
    }
    
    @Test
    public void testGetPointerFromJPath_NonExistingPath() {
        Set<String> pointers = jpathUtil.getPointerFromJPath(RdapJson.parse(testJsonString), "$.nonexistent");
        
        assertThat(pointers).isEmpty();
    }
    
    @Test
    public void testIsValidJsonPath_ValidPaths() {
        assertThat(jpathUtil.isValidJsonPath("$.name")).isTrue();
        assertThat(jpathUtil.isValidJsonPath("$.contact.email")).isTrue();
        assertThat(jpathUtil.isValidJsonPath("$.status[0]")).isTrue();
        assertThat(jpathUtil.isValidJsonPath("$.status[*]")).isTrue();
        assertThat(jpathUtil.isValidJsonPath("$..name")).isTrue();
    }
    
    @Test
    public void testIsValidJsonPath_InvalidPaths() {
        assertThat(jpathUtil.isValidJsonPath("")).isFalse();
        assertThat(jpathUtil.isValidJsonPath("$.[")).isFalse();
        assertThat(jpathUtil.isValidJsonPath("$..[")).isFalse();
    }
    
    @Test
    public void testIsValidJsonPath_NullPath() {
        assertThat(jpathUtil.isValidJsonPath(null)).isFalse();
    }
    
    @Test
    public void testExists_InvalidJson_ThrowsException() {
        String invalidJson = "{ invalid json }";
        
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jpathUtil.exists(invalidJson, "$.name"))
            .isInstanceOf(Exception.class);
    }
    
    @Test
    public void testGetPointerFromJPath_InvalidJson_ThrowsException() {
        String invalidJson = "{ invalid json }";
        
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jpathUtil.getPointerFromJPath(invalidJson, "$.name"))
            .isInstanceOf(Exception.class);
    }
    
    @Test
    public void testExists_EmptyJson() {
        boolean exists = jpathUtil.exists("{}", "$.name");
        
        assertThat(exists).isFalse();
    }
    
    @Test  
    public void testGetPointerFromJPath_EmptyJson() {
        Set<String> pointers = jpathUtil.getPointerFromJPath("{}", "$.name");
        
        assertThat(pointers).isEmpty();
    }
    
    @Test
    public void testExists_ComplexJsonPath() {
        ObjectNode complexJson = RdapJson.createObject();
        complexJson.set("items", TestJson.wrap(new ObjectNode[]{
            RdapJson.createObject().put("name", "item1"),
            RdapJson.createObject().put("name", "item2")
        }));
        
        boolean exists = jpathUtil.exists(RdapJson.parse(RdapJson.toLegacyString(complexJson)), "$.items[?(@.name == 'item1')]");
        
        assertThat(exists).isTrue();
    }
}