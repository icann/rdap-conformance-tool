package org.icann.rdapconformance.validator.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

public class RdapJsonTest {

  @Test
  public void legacySerialization_EscapingAndNumbers() {
    JsonNode node = RdapJson.parse(
        "{\"a\":\"</x>\\u0001\\u0085\\u2028é\\\"\\\\\\t\",\"b\":1.50,\"c\":1e5,\"d\":-12,"
            + "\"e\":12345678901234,\"f\":[true,null,{}],\"g\":\"\"}");
    assertThat(RdapJson.query(node, "#/a").asString()).isEqualTo("</x>\u0001\u0085\u2028é\"\\\t");
    assertThat(RdapJson.toLegacyString(node.get("a")))
        .isEqualTo("\"<\\/x>\\u0001\\u0085\\u2028é\\\"\\\\\\t\"");
    assertThat(RdapJson.toLegacyString(node.get("b"))).isEqualTo("1.5");
    assertThat(RdapJson.toLegacyString(node.get("c"))).isEqualTo("1E+5");
    assertThat(RdapJson.toLegacyString(node.get("f"))).isEqualTo("[true,null,{}]");
    assertThat(RdapJson.toLegacyString(node.get("g"))).isEqualTo("\"\"");
    assertThat(RdapJson.valueToString(node.get("g"))).isEmpty();
    assertThat(RdapJson.valueToString(null)).isEqualTo("null");
  }

  @Test
  public void parse_RejectsDuplicateKeys() {
    assertThatThrownBy(() -> RdapJson.parse("{\"a\":1,\"a\":2}"))
        .hasMessageContaining("Duplicate");
  }

  @Test
  public void query_LegacyPointerSemantics() {
    JsonNode node = RdapJson.parse("{\"a\":[{\"b\":1}],\"c d\":2}");
    assertThat(RdapJson.query(node, "#/a/0/b").intValue()).isEqualTo(1);
    assertThat(RdapJson.query(node, "#/c%20d").intValue()).isEqualTo(2);
    assertThat(RdapJson.query(node, "#/missing")).isNull();
    assertThatThrownBy(() -> RdapJson.query(node, "#/a/1")).isInstanceOf(RdapJsonException.class);
    assertThatThrownBy(() -> RdapJson.query(node, "#/a/x")).isInstanceOf(RdapJsonException.class);
    assertThatThrownBy(() -> RdapJson.query(node, "#/missing/x"))
        .isInstanceOf(RdapJsonException.class);
    assertThat(RdapJson.optQuery(node, "#/a/1")).isNull();
  }

  /**
   * Differential check against org.json on the whole RDAP fixtures corpus: every value reachable
   * through a JSON pointer must serialize identically.
   */
  @Test
  public void legacySerialization_MatchesOrgJsonOnCorpus() throws Exception {
    int compared = 0;
    List<String> mismatches = new ArrayList<>();
    try (InputStream in = getClass().getResourceAsStream("/corpus/fixtures.zip");
        ZipInputStream zip = new ZipInputStream(in)) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (entry.isDirectory()) {
          continue;
        }
        String content = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
        Object legacy;
        try {
          legacy = content.trim().startsWith("[") ? new org.json.JSONArray(content)
              : new org.json.JSONObject(content);
        } catch (Exception e) {
          continue;
        }
        JsonNode node;
        try {
          node = RdapJson.parse(content);
        } catch (Exception e) {
          mismatches.add(entry.getName() + ": jackson failed " + e.getMessage());
          continue;
        }
        compared++;
        compare(entry.getName(), "", legacy, node, mismatches);
      }
    }
    assertThat(compared).isGreaterThan(1000);
    assertThat(mismatches).isEmpty();
  }

  private void compare(String file, String pointer, Object legacy, JsonNode node,
      List<String> mismatches) {
    if (!String.valueOf(legacy).equals(RdapJson.valueToString(node))) {
      mismatches.add(file + " " + pointer);
      return;
    }
    if (legacy instanceof org.json.JSONObject o) {
      List<String> keys = new ArrayList<>(o.keySet());
      List<String> legacyKeys = new ArrayList<>();
      RdapJson.legacyKeys(node).forEach(legacyKeys::add);
      if (!keys.equals(legacyKeys)) {
        mismatches.add(file + " keys " + pointer);
      }
      for (Map.Entry<String, JsonNode> e : node.properties()) {
        String p = pointer + "/" + e.getKey().replace("~", "~0").replace("/", "~1");
        compare(file, p, o.get(e.getKey()), e.getValue(), mismatches);
      }
    } else if (legacy instanceof org.json.JSONArray a) {
      for (int i = 0; i < a.length(); i++) {
        compare(file, pointer + "/" + i, a.get(i), node.get(i), mismatches);
      }
    }
  }

  @Test
  public void legacyAccessors_MatchOrgJsonSemantics() {
    JsonNode o = RdapJson.parse("{\"s\":\"x\",\"n\":1.50,\"z\":null,\"a\":[1,null,\"b\"],\"o\":{\"k\":true}}");
    assertThat(RdapJson.isNull(o, "z")).isTrue();
    assertThat(RdapJson.isNull(o, "missing")).isTrue();
    assertThat(RdapJson.isNull(null, "s")).isTrue();
    assertThat(RdapJson.isNull(o, "s")).isFalse();
    assertThat(RdapJson.optString(o, "s")).isEqualTo("x");
    assertThat(RdapJson.optString(o, "n")).isEqualTo("1.50");
    assertThat(RdapJson.optString(o, "z")).isEmpty();
    assertThat(RdapJson.optString(o, "missing", "d")).isEqualTo("d");
    assertThat(RdapJson.optString(o, "o")).isEqualTo("{\"k\":true}");
    assertThat(RdapJson.getString(o, "s")).isEqualTo("x");
    assertThatThrownBy(() -> RdapJson.getString(o, "n"))
        .isInstanceOf(RdapJsonException.class).hasMessage("JSONObject[\"n\"] is not a string.");
    assertThatThrownBy(() -> RdapJson.getString(o, "missing"))
        .isInstanceOf(RdapJsonException.class).hasMessage("JSONObject[\"missing\"] not found.");
    assertThatThrownBy(() -> RdapJson.get(o, null)).isInstanceOf(RdapJsonException.class);
    assertThat(RdapJson.get(o, "z").isNull()).isTrue();
    assertThat(RdapJson.getArray(o, "a").size()).isEqualTo(3);
    assertThatThrownBy(() -> RdapJson.getArray(o, "o")).hasMessage("JSONObject[\"o\"] is not a JSONArray.");
    assertThat(RdapJson.getObject(o, "o").has("k")).isTrue();
    assertThatThrownBy(() -> RdapJson.getObject(o, "a")).hasMessage("JSONObject[\"a\"] is not a JSONObject.");
    assertThat(RdapJson.optArray(o, "a")).isNotNull();
    assertThat(RdapJson.optArray(o, "o")).isNull();
    assertThat(RdapJson.optArray(null, "a")).isNull();
    assertThat(RdapJson.optObject(o, "o")).isNotNull();
    assertThat(RdapJson.optObject(o, "s")).isNull();
    assertThat(RdapJson.optObject(null, "o")).isNull();
    Object plain = RdapJson.toJava(o);
    assertThat(plain).isInstanceOf(java.util.HashMap.class);
    Map<?, ?> map = (Map<?, ?>) plain;
    assertThat(map.get("s")).isEqualTo("x");
    assertThat(map.get("z")).isNull();
    assertThat(map.get("a")).isEqualTo(java.util.Arrays.asList(1, null, "b"));
    assertThat(map.get("o")).isEqualTo(Map.of("k", true));
    assertThat(RdapJson.toJava(null)).isNull();
  }
}
