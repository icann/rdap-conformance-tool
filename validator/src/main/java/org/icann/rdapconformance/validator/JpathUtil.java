package org.icann.rdapconformance.validator;

import static com.jayway.jsonpath.JsonPath.using;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.ParseContext;
import com.jayway.jsonpath.spi.json.Jackson3JsonNodeJsonProvider;
import com.jayway.jsonpath.spi.json.JsonProvider;
import com.jayway.jsonpath.spi.mapper.Jackson3MappingProvider;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import java.util.stream.StreamSupport;
import java.util.stream.Collectors;
import org.icann.rdapconformance.validator.schema.JsonPointers;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class JpathUtil {
  private static final Logger logger = LoggerFactory.getLogger(JpathUtil.class);

  /**
   * Jackson 3 tree provider with json-smart (java.util.List) array semantics: an out-of-range
   * index must throw so JsonPath skips the path instead of reporting a match on a missing item.
   */
  private static final JsonProvider JSON_PROVIDER = new Jackson3JsonNodeJsonProvider() {
    @Override
    public Object getArrayIndex(Object obj, int idx) {
      int length = length(obj);
      if (idx < 0 || idx >= length) {
        throw new IndexOutOfBoundsException("Index " + idx + " out of bounds for length " + length);
      }
      return super.getArrayIndex(obj, idx);
    }
  };
  private static final Configuration JSON_PATH_CONFIG = Configuration.builder()
      .jsonProvider(JSON_PROVIDER)
      .mappingProvider(new Jackson3MappingProvider())
      .options(Option.AS_PATH_LIST, Option.SUPPRESS_EXCEPTIONS)
      .build();

  private final ParseContext parseContext;

  public JpathUtil() {
    parseContext = using(JSON_PATH_CONFIG);
  }

  public boolean exists(JSONObject jsonObject, String jpath) {
    return exists(jsonObject.toString(), jpath);
  }

  public boolean exists(JsonNode json, String jpath) {
    return !getPointerFromJPath(json, jpath).isEmpty();
  }

  public boolean exists(String json, String jpath) {
    return !getPointerFromJPath(json, jpath).isEmpty();
  }

  public Set<String> getPointerFromJPath(JSONObject jsonObject, String jpath) {
    return getPointerFromJPath(jsonObject.toString(), jpath);
  }

  public Set<String> getPointerFromJPath(JsonNode json, String jpath) {
    return toPointers(parseContext.parse((Object) json).read(jpath));
  }

  public Set<String> getPointerFromJPath(String json, String jpath) {
    return toPointers(parseContext.parse(json).read(jpath));
  }

  private static Set<String> toPointers(Object jpaths) {
    if (jpaths == null) {
      return Set.of();
    }
    return StreamSupport.stream(JSON_PROVIDER.toIterable(jpaths).spliterator(), false)
        .map(p -> String.valueOf(JSON_PROVIDER.unwrap(p)))
        .map(JsonPointers::fromJpath)
        .collect(Collectors.toSet());
  }

  /**
   * This is meant to check the syntax error of jsonPath only.
   *
   * TODO: JsonPath.compile(path) is being used to change if a given jsonpath is valid.
   * But some invalid path will pass this check. Might need to revisit to find a more accurate way
   * to do the validation. As of June 2025, it seems that there is no easy perfect way on the market.
   */
  public boolean isValidJsonPath(String jsonPath) {
    try {
      JsonPath.compile(jsonPath);
    } catch (Exception e) {
      logger.debug("Invalid JSON path: {} with error: {}", jsonPath, e.getMessage());
      return false;
    }

    return true;
  }
}
