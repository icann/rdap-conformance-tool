package org.icann.rdapconformance.validator.schemavalidator;

import java.util.List;

import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.util.TestJson;
import tools.jackson.databind.node.ObjectNode;

public abstract class SchemaValidatorForArrayTest extends SchemaValidatorTest {

  public SchemaValidatorForArrayTest(
          String schemaName,
          String validJson) {
    super(schemaName, validJson);
  }

  protected void insertForbiddenKey() {
    ObjectNode value = RdapJson.createObject();
    value.put("test", "value");
    TestJson.object(jsonObject, name, 0).set("unknown", TestJson.wrap(List.of(value)));
  }

  protected void validateSubValidation(String validationName, String keyValue, int errorCode) {
    if (!keyValue.contains(":")) {
      TestJson.object(jsonObject, name, 0).put(keyValue, 0);
      keyValue = "#/" + name + "/0/" + keyValue + ":0";
    }
    this.validateSubValidation(errorCode, validationName, keyValue);
  }

  public void keyDoesNotExistInArray(String key, int errorCode) {
    TestJson.object(jsonObject, name, 0).remove(key);
    validateKeyMissing(errorCode, key);
  }

  protected String removeKey(String key) {
    TestJson.object(jsonObject, name, 0).remove(key);
    return key;
  }

  protected String replaceArrayProperty(String key, Object value) {
    jsonObject.set(name, TestJson.wrap(List.of(TestJson.object(jsonObject, name, 0).set(key,
        TestJson.wrap(value)))));
    return "#/" + name + "/0/" + key + ":" + value;
  }

  protected void validateArrayAuthorizedKeys(int error, List<String> authorizedKeys) {
    validateAuthorizedKeys(error, authorizedKeys);
  }

  protected void arrayItemKeyIsNotDateTime(String key, int errorCode) {
    replaceArrayProperty(key, "not a date-time");
    validateIsNotADateTime(errorCode, "#/" + name + "/0/" + key + ":not a date-time");
  }

  protected void arrayItemKeyIsNotString(String key, int errorCode) {
    replaceArrayProperty(key, 0);
    validateIsNotAJsonString(errorCode, "#/" + name + "/0/" + key + ":0");
  }

  protected void linksViolatesLinksValidation(int errorCode) {
    arrayItemKeySubValidation("links", "stdRdapLinksValidation", errorCode);
  }

  protected void arrayItemKeySubValidation(String key, String validationName, int errorCode) {
    replaceArrayProperty(key, 0);
    validateSubValidation(validationName, "#/" + name + "/0/" + key + ":0", errorCode);
  }
}