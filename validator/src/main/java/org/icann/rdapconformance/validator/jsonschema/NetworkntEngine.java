package org.icann.rdapconformance.validator.jsonschema;

import com.networknt.schema.ExecutionContext;
import com.networknt.schema.OutputFormat;
import com.networknt.schema.SchemaContext;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.dialect.Dialect;
import com.networknt.schema.dialect.Dialects;
import com.networknt.schema.format.Format;
import com.networknt.schema.keyword.Keyword;
import com.networknt.schema.keyword.KeywordValidator;
import com.networknt.schema.keyword.NonValidationKeyword;
import com.networknt.schema.keyword.TypeValidator;
import com.networknt.schema.path.NodePath;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import org.icann.rdapconformance.validator.json.RdapJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Validation verdict computed by the networknt json-schema-validator (draft-07).
 *
 * <p>The dialect is configured to match the RDAP conformance semantics: every {@code format} is
 * asserted with the RDAP format validators, custom keywords ({@code errorCode},
 * {@code validationName}...) are ignored and {@code integer} only accepts integral JSON numbers.
 */
final class NetworkntEngine {

  private static final String CLASSPATH_SCHEME = "classpath://";
  /**
   * Internal IRI scheme for the engine: networknt reads {@code classpath:} IRIs itself, bypassing
   * the loader that strips {@code $id}, so classpath documents are served under this scheme.
   */
  private static final String ENGINE_SCHEME = "rdap-schema://";
  private static final SchemaRegistryConfig CONFIG = SchemaRegistryConfig.builder()
      .formatAssertionsEnabled(true)
      .build();

  private final com.networknt.schema.Schema schema;

  private NetworkntEngine(com.networknt.schema.Schema schema) {
    this.schema = schema;
  }

  static NetworkntEngine create(JsonNode schemaJson, String resolutionScope,
      Map<String, FormatValidator> formatValidators, ClassLoader classLoader) {
    Dialect.Builder dialect = Dialect.builder(Dialects.getDraft7())
        .unknownKeywordFactory((keyword, context) -> new NonValidationKeyword(keyword))
        .keyword(new NonValidationKeyword("id"))
        .keyword(new StrictTypeKeyword());
    formatValidators.forEach((name, validator) -> dialect.format(new RdapFormat(name, validator)));
    dialect.format(new RdapFormat("image", FormatValidator.NONE));
    dialect.format(new RdapFormat("idn-email", FormatValidator.NONE));

    SchemaRegistry registry = SchemaRegistry.withDefaultDialect(dialect.build(),
        builder -> builder
            .schemas(iri -> loadClasspathSchema(iri, classLoader))
            .schemaRegistryConfig(CONFIG));
    JsonNode stripped = stripIdentifiers(schemaJson.deepCopy());
    String scope = resolutionScope.startsWith(CLASSPATH_SCHEME)
        ? ENGINE_SCHEME + resolutionScope.substring(CLASSPATH_SCHEME.length())
        : resolutionScope;
    String location = scope.endsWith("/")
        ? scope + "__root__.json"
        : scope;
    return new NetworkntEngine(registry.getSchema(SchemaLocation.of(location), stripped));
  }

  boolean isValid(JsonNode subject) {
    return Boolean.TRUE.equals(schema.validate(subject, OutputFormat.BOOLEAN));
  }

  private static String loadClasspathSchema(String iri, ClassLoader classLoader) {
    if (iri == null || !iri.startsWith(ENGINE_SCHEME)) {
      return null;
    }
    String resource = iri.substring(ENGINE_SCHEME.length());
    if (resource.startsWith("/")) {
      resource = resource.substring(1);
    }
    try (InputStream in = classLoader.getResourceAsStream(resource)) {
      if (in == null) {
        return null;
      }
      return stripIdentifiers(RdapJson.MAPPER.readTree(in)).toString();
    } catch (IOException e) {
      throw new SchemaException("cannot read schema " + iri + ": " + e.getMessage());
    }
  }

  /**
   * Removes the {@code $id} (except plain-name {@code #anchor}s) and {@code $schema} identifiers: references are resolved against the
   * document location (as the RDAP schemas were authored for) and the draft-07 dialect is used.
   */
  static JsonNode stripIdentifiers(JsonNode node) {
    if (node.isObject()) {
      ObjectNode object = (ObjectNode) node;
      if (object.has("$id") && object.get("$id").isString()
          && !object.get("$id").asString().startsWith("#")) {
        object.remove("$id");
      }
      if (object.has("$schema") && object.get("$schema").isString()) {
        object.remove("$schema");
      }
      object.values().forEach(NetworkntEngine::stripIdentifiers);
    } else if (node.isArray()) {
      node.values().forEach(NetworkntEngine::stripIdentifiers);
    }
    return node;
  }

  /**
   * {@code format} backed by an RDAP {@link FormatValidator}.
   */
  private static final class RdapFormat implements Format {

    private final String name;
    private final FormatValidator validator;

    RdapFormat(String name, FormatValidator validator) {
      this.name = name;
      this.validator = validator;
    }

    @Override
    public String getName() {
      return name;
    }

    @Override
    public boolean matches(ExecutionContext executionContext, String value) {
      return validator.validate(value).isEmpty();
    }
  }

  /**
   * {@code type} keyword where {@code integer} only matches integral JSON numbers (e.g. 1.0 is
   * a number, not an integer).
   */
  private static final class StrictTypeKeyword implements Keyword {

    @Override
    public String getValue() {
      return "type";
    }

    @Override
    public KeywordValidator newValidator(SchemaLocation schemaLocation, JsonNode schemaNode,
        com.networknt.schema.Schema parentSchema, SchemaContext schemaContext) {
      return new StrictTypeValidator(schemaLocation, schemaNode, parentSchema, schemaContext);
    }
  }

  private static final class StrictTypeValidator extends TypeValidator {

    private final JsonNode types;

    StrictTypeValidator(SchemaLocation schemaLocation, JsonNode schemaNode,
        com.networknt.schema.Schema parentSchema, SchemaContext schemaContext) {
      super(schemaLocation, schemaNode, parentSchema, schemaContext);
      this.types = schemaNode;
    }

    @Override
    public boolean equalsToSchemaType(JsonNode node, ExecutionContext executionContext) {
      if (types.isArray()) {
        for (JsonNode type : types) {
          if (matches(type.asString(), node)) {
            return true;
          }
        }
        return false;
      }
      return matches(types.asString(), node);
    }

    @Override
    public void validate(ExecutionContext executionContext, JsonNode node, JsonNode rootNode,
        NodePath instanceLocation) {
      if (!equalsToSchemaType(node, executionContext)) {
        executionContext.addError(error().instanceNode(node).instanceLocation(instanceLocation)
            .evaluationPath(executionContext.getEvaluationPath())
            .locale(executionContext.getExecutionConfig().getLocale())
            .arguments(node.getNodeType().toString(), types.toString()).build());
      }
    }

    private static boolean matches(String type, JsonNode node) {
      switch (type) {
        case "string":
          return node.isString();
        case "integer":
          return node.isIntegralNumber();
        case "number":
          return node.isNumber();
        case "boolean":
          return node.isBoolean();
        case "null":
          return node.isNull();
        case "array":
          return node.isArray();
        case "object":
          return node.isObject();
        default:
          return false;
      }
    }
  }
}
