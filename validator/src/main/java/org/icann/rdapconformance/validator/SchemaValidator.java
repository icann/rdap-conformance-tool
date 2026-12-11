package org.icann.rdapconformance.validator;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.icann.rdapconformance.validator.jsonschema.Schema;
import org.icann.rdapconformance.validator.jsonschema.ValidationException;
import org.icann.rdapconformance.validator.jsonschema.SchemaLoader;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.workflow.JsonCacheUtil;
import tools.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.icann.rdapconformance.validator.customvalidator.DatasetValidator;
import org.icann.rdapconformance.validator.customvalidator.HostNameInUriFormatValidator;
import org.icann.rdapconformance.validator.customvalidator.IdnHostNameFormatValidator;
import org.icann.rdapconformance.validator.customvalidator.Ipv4FormatValidator;
import org.icann.rdapconformance.validator.customvalidator.Ipv6FormatValidator;
import org.icann.rdapconformance.validator.customvalidator.RdapExtensionsFormatValidator;
import org.icann.rdapconformance.validator.exception.ValidationExceptionNode;
import org.icann.rdapconformance.validator.exception.parser.ExceptionParser;
import org.icann.rdapconformance.validator.jcard.VcardArrayGeneralValidation;
import org.icann.rdapconformance.validator.schema.SchemaNode;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.EventActionJsonValues;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.Ipv4AddressSpace;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.Ipv6AddressSpace;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.LinkRelations;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.MediaTypes;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.NoticeAndRemarkJsonValues;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RDAPExtensions;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RedactedExpressionLanguageJsonValues;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RedactedNameJsonValues;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RoleJsonValues;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.SpecialIPv4Addresses;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.SpecialIPv6Addresses;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.StatusJsonValues;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.VariantRelationJsonValues;

public class SchemaValidator {

  private static final Logger logger = LoggerFactory.getLogger(SchemaValidator.class);
  private static final Pattern duplicateKeys = Pattern.compile("Duplicate (?:key|Object property) \"(.+)\"\\s+at");
  // Cache for compiled patterns to avoid repeated compilation of the same key patterns
  private static final java.util.concurrent.ConcurrentHashMap<String, Pattern> keyPatternCache = new java.util.concurrent.ConcurrentHashMap<>();
  private final JpathUtil jpathUtil;
  private JsonNode schemaObject;
  private Schema schema;
  private RDAPValidatorResults results;
  private SchemaNode schemaRootNode;
  private QueryContext queryContext;

  public SchemaValidator(String schemaName, RDAPValidatorResults results,
                        RDAPDatasetService datasetService) {
      this.jpathUtil = new JpathUtil();
    this.init(getSchema(schemaName, "json-schema/", getClass().getClassLoader(), datasetService),
        results, null);
  }

  public SchemaValidator(String schemaName, RDAPValidatorResults results,
                        RDAPDatasetService datasetService, QueryContext queryContext) {
      this.jpathUtil = new JpathUtil();
    this.init(getSchema(schemaName, "json-schema/", getClass().getClassLoader(), datasetService),
        results, queryContext);
  }

  public SchemaValidator(Schema schema, RDAPValidatorResults results) {
    this.jpathUtil = new JpathUtil();
    this.init(schema, results, null);
  }

  public SchemaValidator(Schema schema, RDAPValidatorResults results, QueryContext queryContext) {
    this.jpathUtil = new JpathUtil();
    this.init(schema, results, queryContext);
  }

  private void init(Schema schema, RDAPValidatorResults results, QueryContext queryContext) {
    this.schema = schema;
    this.schemaRootNode = SchemaNode.create(null, this.schema);
    this.schemaObject = RdapJson.parse(schema.toString());
    this.results = results;
    this.queryContext = queryContext;
  }

  public static Schema getSchema(
      String name,
      String scope,
      ClassLoader classLoader,
      RDAPDatasetService ds) {
    Ipv4FormatValidator ipv4FormatValidator = new Ipv4FormatValidator(ds.get(Ipv4AddressSpace.class),
        ds.get(SpecialIPv4Addresses.class));
    Ipv6FormatValidator ipv6FormatValidator = new Ipv6FormatValidator(ds.get(Ipv6AddressSpace.class),
        ds.get(SpecialIPv6Addresses.class));

    RdapExtensionsFormatValidator rdapExtensionsFormatValidator =
        new RdapExtensionsFormatValidator(ds.get(RDAPExtensions.class));
    JsonNode jsonSchema;
    try (java.io.InputStream in = Objects.requireNonNull(
        classLoader.getResourceAsStream(scope + name))) {
      jsonSchema = RdapJson.MAPPER.readTree(in);
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
    SchemaLoader.Builder schemaLoader = SchemaLoader.builder()
        .classLoader(classLoader)
        .schemaJson(jsonSchema)
        .resolutionScope("classpath://" + scope)
        .addFormatValidator(new IdnHostNameFormatValidator())
        .addFormatValidator(ipv4FormatValidator)
        .addFormatValidator(
            new HostNameInUriFormatValidator(ipv4FormatValidator, ipv6FormatValidator))
        .addFormatValidator(ipv6FormatValidator)
        .addFormatValidator(rdapExtensionsFormatValidator)
        .addFormatValidator(
            new DatasetValidator(ds.get(LinkRelations.class), "linkRelations"))
        .addFormatValidator(
            new DatasetValidator(ds.get(MediaTypes.class), "mediaTypes"))
        .addFormatValidator(
            new DatasetValidator(ds.get(NoticeAndRemarkJsonValues.class), "noticeAndRemark"))
        .addFormatValidator(
            new DatasetValidator(ds.get(EventActionJsonValues.class), "eventAction"))
        .addFormatValidator(
            new DatasetValidator(ds.get(StatusJsonValues.class), "status"))
        .addFormatValidator(
            new DatasetValidator(ds.get(RedactedExpressionLanguageJsonValues.class), "redactedExpressionLanguage"))
        .addFormatValidator(
            new DatasetValidator(ds.get(RedactedNameJsonValues.class), "redactedName"))
        .addFormatValidator(
            new DatasetValidator(ds.get(VariantRelationJsonValues.class), "variantRelation"))
        .addFormatValidator(
            new DatasetValidator(ds.get(RoleJsonValues.class), "role"))
        ;

    return schemaLoader.build().load();
  }

  public Schema getSchema() {
    return schema;
  }

  public boolean validate(String content) {
    int startingCount = results.getResultCount();
    results.addGroups(schemaRootNode.findAllValuesOf("validationName"));

    JsonNode jsonObject;
    try {
      // Use cached JSON parsing to avoid repeated parsing of the same content
      jsonObject = JsonCacheUtil.getCachedJsonNode(content);
      if (!jsonObject.isObject()) {
        throw new IllegalArgumentException("A JSONObject text must begin with '{'");
      }
    } catch (Exception e) {
      RDAPValidationResult result = parseJsonException(String.valueOf(e.getMessage()), content);
      results.add(result);
      return false;
    }

    try {
      schema.validate(jsonObject);
    } catch (ValidationException e) {
      parseException(e, jsonObject);
    }

    try {
      verifyUnicityOfEventAction("events", -10912, jsonObject);
      verifyUnicityOfEventAction("asEventActor", -11310, jsonObject);

      if (content.contains("\"vcardArray\"")) {
        logger.info("Validating: vcardArrayGeneralValidation");
        new VcardArrayGeneralValidation(RdapJson.toLegacyString(jsonObject), results, queryContext).validate();
      }

      if (content.contains("\"notices\"")) {
        logger.info("Validating: noticesTopMostValidation");
        new NoticesTopMostValidation(RdapJson.toLegacyString(jsonObject), results, schemaRootNode, queryContext).validate();
      }
    } catch (Exception e) {
      logger.debug("Exception during schema validation. This is likely caused by a schema deeply "
          + "non-compliant \n details", e);
    }

    int endingCount = results.getResultCount();
    // did we accrue any errors on this pass only?
    boolean isValid = endingCount == startingCount;
    return isValid;
  }


  private void verifyUnicityOfEventAction(String schemaId, int errorCode, JsonNode jsonObject) {
    Set<String> eventsJsonPointers = jpathUtil.getPointerFromJPath(jsonObject,
        "$.." + schemaId);

    for (String jsonPointer : eventsJsonPointers) {
      try {
        JsonNode events = RdapJson.query(jsonObject, jsonPointer);
        if (events == null || !events.isArray()) {
          throw new ClassCastException("not an array: " + jsonPointer);
        }
        Set<String> eventActions = new HashSet<>();
        int i = 0;
        for (JsonNode event : events) {
          String eventAction = requireString(event, "eventAction");
          if (!eventActions.add(eventAction)) {
            results.add(RDAPValidationResult.builder()
                .code(errorCode)
                .value(jsonPointer + "/" + i + "/eventAction:" + eventAction)
                .message("An eventAction value exists more than once within the events array.")
                .build(queryContext));
            // and add also corresponding group test validation error:
            ExceptionParser
                .validateGroupTest(jsonPointer + "/" + i + "/eventAction", jsonObject, results,
                    schema, this.queryContext);
          }
          i++;
        }
      } catch (Exception e) {
        logger.debug("Exception during evaluation of eventAction String: {} \n\n details: {}",
            RdapJson.valueToString(RdapJson.query(jsonObject, jsonPointer)), e);
      }
    }
  }

  private static String requireString(JsonNode object, String key) {
    if (object == null || !object.isObject()) {
      throw new ClassCastException("not an object");
    }
    JsonNode value = object.get(key);
    if (value == null || !value.isString()) {
      throw new IllegalStateException("JSONObject[\"" + key + "\"] is not a string.");
    }
    return value.asString();
  }

  private RDAPValidationResult parseJsonException(String errorMessage, String content) {
    Matcher duplicateKeysMatcher = duplicateKeys.matcher(errorMessage);
    if (duplicateKeysMatcher.find()) {
      String key = duplicateKeysMatcher.group(1);
      // Use cached pattern compilation for better performance
      String patternString = key + "\":\\s*\"(.*?)\",";
      Pattern keyPattern = keyPatternCache.computeIfAbsent(patternString, Pattern::compile);
      Matcher valueMatcher = keyPattern.matcher(content);
      String value = "...";
      if (valueMatcher.find()) {
        value = valueMatcher.group(1).trim();
      }

      // limitation: here we search for the first key matching the one flag as duplicated, we don't
      // know if it is the right one since the same key can be at multiple places in the hierarchy.
      return RDAPValidationResult.builder()
          .code(ExceptionParser.parseErrorCode(() -> schemaRootNode.searchBottomMostErrorCode(key,
              "duplicateKeys")))
          .value(key + ":" + value)
          .message("The name in the name/value pair of a link structure was found more than once.")
          .build(queryContext);
    }

    return RDAPValidationResult.builder()
        .code(getErrorCode("structureInvalid"))
        .value(content)
        .message("The " + schema.getTitle() + " structure is not syntactically valid.")
        .build(queryContext);
  }

  private void parseException(ValidationException e, JsonNode jsonObject) {
    List<ExceptionParser> exceptionParsers = ExceptionParser.createParsers(e, schema, jsonObject,
        results, queryContext);
    for (ExceptionParser exceptionParser : exceptionParsers) {
      exceptionParser.parse();
    }

    List<ValidationExceptionNode> validationExceptions =
        new ValidationExceptionNode(null, e).getAllExceptions();
    for (ValidationExceptionNode validationException : validationExceptions) {
      if (exceptionParsers.stream()
          .noneMatch(exceptionParser -> exceptionParser.matches(validationException))) {
        logger.debug(
            "We found this error with no exception parser {}", validationException.getMessage());
      }
    }
  }

  private int getErrorCode(String validationName) {
    return schemaObject.get(validationName).intValue();
  }

  public SchemaNode getSchemaRootNode() {
    return schemaRootNode;
  }
}
