package org.icann.rdapconformance.validator.jsonschema;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.icann.rdapconformance.validator.SchemaValidator;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * The networknt engine only short-circuits validation when it reports "valid"; the walker is the
 * authority otherwise. This test guards against networknt being more lenient than the walker
 * (Everit semantics) on the RDAP corpus and on seeded mutations of it.
 */
class SchemaEngineAgreementTest {

  private static final List<String> SCHEMAS = List.of(
      "rdap_domain.json", "rdap_entity_without_asEventActor.json", "rdap_nameserver.json",
      "rdap_nameservers.json", "rdap_autnum.json", "rdap_ip_network.json", "rdap_error.json",
      "rdap_help.json");
  private static final int MUTATIONS_PER_FIXTURE = 3;

  @Test
  void networkntVerdictMatchesWalkerVerdict() throws IOException {
    Map<String, JsonNode> fixtures = loadFixtures();
    assertThat(fixtures).hasSizeGreaterThan(1000);
    RDAPDatasetServiceMock datasets = new RDAPDatasetServiceMock();
    datasets.download(true);

    List<String> disagreements = new ArrayList<>();
    int checked = 0;
    for (String schemaName : SCHEMAS) {
      Schema schema = SchemaValidator.getSchema(schemaName, "json-schema/",
          getClass().getClassLoader(), datasets);
      assertThat(schema.engine).as("engine for %s", schemaName).isNotNull();
      Random random = new Random(schemaName.hashCode());
      for (var fixture : fixtures.entrySet()) {
        List<JsonNode> subjects = new ArrayList<>();
        subjects.add(fixture.getValue());
        for (int i = 0; i < MUTATIONS_PER_FIXTURE; i++) {
          subjects.add(mutate(fixture.getValue(), random));
        }
        for (int i = 0; i < subjects.size(); i++) {
          checked++;
          JsonNode subject = subjects.get(i);
          boolean engineValid = schema.engine.isValid(subject);
          boolean walkerValid = walkerValid(schema, subject);
          if (engineValid != walkerValid) {
            disagreements.add(schemaName + " | " + fixture.getKey() + " | mutation " + i
                + " | networknt=" + engineValid + " walker=" + walkerValid
                + (i > 0 ? " | " + RdapJson.toLegacyString(subject) : ""));
          }
        }
      }
    }
    assertThat(checked).isGreaterThan(40_000);
    assertThat(disagreements).isEmpty();
  }

  @Test
  void integerTypeRejectsDecimalRepresentation() {
    Schema schema = SchemaLoader.builder()
        .schemaJson(RdapJson.parse("{\"type\":\"integer\"}"))
        .resolutionScope("classpath://json-schema/")
        .build().load();
    assertThat(schema.engine.isValid(RdapJson.parse("1"))).isTrue();
    assertThat(schema.engine.isValid(RdapJson.parse("1.0"))).isFalse();
    assertThat(walkerValid(schema, RdapJson.parse("1.0"))).isFalse();
  }

  private static boolean walkerValid(Schema schema, JsonNode subject) {
    try {
      SchemaWalker.validate(schema, subject);
      return true;
    } catch (ValidationException e) {
      return false;
    }
  }

  private Map<String, JsonNode> loadFixtures() throws IOException {
    Map<String, JsonNode> fixtures = new TreeMap<>();
    try (InputStream is = getClass().getClassLoader().getResourceAsStream("corpus/fixtures.zip");
        ZipInputStream zip = new ZipInputStream(is)) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (entry.isDirectory() || !entry.getName().endsWith(".json")) {
          continue;
        }
        String content = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
        try {
          JsonNode node = RdapJson.parse(content);
          if (node.isObject()) {
            fixtures.put(entry.getName(), node);
          }
        } catch (RuntimeException ignored) {
          // syntactically invalid fixtures never reach the schema engine
        }
      }
    }
    return fixtures;
  }

  /**
   * Replaces one random node of a copy of the document with a value of another JSON type, or with
   * an equivalent decimal / duplicated array item, the cases where validators commonly diverge.
   */
  private static JsonNode mutate(JsonNode original, Random random) {
    JsonNode copy = original.deepCopy();
    List<JsonNode> containers = new ArrayList<>();
    collectContainers(copy, containers);
    JsonNode container = containers.get(random.nextInt(containers.size()));
    JsonNodeFactory f = JsonNodeFactory.instance;
    JsonNode[] replacements = {
        f.stringNode("x"), f.numberNode(1), f.numberNode(new BigDecimal("1.0")),
        f.booleanNode(true), f.nullNode(), f.objectNode(), f.arrayNode(), f.stringNode("")};
    JsonNode replacement = replacements[random.nextInt(replacements.length)];
    if (container instanceof ObjectNode object) {
      List<String> names = new ArrayList<>(object.propertyNames());
      if (names.isEmpty()) {
        object.set("x", replacement);
      } else {
        String name = names.get(random.nextInt(names.size()));
        JsonNode current = object.get(name);
        object.set(name, current.isIntegralNumber() && random.nextBoolean()
            ? f.numberNode(new BigDecimal(current.numberValue().toString() + ".0"))
            : replacement);
      }
    } else {
      ArrayNode array = (ArrayNode) container;
      if (array.isEmpty()) {
        array.add(replacement);
      } else if (random.nextBoolean()) {
        array.add(array.get(random.nextInt(array.size())).deepCopy());
      } else {
        array.set(random.nextInt(array.size()), replacement);
      }
    }
    return copy;
  }

  private static void collectContainers(JsonNode node, List<JsonNode> out) {
    if (node.isContainer()) {
      out.add(node);
      node.values().forEach(child -> collectContainers(child, out));
    }
  }
}
