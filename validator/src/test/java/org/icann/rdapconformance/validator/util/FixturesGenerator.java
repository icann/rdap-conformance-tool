package org.icann.rdapconformance.validator.util;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Set;

import com.github.jknack.handlebars.internal.text.WordUtils;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.schemavalidator.SchemaValidatorTest;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public class FixturesGenerator {

  /**
   * Writes the fixture produced by a test.
   *
   * @param testClassName fully qualified name of the test class that produced the fixture
   * @param testMethodName name of the test method that produced the fixture
   */
  public static void generate(String testClassName, String testMethodName,
      org.json.JSONObject jsonObject) throws IOException {
    generate(testClassName, testMethodName, RdapJson.parseObject(jsonObject.toString()));
  }

  /**
   * Writes the fixture produced by a test.
   *
   * @param testClassName fully qualified name of the test class that produced the fixture
   * @param testMethodName name of the test method that produced the fixture
   */
  public static void generate(String testClassName, String testMethodName, ObjectNode jsonObject)
      throws IOException {
    String objectName = testClassName
        .replace("SchemaValidator", "")
        .replace("Test", "")
        .replace("org.icann.rdapconformance.validator.schemavalidator.", "")
        .replace("org.icann.rdapconformance.validator.workflow.", "");
    objectName = WordUtils.uncapitalize(objectName);

    ObjectNode domain = RdapJson.parseObject(
        SchemaValidatorTest.getResource("/validators/domain/valid.json"));
    ObjectNode error = RdapJson.parseObject(
        SchemaValidatorTest.getResource("/validators/error/valid.json"));
    ObjectNode help = RdapJson.parseObject(
        SchemaValidatorTest.getResource("/validators/help/valid.json"));
    ObjectNode nameserver = RdapJson.parseObject(
        SchemaValidatorTest.getResource("/validators/nameserver/valid.json"));
    ObjectNode variant = RdapJson.createObject();
    switch (objectName) {
      case "asEventActor":
        ((ObjectNode) RdapJson.getArray(domain, "entities").get(0)).set("asEventActor",
            RdapJson.get(jsonObject, "asEventActor"));
        jsonObject = domain;
        break;
      case "domain":
        // already topmost object
        break;
      case "dsData":
        RdapJson.getObject(domain, "secureDNS").set("dsData", RdapJson.get(jsonObject, "dsData"));
        jsonObject = domain;
        break;
      case "entities":
        jsonObject = domain.set("entities", RdapJson.get(jsonObject, "entities"));
        break;
      case "entity":
        jsonObject = domain.set("entities", RdapJson.createArray().add(jsonObject));
        break;
      case "errorResponseDescription":
        jsonObject = error.set("description", RdapJson.get(jsonObject, "description"));
        break;
      case "errorResponse":
        // already topmost object
        break;
      case "events":
        jsonObject = domain.set("events", RdapJson.get(jsonObject, "events"));
        break;
      case "help":
        // already topmost object
        break;
      case "ipAddress":
        // strangely, these validations from specifications cannot happen in a topmost object,
        // to be clarified later...
        if (Set.of("v4Orv6NotBoth", "invalid", "unauthorizedKey").contains(testMethodName)) {
          return;
        }

        ObjectNode ipAddress = RdapJson.getObject(jsonObject, "ipAddress");

        if (ipAddress.has("v4")) {
          jsonObject = domain.set("port43", RdapJson.get(ipAddress, "v4"));
        } else if (ipAddress.has("v6")) {
          jsonObject = domain.set("port43", RdapJson.get(ipAddress, "v6"));
        }
        break;
      case "ipv4":
        jsonObject = domain.set("port43", RdapJson.get(jsonObject, "ipv4"));
        break;
      case "ipv6":
        jsonObject = domain.set("port43", RdapJson.get(jsonObject, "ipv6"));
        break;
      case "keyData":
        RdapJson.getObject(domain, "secureDNS").set("keyData", RdapJson.get(jsonObject, "keyData"));
        jsonObject = domain;
        break;
      case "lang":
        jsonObject = domain.set("lang", RdapJson.get(jsonObject, "lang"));
        break;
      case "ldhName":
        ldhOrUnicodeName(domain, jsonObject);
        break;
      case "links":
        jsonObject = domain.set("links", RdapJson.get(jsonObject, "links"));
        break;
      case "nameserversSearch":
        // already topmost object
        break;
      case "nameserver":
        jsonObject = domain.set("nameservers", RdapJson.createArray().add(jsonObject));
        break;
      case "notices":
        jsonObject = domain.set("notices", RdapJson.get(jsonObject, "notices"));
        break;
      case "port43":
        jsonObject = domain.set("port43", RdapJson.get(jsonObject, "port43"));
        break;
      case "publicIds":
        jsonObject = domain.set("publicIds", RdapJson.get(jsonObject, "publicIds"));
        break;
      case "rdapConformance":
        jsonObject = domain.set("rdapConformance", RdapJson.get(jsonObject, "rdapConformance"));
        break;
      case "roles":
        ((ObjectNode) RdapJson.getArray(domain, "entities").get(0)).set("roles", RdapJson.get(jsonObject, "roles"));
        jsonObject = domain;
        break;
      case "secureDns":
        // already topmost object
        break;
      case "status":
        jsonObject = domain.set("status", RdapJson.get(jsonObject, "status"));
        break;
      case "unicodeName":
        ldhOrUnicodeName(domain, jsonObject);
        break;
      case "variantNames":
        variant.set("variantNames", jsonObject);
        jsonObject = domain.set("variants", RdapJson.createArray().add(variant));
        break;
      case "variantRelation":
        variant.set("variantRelation", jsonObject);
        jsonObject = domain.set("variants", RdapJson.createArray().add(variant));
        break;
      case "variants":
        jsonObject = domain.set("variants", jsonObject);
        break;
      case "vcardArrayInDomain":
        // already topmost object
        break;
      case "webUri":
        ((ObjectNode) RdapJson.getArray(domain, "links").get(0)).set("value", RdapJson.get(jsonObject, "webUri"));
        jsonObject = domain;
        break;
    }

    String root = "../fixtures/";
    File file = new File(root + objectName);
    file.mkdirs();
    Files.write(
        Paths.get(file.getAbsolutePath() + "/" + testMethodName + ".json"),
        RdapJson.toLegacyString(jsonObject, 1).getBytes());
  }

  private static void ldhOrUnicodeName(ObjectNode domain, ObjectNode jsonObject) {
    ArrayNode variants = RdapJson.createArray();
    ObjectNode variant = RdapJson.createObject();
    variant.set("variantName", jsonObject);
    variants.add(variant);
    jsonObject = domain.set("variants", variants);
  }
}