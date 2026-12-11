package org.icann.rdapconformance.validator.jsonschema;

import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.jsonschema.format.DateFormatValidator;
import org.icann.rdapconformance.validator.jsonschema.format.DateTimeFormatValidator;
import org.icann.rdapconformance.validator.jsonschema.format.EmailFormatValidator;
import org.icann.rdapconformance.validator.jsonschema.format.IPV4Validator;
import org.icann.rdapconformance.validator.jsonschema.format.IPV6Validator;
import org.icann.rdapconformance.validator.jsonschema.format.TimeFormatValidator;
import org.icann.rdapconformance.validator.jsonschema.format.URIFormatValidator;
import tools.jackson.databind.JsonNode;

/**
 * Loads a draft-07 JSON schema into a {@link Schema} tree.
 *
 * <p>The produced tree (schema classes, schema locations, unprocessed keywords, ids, reference
 * resolution and property iteration order) is identical to the one historically produced by the
 * Everit library, because the RDAP error code mapping is derived from it. The same schema is
 * compiled with networknt json-schema-validator ({@link NetworkntEngine}) for the validation
 * verdict.
 */
public final class SchemaLoader {

  private static final String CLASSPATH_SCHEME = "classpath://";
  private static final String ID = "$id";
  private static final List<String> OBJECT_KEYWORDS = Arrays.asList("properties", "required",
      "minProperties", "maxProperties", "dependencies", "patternProperties",
      "additionalProperties", "propertyNames");
  private static final List<String> ARRAY_KEYWORDS = Arrays.asList("items", "additionalItems",
      "minItems", "maxItems", "uniqueItems", "contains");
  private static final List<String> NUMBER_KEYWORDS = Arrays.asList("minimum", "maximum",
      "exclusiveMinimum", "exclusiveMaximum", "multipleOf");
  private static final List<String> STRING_KEYWORDS = Arrays.asList("minLength", "maxLength",
      "pattern", "format");
  private static final List<String> COMBINED_KEYWORDS;
  private static final Set<String> UNSUPPORTED_BUILTIN_FORMATS = Set.of("hostname",
      "json-pointer", "uri-reference", "uri-template", "regex", "relative-json-pointer");

  static {
    Map<String, Boolean> order = new HashMap<>(3);
    order.put("allOf", true);
    order.put("anyOf", true);
    order.put("oneOf", true);
    COMBINED_KEYWORDS = List.copyOf(order.keySet());
  }

  private final JsonNode schemaJson;
  private final URI resolutionScope;
  private final Map<String, FormatValidator> formatValidators;
  private final ClassLoader classLoader;
  private final boolean enableNetworknt;
  private final Map<String, Knot> pointerSchemas = new HashMap<>();

  private SchemaLoader(Builder builder) {
    this.schemaJson = builder.schemaJson;
    this.resolutionScope = builder.resolutionScope;
    this.formatValidators = builder.formatValidators;
    this.classLoader = builder.classLoader;
    this.enableNetworknt = builder.enableNetworknt;
  }

  public static Builder builder() {
    return new Builder();
  }

  /**
   * Loads the schema.
   */
  public Schema load() {
    Location rootLocation = new Location(resolutionScope, Collections.emptyList());
    Ls ls = new Ls(schemaJson, schemaJson, resolutionScope, rootLocation);
    Schema schema = load(ls);
    if (enableNetworknt && resolutionScope != null
        && resolutionScope.toString().startsWith(CLASSPATH_SCHEME)) {
      schema.engine = NetworkntEngine.create(schemaJson, resolutionScope.toString(),
          formatValidators, classLoader);
    }
    return schema;
  }

  // ---------------------------------------------------------------------------------------------
  // loading state
  // ---------------------------------------------------------------------------------------------

  private static final class Location {

    final URI root;
    final List<String> tokens;

    Location(URI root, List<String> tokens) {
      this.root = root;
      this.tokens = tokens;
    }

    Location child(String token) {
      List<String> newTokens = new ArrayList<>(tokens.size() + 1);
      newTokens.addAll(tokens);
      newTokens.add(token);
      return new Location(root, newTokens);
    }

    @Override
    public String toString() {
      StringBuilder buffer = new StringBuilder();
      if (root != null) {
        buffer.append(root);
      }
      if (buffer.length() == 0
          || (buffer.charAt(buffer.length() - 1) != '#' && !tokens.isEmpty())) {
        buffer.append('#');
      }
      for (String token : tokens) {
        buffer.append('/').append(ValidationException.escape(token));
      }
      return buffer.toString();
    }
  }

  /**
   * Loading state of a JSON value: the value, its document, its resolution scope and location.
   */
  private static final class Ls {

    final JsonNode node;
    final JsonNode rootJson;
    final URI id;
    final Location location;

    Ls(JsonNode node, JsonNode rootJson, URI parentScope, Location location) {
      this.node = node;
      this.rootJson = rootJson;
      this.location = location;
      JsonNode childId = node.isObject() ? node.get(ID) : null;
      this.id = childId != null && childId.isString()
          ? resolve(parentScope, childId.asString())
          : parentScope;
    }

    Ls child(String key) {
      JsonNode raw;
      if (node.isObject()) {
        raw = node.get(key);
        if (raw == null) {
          throw new SchemaException(location + ": key [" + key + "] not found");
        }
      } else if (node.isArray()) {
        int index;
        try {
          index = Integer.parseInt(key);
        } catch (NumberFormatException e) {
          throw new SchemaException(location + ": [" + key + "] is not an array index");
        }
        if (index >= node.size() || index < 0) {
          throw new SchemaException(location + ": array index [" + index + "] is out of bounds");
        }
        raw = node.get(index);
      } else {
        throw new SchemaException(location + ": cannot resolve [" + key + "]");
      }
      return new Ls(raw, rootJson, id, location.child(key));
    }
  }

  private static final class Knot {

    private Schema referred;
    private final List<ReferenceSchema> references = new ArrayList<>(1);

    ReferenceSchema initReference(String refValue) {
      ReferenceSchema ref = new ReferenceSchema();
      ref.referenceValue = refValue;
      ref.referredSchema = referred;
      references.add(ref);
      return ref;
    }

    void resolveWith(Schema schema) {
      this.referred = schema;
      references.forEach(ref -> ref.referredSchema = schema);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // generic loading
  // ---------------------------------------------------------------------------------------------

  private Schema load(Ls ls) {
    JsonNode node = ls.node;
    if (node.isBoolean()) {
      return node.booleanValue() ? new TrueSchema() : new FalseSchema();
    }
    if (!node.isObject()) {
      throw new SchemaException(ls.location + ": expected type is one of Boolean or JsonObject");
    }
    Set<String> consumed = new HashSet<>();
    List<Schema> extracted = new ArrayList<>(1);
    if (node.has("$ref")) {
      consumed.add("$ref");
      extracted.add(lookupReference(ls, node.get("$ref").asString()));
    } else {
      extractEnum(ls, consumed, extracted);
      extractCombined(ls, consumed, extracted);
      extractNot(ls, consumed, extracted);
      extractConst(ls, consumed, extracted);
      extractTypeBased(ls, consumed, extracted);
      extractBySniffing(ls, consumed, extracted);
    }
    Schema effective;
    if (extracted.isEmpty()) {
      effective = new EmptySchema();
    } else if (extracted.size() == 1) {
      effective = extracted.get(0);
    } else {
      CombinedSchema allOf = new CombinedSchema();
      allOf.criterion = CombinedSchema.Criterion.ALL_OF;
      allOf.subschemas = extracted;
      allOf.synthetic = true;
      effective = allOf;
    }
    loadCommonProperties(ls, effective, consumed);
    return effective;
  }

  private void loadCommonProperties(Ls ls, Schema schema, Set<String> consumed) {
    JsonNode node = ls.node;
    String id = consumeString(node, ID, consumed);
    if (id != null) {
      schema.id = id;
    }
    String title = consumeString(node, "title", consumed);
    if (title != null) {
      schema.title = title;
    }
    String description = consumeString(node, "description", consumed);
    if (description != null) {
      schema.description = description;
    }
    consumeIfPresent(node, "readOnly", consumed);
    consumeIfPresent(node, "writeOnly", consumed);
    schema.schemaLocation = ls.location.toString();
    schema.rawJson = node;

    Map<String, Object> storage = schemaOrderedMap(node);
    Map<String, Object> unprocessed = new HashMap<>(storage);
    consumed.forEach(unprocessed::remove);
    schema.unprocessedProperties = unprocessed;
  }

  private Schema loadChild(Ls ls) {
    return load(ls);
  }

  // ---------------------------------------------------------------------------------------------
  // extractors
  // ---------------------------------------------------------------------------------------------

  private static boolean present(JsonNode node, String key, Set<String> consumed) {
    return node.has(key) && !consumed.contains(key);
  }

  private void extractEnum(Ls ls, Set<String> consumed, List<Schema> extracted) {
    if (!present(ls.node, "enum", consumed)) {
      return;
    }
    consumed.add("enum");
    JsonNode values = requireArray(ls.child("enum"));
    EnumSchema schema = new EnumSchema();
    List<JsonNode> possibleValues = new ArrayList<>(values.size());
    values.forEach(possibleValues::add);
    schema.possibleValues = possibleValues;
    extracted.add(schema);
  }

  private void extractCombined(Ls ls, Set<String> consumed, List<Schema> extracted) {
    List<String> present = new ArrayList<>(3);
    for (String keyword : COMBINED_KEYWORDS) {
      if (present(ls.node, keyword, consumed)) {
        present.add(keyword);
      }
    }
    for (String keyword : present) {
      Ls arrayLs = ls.child(keyword);
      requireArray(arrayLs);
      Collection<Schema> subschemas = new ArrayList<>();
      for (int i = 0; i < arrayLs.node.size(); i++) {
        subschemas.add(loadChild(arrayLs.child(String.valueOf(i))));
      }
      CombinedSchema schema = new CombinedSchema();
      schema.criterion = "allOf".equals(keyword) ? CombinedSchema.Criterion.ALL_OF
          : "anyOf".equals(keyword) ? CombinedSchema.Criterion.ANY_OF
              : CombinedSchema.Criterion.ONE_OF;
      schema.subschemas = subschemas;
      extracted.add(schema);
    }
    consumed.addAll(present);
  }

  private void extractNot(Ls ls, Set<String> consumed, List<Schema> extracted) {
    if (!present(ls.node, "not", consumed)) {
      return;
    }
    consumed.add("not");
    NotSchema schema = new NotSchema();
    schema.mustNotMatch = loadChild(ls.child("not"));
    extracted.add(schema);
  }

  private void extractConst(Ls ls, Set<String> consumed, List<Schema> extracted) {
    if (!present(ls.node, "const", consumed)) {
      return;
    }
    consumed.add("const");
    ConstSchema schema = new ConstSchema();
    schema.permittedValue = ls.node.get("const");
    extracted.add(schema);
  }

  private void extractTypeBased(Ls ls, Set<String> consumed, List<Schema> extracted) {
    if (!present(ls.node, "type", consumed)) {
      return;
    }
    // keywords are consumed against the state before this extractor ran
    Set<String> visible = visibleKeys(ls.node, consumed);
    Set<String> newlyConsumed = new HashSet<>();
    newlyConsumed.add("type");
    JsonNode type = ls.node.get("type");
    if (type.isArray()) {
      Collection<Schema> subschemas = new ArrayList<>(type.size());
      for (JsonNode raw : type) {
        if (!raw.isString()) {
          throw new SchemaException(ls.location + ": type must be a string");
        }
        subschemas.add(loadForExplicitType(ls, raw.asString(), visible, newlyConsumed));
      }
      CombinedSchema anyOf = new CombinedSchema();
      anyOf.criterion = CombinedSchema.Criterion.ANY_OF;
      anyOf.subschemas = subschemas;
      extracted.add(anyOf);
    } else if (type.isString()) {
      extracted.add(loadForExplicitType(ls, type.asString(), visible, newlyConsumed));
    } else {
      throw new SchemaException(ls.location + ": type must be a string or an array");
    }
    consumed.addAll(newlyConsumed);
  }

  private Schema loadForExplicitType(Ls ls, String type, Set<String> visible,
      Set<String> newlyConsumed) {
    switch (type) {
      case "string":
        consumeVisible(STRING_KEYWORDS, visible, newlyConsumed);
        return buildStringSchema(ls, true);
      case "integer": {
        consumeVisible(NUMBER_KEYWORDS, visible, newlyConsumed);
        NumberSchema schema = buildNumberSchema(ls, true);
        schema.requiresInteger = true;
        return schema;
      }
      case "number":
        consumeVisible(NUMBER_KEYWORDS, visible, newlyConsumed);
        return buildNumberSchema(ls, true);
      case "boolean":
        return new BooleanSchema();
      case "null":
        return new NullSchema();
      case "array":
        consumeVisible(ARRAY_KEYWORDS, visible, newlyConsumed);
        return buildArraySchema(ls, true);
      case "object":
        consumeVisible(OBJECT_KEYWORDS, visible, newlyConsumed);
        return buildObjectSchema(ls, true);
      default:
        throw new SchemaException(ls.location + ": unknown type: [" + type + "]");
    }
  }

  private void extractBySniffing(Ls ls, Set<String> consumed, List<Schema> extracted) {
    Set<String> visible = visibleKeys(ls.node, consumed);
    Set<String> newlyConsumed = new HashSet<>();
    if (ARRAY_KEYWORDS.stream().anyMatch(visible::contains)) {
      consumeVisible(ARRAY_KEYWORDS, visible, newlyConsumed);
      extracted.add(buildArraySchema(ls, false));
    }
    if (OBJECT_KEYWORDS.stream().anyMatch(visible::contains)) {
      consumeVisible(OBJECT_KEYWORDS, visible, newlyConsumed);
      extracted.add(buildObjectSchema(ls, false));
    }
    if (NUMBER_KEYWORDS.stream().anyMatch(visible::contains)) {
      consumeVisible(NUMBER_KEYWORDS, visible, newlyConsumed);
      extracted.add(buildNumberSchema(ls, false));
    }
    if (STRING_KEYWORDS.stream().anyMatch(visible::contains)) {
      consumeVisible(STRING_KEYWORDS, visible, newlyConsumed);
      extracted.add(buildStringSchema(ls, false));
    }
    if (visible.contains("if") || visible.contains("then") || visible.contains("else")) {
      throw new SchemaException(ls.location + ": if/then/else is not supported");
    }
    consumed.addAll(newlyConsumed);
  }

  private static Set<String> visibleKeys(JsonNode node, Set<String> consumed) {
    Set<String> visible = new HashSet<>(node.propertyNames());
    visible.removeAll(consumed);
    return visible;
  }

  private static void consumeVisible(List<String> keywords, Set<String> visible,
      Set<String> newlyConsumed) {
    for (String keyword : keywords) {
      if (visible.contains(keyword)) {
        newlyConsumed.add(keyword);
      }
    }
  }

  // ---------------------------------------------------------------------------------------------
  // typed schemas (keywords are read from the complete schema object)
  // ---------------------------------------------------------------------------------------------

  private StringSchema buildStringSchema(Ls ls, boolean requiresString) {
    JsonNode node = ls.node;
    StringSchema schema = new StringSchema();
    schema.requiresString = requiresString;
    schema.minLength = optInteger(ls, "minLength");
    schema.maxLength = optInteger(ls, "maxLength");
    if (node.has("pattern")) {
      schema.pattern = Pattern.compile(requireString(ls, "pattern"));
    }
    if (node.has("format")) {
      String format = requireString(ls, "format");
      FormatValidator validator = formatValidators.get(format);
      if (validator == null && UNSUPPORTED_BUILTIN_FORMATS.contains(format)) {
        throw new SchemaException(ls.location + ": format [" + format + "] is not supported");
      }
      if (validator != null) {
        schema.formatValidator = validator;
      }
    }
    return schema;
  }

  private NumberSchema buildNumberSchema(Ls ls, boolean requiresNumber) {
    NumberSchema schema = new NumberSchema();
    schema.requiresNumber = requiresNumber;
    schema.minimum = optNumber(ls, "minimum");
    schema.maximum = optNumber(ls, "maximum");
    schema.multipleOf = optNumber(ls, "multipleOf");
    schema.exclusiveMinimumLimit = optNumber(ls, "exclusiveMinimum");
    schema.exclusiveMaximumLimit = optNumber(ls, "exclusiveMaximum");
    return schema;
  }

  private ArraySchema buildArraySchema(Ls ls, boolean requiresArray) {
    JsonNode node = ls.node;
    ArraySchema schema = new ArraySchema();
    schema.requiresArray = requiresArray;
    schema.minItems = optInteger(ls, "minItems");
    schema.maxItems = optInteger(ls, "maxItems");
    if (node.has("uniqueItems")) {
      schema.uniqueItems = requireBoolean(ls, "uniqueItems");
    }
    if (node.has("additionalItems")) {
      JsonNode additional = node.get("additionalItems");
      if (additional.isBoolean()) {
        schema.additionalItems = additional.booleanValue();
      } else if (additional.isObject()) {
        schema.schemaOfAdditionalItems = loadChild(ls.child("additionalItems"));
      } else {
        throw new SchemaException(ls.location + ": invalid additionalItems");
      }
    }
    if (node.has("items")) {
      JsonNode items = node.get("items");
      if (items.isObject() || items.isBoolean()) {
        schema.allItemSchema = loadChild(ls.child("items"));
      } else if (items.isArray()) {
        Ls itemsLs = ls.child("items");
        List<Schema> tuple = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
          tuple.add(loadChild(itemsLs.child(String.valueOf(i))));
        }
        schema.itemSchemas = tuple;
      } else {
        throw new SchemaException(ls.location + ": invalid items");
      }
    }
    if (node.has("contains")) {
      schema.containedItemSchema = loadChild(ls.child("contains"));
    }
    return schema;
  }

  private ObjectSchema buildObjectSchema(Ls ls, boolean requiresObject) {
    JsonNode node = ls.node;
    ObjectSchema schema = new ObjectSchema();
    schema.requiresObject = requiresObject;
    schema.minProperties = optInteger(ls, "minProperties");
    schema.maxProperties = optInteger(ls, "maxProperties");
    if (node.has("properties")) {
      Ls propertiesLs = ls.child("properties");
      JsonNode properties = requireObject(propertiesLs);
      for (String key : schemaOrderedKeys(properties)) {
        if (!key.equals(ID) || properties.get(key).isObject()) {
          schema.propertySchemas.put(key, loadChild(propertiesLs.child(key)));
        }
      }
    }
    if (node.has("additionalProperties")) {
      JsonNode additional = node.get("additionalProperties");
      if (additional.isBoolean()) {
        schema.additionalProperties = additional.booleanValue();
      } else if (additional.isObject()) {
        schema.schemaOfAdditionalProperties = loadChild(ls.child("additionalProperties"));
      } else {
        throw new SchemaException(ls.location + ": invalid additionalProperties");
      }
    }
    if (node.has("required")) {
      JsonNode required = requireArray(ls.child("required"));
      for (JsonNode name : required) {
        if (!name.isString()) {
          throw new SchemaException(ls.location + ": required items must be strings");
        }
        schema.requiredProperties.add(name.asString());
      }
    }
    if (node.has("patternProperties")) {
      Ls patternsLs = ls.child("patternProperties");
      JsonNode patterns = requireObject(patternsLs);
      for (String pattern : schemaOrderedKeys(patterns)) {
        Schema patternSchema = loadChild(patternsLs.child(pattern));
        schema.patternProperties.put(Pattern.compile(pattern), patternSchema);
      }
    }
    if (node.has("dependencies")) {
      Ls depsLs = ls.child("dependencies");
      JsonNode deps = requireObject(depsLs);
      for (String ifPresent : schemaOrderedKeys(deps)) {
        JsonNode dep = deps.get(ifPresent);
        if (dep.isObject() || dep.isBoolean()) {
          schema.schemaDependencies.put(ifPresent, loadChild(depsLs.child(ifPresent)));
        } else if (dep.isArray()) {
          for (JsonNode mustBePresent : dep) {
            schema.propertyDependencies.computeIfAbsent(ifPresent, k -> new HashSet<>())
                .add(mustBePresent.asString());
          }
        } else {
          throw new SchemaException(ls.location + ": invalid dependencies");
        }
      }
    }
    if (node.has("propertyNames")) {
      schema.propertyNameSchema = loadChild(ls.child("propertyNames"));
    }
    return schema;
  }

  // ---------------------------------------------------------------------------------------------
  // references
  // ---------------------------------------------------------------------------------------------

  private Schema lookupReference(Ls ls, String relPointer) {
    String absPointer = resolve(ls.id, relPointer).toString();
    Knot existing = pointerSchemas.get(absPointer);
    if (existing != null) {
      return existing.initReference(absPointer);
    }
    Ls byId = findById(ls.rootJson, absPointer, ls);
    if (byId != null) {
      return createReferenceSchema(relPointer, absPointer, byId);
    }
    if (relPointer.startsWith("#")) {
      return createReferenceSchema(relPointer, absPointer, queryDocument(documentLs(ls), relPointer));
    }
    if (absPointer.startsWith("#")) {
      return createReferenceSchema(relPointer, absPointer, queryDocument(documentLs(ls), absPointer));
    }

    Knot knot = new Knot();
    ReferenceSchema ref = knot.initReference(relPointer);
    pointerSchemas.put(absPointer, knot);

    int hash = absPointer.indexOf('#');
    String toBeQueried = hash == -1 ? absPointer : absPointer.substring(0, hash);
    String fragment = hash == -1 ? "" : absPointer.substring(hash);
    URI documentUri = toUri(toBeQueried);
    JsonNode document = readDocument(toBeQueried);
    Ls docLs = new Ls(document, document, documentUri,
        new Location(documentUri, Collections.emptyList()));
    Ls result = fragment.isEmpty() ? docLs : queryDocument(docLs, fragment);

    Ls childLs = new Ls(result.node, document, toUri(toBeQueried), result.location);
    knot.resolveWith(load(childLs));
    return ref;
  }

  private Schema createReferenceSchema(String relPointer, String absPointer, Ls referenced) {
    Knot knot = new Knot();
    ReferenceSchema ref = knot.initReference(relPointer);
    pointerSchemas.put(absPointer, knot);
    knot.resolveWith(load(referenced));
    return ref;
  }

  /**
   * Loading state of the document root containing the current value.
   */
  private Ls documentLs(Ls ls) {
    if (ls.rootJson == schemaJson) {
      return new Ls(schemaJson, schemaJson, resolutionScope,
          new Location(resolutionScope, Collections.emptyList()));
    }
    URI documentUri = documentUriOf(ls);
    return new Ls(ls.rootJson, ls.rootJson, documentUri,
        new Location(documentUri, Collections.emptyList()));
  }

  private static URI documentUriOf(Ls ls) {
    return ls.location.root;
  }

  private Ls queryDocument(Ls document, String fragment) {
    if (fragment.isEmpty()) {
      return document;
    }
    Ls byId = findById(document.node, fragment, document);
    if (byId != null) {
      return byId;
    }
    String[] path = fragment.split("/");
    if (path.length == 0 || !path[0].startsWith("#")) {
      throw new IllegalArgumentException("JSON pointers must start with a '#'");
    }
    Ls current = document;
    for (int i = 1; i < path.length; i++) {
      current = current.child(unescapePointerToken(path[i]));
    }
    return current;
  }

  /**
   * Finds a sub-schema of the document whose raw {@code $id} equals the given value.
   */
  private Ls findById(JsonNode document, String id, Ls anyLsOfDocument) {
    if (!containsId(document, id)) {
      return null;
    }
    Ls documentLs = documentLs(anyLsOfDocument);
    return findById(documentLs, id);
  }

  private static boolean containsId(JsonNode node, String id) {
    if (node.isObject()) {
      JsonNode value = node.get(ID);
      if (value != null && value.isString() && value.asString().equals(id)) {
        return true;
      }
      for (JsonNode child : node.values()) {
        if (containsId(child, id)) {
          return true;
        }
      }
    } else if (node.isArray()) {
      for (JsonNode child : node) {
        if (containsId(child, id)) {
          return true;
        }
      }
    }
    return false;
  }

  private static Ls findById(Ls ls, String id) {
    JsonNode node = ls.node;
    if (node.isObject()) {
      JsonNode value = node.get(ID);
      Ls found = null;
      if (value != null && value.isString() && value.asString().equals(id)) {
        found = ls;
      }
      for (String key : schemaOrderedKeys(node)) {
        Ls inChild = findById(ls.child(key), id);
        if (inChild != null) {
          found = inChild;
        }
      }
      return found;
    } else if (node.isArray()) {
      Ls found = null;
      for (int i = 0; i < node.size(); i++) {
        Ls inChild = findById(ls.child(String.valueOf(i)), id);
        if (inChild != null) {
          found = inChild;
        }
      }
      return found;
    }
    return null;
  }

  private static String unescapePointerToken(String token) {
    try {
      return URLDecoder.decode(token, "utf-8").replace("~1", "/").replace("~0", "~")
          .replace("\\\"", "\"").replace("\\\\", "\\");
    } catch (UnsupportedEncodingException e) {
      throw new IllegalStateException(e);
    }
  }

  private JsonNode readDocument(String uri) {
    if (!uri.startsWith(CLASSPATH_SCHEME)) {
      throw new SchemaException("unsupported schema location: " + uri);
    }
    String resource = uri.substring(CLASSPATH_SCHEME.length());
    if (resource.startsWith("/")) {
      resource = resource.substring(1);
    }
    try (InputStream in = classLoader.getResourceAsStream(resource)) {
      if (in == null) {
        throw new SchemaException("schema not found: " + uri);
      }
      return RdapJson.MAPPER.readTree(in);
    } catch (IOException e) {
      throw new SchemaException("cannot read schema " + uri + ": " + e.getMessage());
    }
  }

  // ---------------------------------------------------------------------------------------------
  // helpers
  // ---------------------------------------------------------------------------------------------

  static URI resolve(URI parentScope, String segment) {
    try {
      if (parentScope == null) {
        return new URI(segment);
      }
      return new URI(parentScope.toString()).resolve(segment);
    } catch (URISyntaxException e) {
      throw new SchemaException(e.getMessage());
    }
  }

  private static URI toUri(String uri) {
    try {
      return new URI(uri);
    } catch (URISyntaxException e) {
      throw new SchemaException(e.getMessage());
    }
  }

  /**
   * Keys of a schema object in the iteration order the legacy loader used: the keys of a
   * {@code new HashMap<>(size)} filled in the legacy JSON object order.
   */
  static Set<String> schemaOrderedKeys(JsonNode object) {
    return schemaOrderedMap(object).keySet();
  }

  private static Map<String, Object> schemaOrderedMap(JsonNode object) {
    Map<String, Object> map = new HashMap<>(object.size());
    for (String key : RdapJson.legacyKeys(object)) {
      map.put(key, JsonValues.toJava(object.get(key)));
    }
    return map;
  }

  private static String consumeString(JsonNode node, String key, Set<String> consumed) {
    if (!node.has(key) || consumed.contains(key)) {
      return null;
    }
    consumed.add(key);
    JsonNode value = node.get(key);
    if (!value.isString()) {
      throw new SchemaException("[" + key + "] must be a string");
    }
    return value.asString();
  }

  private static void consumeIfPresent(JsonNode node, String key, Set<String> consumed) {
    if (node.has(key)) {
      consumed.add(key);
    }
  }

  private static JsonNode requireArray(Ls ls) {
    if (!ls.node.isArray()) {
      throw new SchemaException(ls.location + ": expected type: JsonArray");
    }
    return ls.node;
  }

  private static JsonNode requireObject(Ls ls) {
    if (!ls.node.isObject()) {
      throw new SchemaException(ls.location + ": expected type: JsonObject");
    }
    return ls.node;
  }

  private static String requireString(Ls ls, String key) {
    JsonNode value = ls.node.get(key);
    if (!value.isString()) {
      throw new SchemaException(ls.location + ": [" + key + "] must be a string");
    }
    return value.asString();
  }

  private static boolean requireBoolean(Ls ls, String key) {
    JsonNode value = ls.node.get(key);
    if (!value.isBoolean()) {
      throw new SchemaException(ls.location + ": [" + key + "] must be a boolean");
    }
    return value.booleanValue();
  }

  private static Integer optInteger(Ls ls, String key) {
    JsonNode value = ls.node.get(key);
    if (value == null) {
      return null;
    }
    if (!value.isIntegralNumber()) {
      throw new SchemaException(ls.location + ": [" + key + "] must be an integer");
    }
    return value.intValue();
  }

  private static Number optNumber(Ls ls, String key) {
    JsonNode value = ls.node.get(key);
    if (value == null) {
      return null;
    }
    if (!value.isNumber()) {
      throw new SchemaException(ls.location + ": [" + key + "] must be a number");
    }
    return value.numberValue();
  }

  /**
   * Draft-07 built-in format validators.
   */
  static Map<String, FormatValidator> defaultFormatValidators() {
    Map<String, FormatValidator> formats = new HashMap<>();
    formats.put("date-time", new DateTimeFormatValidator());
    formats.put("email", new EmailFormatValidator());
    formats.put("uri", new URIFormatValidator(false));
    formats.put("date", new DateFormatValidator());
    formats.put("time", new TimeFormatValidator());
    formats.put("ipv4", new IPV4Validator());
    formats.put("ipv6", new IPV6Validator());
    return formats;
  }

  /**
   * Builder of {@link SchemaLoader}.
   */
  public static final class Builder {

    private JsonNode schemaJson;
    private URI resolutionScope;
    private final Map<String, FormatValidator> formatValidators = defaultFormatValidators();
    private ClassLoader classLoader = SchemaLoader.class.getClassLoader();
    private boolean enableNetworknt = true;

    private Builder() {
    }

    public Builder schemaJson(JsonNode schemaJson) {
      this.schemaJson = schemaJson;
      return this;
    }

    public Builder resolutionScope(String resolutionScope) {
      this.resolutionScope = toUri(resolutionScope);
      return this;
    }

    public Builder addFormatValidator(FormatValidator formatValidator) {
      this.formatValidators.put(formatValidator.formatName(), formatValidator);
      return this;
    }

    public Builder classLoader(ClassLoader classLoader) {
      this.classLoader = classLoader;
      return this;
    }

    /**
     * Disables the networknt fast path; every validation then goes through the legacy compatible
     * violation walker. Mostly useful for tests.
     */
    public Builder disableNetworknt() {
      this.enableNetworknt = false;
      return this;
    }

    public SchemaLoader build() {
      if (schemaJson == null) {
        throw new IllegalStateException("schemaJson is required");
      }
      return new SchemaLoader(this);
    }
  }
}
