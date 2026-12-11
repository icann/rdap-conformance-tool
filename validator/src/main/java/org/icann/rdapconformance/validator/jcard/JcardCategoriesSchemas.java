package org.icann.rdapconformance.validator.jcard;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.SchemaLoader;
import tools.jackson.databind.JsonNode;

public class JcardCategoriesSchemas {

  private static final JsonNode DEFINITIONS = loadDefinitions();
  private static final Map<String, Schema> CATEGORY_CACHE = new ConcurrentHashMap<>();
  private final static Pattern extensionPattern = Pattern.compile("x-[a-z0-9-]*");

  private static JsonNode loadDefinitions() {
    try (InputStream in = Objects.requireNonNull(JcardCategoriesSchemas.class.getClassLoader()
        .getResourceAsStream("json-schema/jcard_categories.json"))) {
      JsonNode definitions = RdapJson.MAPPER.readTree(in).get("definitions");
      if (definitions == null || !definitions.isObject()) {
        throw new IllegalStateException("JSONObject[\"definitions\"] not found.");
      }
      return definitions;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public boolean hasCategory(String category) {
    return DEFINITIONS.has(category);
  }

  public Schema getCategory(String category) {
    if (!DEFINITIONS.has(category) && extensionPattern.matcher(category).find()) {
      category = "x-[a-z0-9-]*";
    }
    JsonNode categorySchema = DEFINITIONS.get(category);
    if (categorySchema == null || !categorySchema.isObject()) {
      throw new IllegalStateException("JSONObject[\"" + category + "\"] not found.");
    }
    return CATEGORY_CACHE.computeIfAbsent(category, c -> SchemaLoader.builder()
        .schemaJson(categorySchema)
        .resolutionScope("classpath://json-schema/")
        .build().load());
  }
}
