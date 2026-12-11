package org.icann.rdapconformance.validator.jsonschema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Golden test for the Everit-compatible schema engine. {@code walker-expected.txt} was produced
 * by Everit JSON Schema 1.12.2 on {@code walker-cases.json}; the engine must reproduce every
 * validation verdict, error message, pointer, keyword, schema location and exception tree.
 */
class SchemaWalkerGoldenTest {

  @Test
  void exceptionTreesMatchEveritGoldenOutput() throws IOException {
    JsonNode cases = RdapJson.parse(read("jsonschema/walker-cases.json"));
    StringBuilder actual = new StringBuilder();
    for (int i = 0; i < cases.size(); i++) {
      JsonNode testCase = cases.get(i);
      actual.append("## case ").append(i).append('\n');
      Schema schema = SchemaLoader.builder()
          .schemaJson(testCase.get("schema"))
          .resolutionScope("classpath://json-schema/")
          .build().load();
      JsonNode instances = testCase.get("instances");
      for (int j = 0; j < instances.size(); j++) {
        actual.append("# instance ").append(j).append('\n');
        try {
          schema.validate(instances.get(j));
          actual.append("VALID\n");
        } catch (ValidationException e) {
          dump(e, "", actual);
        }
      }
    }
    assertThat(actual.toString().lines())
        .containsExactlyElementsOf(read("jsonschema/walker-expected.txt").lines().toList());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "1",
      "{\"type\":1}",
      "{\"type\":[1]}",
      "{\"type\":\"unknown\"}",
      "{\"type\":\"string\",\"format\":\"uri-template\"}",
      "{\"type\":\"string\",\"format\":1}",
      "{\"minLength\":\"a\"}",
      "{\"minimum\":\"a\"}",
      "{\"items\":1}",
      "{\"additionalItems\":1}",
      "{\"additionalProperties\":1}",
      "{\"properties\":[]}",
      "{\"required\":{}}",
      "{\"required\":[1]}",
      "{\"patternProperties\":1}",
      "{\"dependencies\":{\"a\":1}}",
      "{\"uniqueItems\":1}",
      "{\"$ref\":\"#/definitions/missing\"}",
      "{\"$ref\":\"#/items/x\",\"items\":[{}]}",
      "{\"$ref\":\"#/items/5\",\"items\":[{}]}",
      "{\"$ref\":\"#/minLength/a\",\"minLength\":1}",
      "{\"$ref\":\"missing-document.json\"}",
      "{\"$ref\":\"https://example.com/remote.json\"}",
      "{\"if\":{},\"then\":{}}"
  })
  void malformedSchemasAreRejected(String schemaJson) {
    assertThatThrownBy(() -> SchemaLoader.builder()
        .schemaJson(RdapJson.parse(schemaJson))
        .resolutionScope("classpath://json-schema/")
        .build().load())
        .isInstanceOfAny(SchemaException.class, IllegalArgumentException.class,
            UnsupportedOperationException.class);
  }

  @Test
  void anchorReferencesAreResolvedByTheEngine() {
    Schema schema = SchemaLoader.builder()
        .schemaJson(RdapJson.parse("{\"definitions\":{\"a\":{\"$id\":\"#node\","
            + "\"type\":\"string\"}},\"properties\":{\"p\":{\"$ref\":\"#node\"}}}"))
        .resolutionScope("classpath://json-schema/")
        .build().load();
    assertThat(schema.engine.isValid(RdapJson.parse("{\"p\":\"s\"}"))).isTrue();
    assertThat(schema.engine.isValid(RdapJson.parse("{\"p\":1}"))).isFalse();
  }

  @Test
  void builderRequiresSchemaJson() {
    assertThatThrownBy(() -> SchemaLoader.builder().build())
        .isInstanceOf(IllegalStateException.class);
  }

  private static void dump(ValidationException e, String indent, StringBuilder sb) {
    sb.append(indent).append(e.getPointerToViolation())
        .append(" | ").append(e.getKeyword())
        .append(" | ").append(e.getSchemaLocation())
        .append(" | ").append(e.getViolatedSchema() == null
            ? "null" : e.getViolatedSchema().getClass().getSimpleName())
        .append(" | ").append(e.getViolationCount())
        .append(" | ").append(e.getMessage()).append('\n');
    for (ValidationException cause : e.getCausingExceptions()) {
      dump(cause, indent + "  ", sb);
    }
  }

  private String read(String resource) throws IOException {
    try (InputStream in = getClass().getClassLoader().getResourceAsStream(resource)) {
      assertThat(in).as(resource).isNotNull();
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
