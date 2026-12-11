package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpResponse;
import java.util.List;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.util.TestJson;
import org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock;
import org.icann.rdapconformance.validator.schemavalidator.SchemaValidatorTest;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/**
 * Uses a real {@link RDAPValidatorResults} (not a mock) because the nested entity schema
 * validation decides validity by the number of results accrued.
 */
public class ResponseValidationGtldProfile3EntitySearchResultsTest {

    private static final String GROUP = "gtldProfile3EntitySearchResults_Validation";
    private static final String MESSAGE = "entitySearchResults has an invalid entity.";

    private QueryContext queryContext;
    private RDAPValidatorResults results;
    private HttpResponse<String> httpResponse;
    private ObjectNode jsonObject;
    private ObjectNode validEntity;

    @BeforeEach
    public void setUp() throws IOException {
        RDAPValidatorConfiguration config = mock(RDAPValidatorConfiguration.class);
        doReturn(true).when(config).isGtldRegistrar();
        doReturn(URI.create("https://example.com/entities?fn=Example")).when(config).getUri();

        RDAPDatasetServiceMock datasets = new RDAPDatasetServiceMock();
        datasets.download(true);

        queryContext = QueryContext.forTesting(config, datasets);
        results = queryContext.getResults();
        results.clear();

        httpResponse = mock(HttpResponse.class);
        doReturn(200).when(httpResponse).statusCode();
        queryContext.setQueryType(RDAPQueryType.ENTITIES);
        queryContext.setCurrentHttpResponse(httpResponse);

        validEntity = RdapJson.parseObject(SchemaValidatorTest.getResource("/validators/entity/valid.json"));
        jsonObject = RdapJson.createObject();
        jsonObject.set("rdapConformance", TestJson.wrap(List.of("rdap_level_0", "gtldProfile3")));
        jsonObject.set("entitySearchResults", RdapJson.createArray().add(validEntity));
    }

    private boolean validate() {
        queryContext.setRdapResponseData(RdapJson.toLegacyString(jsonObject));
        return new ResponseValidationGtldProfile3EntitySearchResults(queryContext).validate();
    }

    private List<RDAPValidationResult> resultsWithCode(int code) {
        return results.getAll().stream().filter(r -> r.getCode() == code).toList();
    }

    @Test
    public void testValidate_AllEntitiesValid_Ok() {
        TestJson.array(jsonObject, "entitySearchResults").add(validEntity.deepCopy());

        assertThat(validate()).isTrue();
        assertThat(resultsWithCode(-66005)).isEmpty();
        assertThat(results.getGroupOk()).contains(GROUP);
    }

    @Test
    public void testValidate_EmptyArray_Ok() {
        jsonObject.set("entitySearchResults", RdapJson.createArray());

        assertThat(validate()).isTrue();
        assertThat(resultsWithCode(-66005)).isEmpty();
    }

    @Test
    public void testValidate_WrongObjectClassName_AddResult66005And12303() {
        ObjectNode invalid = validEntity.deepCopy().put("objectClassName", "domain");
        jsonObject.set("entitySearchResults", RdapJson.createArray().add(invalid));

        assertThat(validate()).isFalse();
        assertThat(resultsWithCode(-12303)).isNotEmpty();
        assertThat(resultsWithCode(-66005))
            .singleElement()
            .hasFieldOrPropertyWithValue("value", "#/entitySearchResults/0:" + RdapJson.toLegacyString(invalid))
            .hasFieldOrPropertyWithValue("message", MESSAGE);
        assertThat(results.getGroupErrorWarning()).contains(GROUP);
    }

    @Test
    public void testValidate_UnknownKey_AddResult66005And12301() {
        ObjectNode invalid = validEntity.deepCopy().put("unknown", "x");
        jsonObject.set("entitySearchResults", RdapJson.createArray().add(invalid));

        assertThat(validate()).isFalse();
        assertThat(resultsWithCode(-12301)).isNotEmpty();
        assertThat(resultsWithCode(-66005)).hasSize(1);
    }

    @Test
    public void testValidate_NonObjectItem_AddResult66005() {
        jsonObject.set("entitySearchResults", RdapJson.createArray().add("not-an-entity"));

        assertThat(validate()).isFalse();
        assertThat(resultsWithCode(-66005))
            .singleElement()
            .hasFieldOrPropertyWithValue("value", "#/entitySearchResults/0:not-an-entity");
    }

    @Test
    public void testValidate_OnlyInvalidEntitiesReported() {
        ObjectNode invalid = validEntity.deepCopy().put("handle", 123);
        jsonObject.set("entitySearchResults", RdapJson.createArray()
            .add(validEntity.deepCopy())
            .add(invalid)
            .add(validEntity.deepCopy()));

        assertThat(validate()).isFalse();
        assertThat(resultsWithCode(-12304)).isNotEmpty();
        assertThat(resultsWithCode(-66005))
            .singleElement()
            .hasFieldOrPropertyWithValue("value", "#/entitySearchResults/1:" + RdapJson.toLegacyString(invalid));
    }

    @Test
    public void testValidate_NotArray_SkippedCoveredBy66004() {
        jsonObject.set("entitySearchResults", RdapJson.createObject().put("objectClassName", "entity"));

        assertThat(validate()).isTrue();
        assertThat(resultsWithCode(-66005)).isEmpty();
    }

    @Test
    public void testValidate_MissingEntitySearchResults_Skipped() {
        jsonObject.remove("entitySearchResults");

        assertThat(validate()).isTrue();
        assertThat(resultsWithCode(-66005)).isEmpty();
    }

    @Test
    public void testValidate_NotEntitySearchQuery_Skipped() {
        queryContext.setQueryType(RDAPQueryType.ENTITY);
        jsonObject.set("entitySearchResults", RdapJson.createArray().add("not-an-entity"));

        assertThat(validate()).isTrue();
        assertThat(resultsWithCode(-66005)).isEmpty();
    }

    @Test
    public void testValidate_Non200Status_Skipped() {
        doReturn(404).when(httpResponse).statusCode();
        jsonObject.set("entitySearchResults", RdapJson.createArray().add("not-an-entity"));

        assertThat(validate()).isTrue();
        assertThat(resultsWithCode(-66005)).isEmpty();
    }

    @Test
    public void testValidate_NoHttpResponse_StillChecksEntities() {
        queryContext.setCurrentHttpResponse(null);
        jsonObject.set("entitySearchResults", RdapJson.createArray().add("not-an-entity"));

        assertThat(validate()).isFalse();
        assertThat(resultsWithCode(-66005)).hasSize(1);
    }
}
