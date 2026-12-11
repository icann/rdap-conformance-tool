package org.icann.rdapconformance.validator.workflow.profile;

import static org.icann.rdapconformance.validator.schemavalidator.SchemaValidatorTest.getResource;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import net.minidev.json.JSONArray;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock;
import org.icann.rdapconformance.validator.util.FixturesGenerator;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

public abstract class ProfileJsonValidationTestBase extends ProfileValidationTestBase {

  protected final String validJsonResourcePath;
  protected final String testGroupName;
  protected ObjectNode jsonObject;
  protected String rdapContent;
  protected RDAPDatasetService datasets;
  protected String validationName;

  public ProfileJsonValidationTestBase(
      String validJsonResourcePath,
      String testGroupName) {
    this.validJsonResourcePath = validJsonResourcePath;
    this.testGroupName = testGroupName;
  }

  @BeforeEach
  public void setUp() throws IOException {
    super.setUp();
    datasets = new RDAPDatasetServiceMock();
    datasets.download(true);
    rdapContent = getResource(validJsonResourcePath);
    jsonObject = RdapJson.parseObject(rdapContent);

    // Update QueryContext with actual JSON data for more realistic testing
    queryContext = QueryContext.forTesting(rdapContent, results, config, datasets);
  }

  protected void updateQueryContextJsonData() {
    // Update QueryContext with current modified JSON data
    if (queryContext != null && jsonObject != null) {
      queryContext.setRdapResponseData(RdapJson.toLegacyString(jsonObject));
    }
  }

  public <T> T getValue(String jpath) {
    return JsonPath
        .read(RdapJson.toLegacyString(jsonObject), jpath);
  }

  public void putValue(String jpath, String key, Object value) {
    rdapContent = JsonPath
        .parse(RdapJson.toLegacyString(jsonObject))
        .put(jpath, key, plain(value))
        .jsonString();
    jsonObject = RdapJson.parseObject(rdapContent);
  }

  public void addValue(String jpath, Object value) {
    JSONArray array = getValue(jpath);
    array.add(plain(value));
    rdapContent = JsonPath
        .parse(RdapJson.toLegacyString(jsonObject))
        .set(jpath, array)
        .jsonString();
    jsonObject = RdapJson.parseObject(rdapContent);
  }

  public void replaceValue(String jpath, Object value) {
    rdapContent = JsonPath
        .parse(RdapJson.toLegacyString(jsonObject))
        .set(jpath, plain(value))
        .jsonString();
    jsonObject = RdapJson.parseObject(rdapContent);
  }

  private static Object plain(Object value) {
    if (value instanceof JsonNode node) {
      return RdapJson.toJava(node);
    }
    if (value instanceof java.util.List<?> list) {
      java.util.List<Object> copy = new java.util.ArrayList<>();
      list.forEach(item -> copy.add(plain(item)));
      return copy;
    }
    if (value instanceof java.util.Map<?, ?> map) {
      java.util.Map<Object, Object> copy = new java.util.LinkedHashMap<>();
      map.forEach((k, v) -> copy.put(k, plain(v)));
      return copy;
    }
    return value;
  }

  public void removeKey(String jpath) {
    rdapContent = JsonPath
        .parse(RdapJson.toLegacyString(jsonObject))
        .delete(jpath)
        .jsonString();
    jsonObject = RdapJson.parseObject(rdapContent);
  }

  /**
   * Load a test scenario from the validation scenarios JSON file
   * @param scenariosFile The path to the scenarios JSON file relative to test resources
   * @param scenarioKey The key identifying the specific scenario to load
   */
  protected void loadScenario(String scenariosFile, String scenarioKey) throws IOException {
    String scenariosContent = getResource(scenariosFile);
    ObjectNode scenarios = RdapJson.parseObject(scenariosContent);

    if (!scenarios.has("scenarios") || !RdapJson.getObject(scenarios, "scenarios").has(scenarioKey)) {
      throw new IllegalArgumentException("Scenario '" + scenarioKey + "' not found in " + scenariosFile);
    }

    ObjectNode scenario = RdapJson.getObject(RdapJson.getObject(scenarios, "scenarios"), scenarioKey);
    ObjectNode scenarioData = RdapJson.getObject(scenario, "data");

    // Replace current jsonObject with the scenario data
    jsonObject = scenarioData.deepCopy();
    rdapContent = RdapJson.toLegacyString(jsonObject);
  }

  @AfterEach
  public void tearDown(TestInfo testResult) throws IOException {
    // Only call generate if jsonObject is not null
    if (jsonObject != null) {
      FixturesGenerator.generate(testResult.getTestClass().orElseThrow().getName(), testResult.getTestMethod().orElseThrow().getName(), jsonObject);
    }
  }
}
