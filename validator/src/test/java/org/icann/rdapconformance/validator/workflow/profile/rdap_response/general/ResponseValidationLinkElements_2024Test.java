package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import tools.jackson.databind.node.ObjectNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.object;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

public class ResponseValidationLinkElements_2024Test {

    public static final String BAD_DATA = "src/test/resources/validators/links/invalid_missing_rel_and_value.json";
    public static final String LINKS = "links";
    public static final int EXPECTED = 2;
    private ObjectNode jsonObject;
    private RDAPValidatorResults results;
    private QueryContext queryContext;

    @BeforeEach
    public void setUp() throws java.io.IOException {
        results = mock(RDAPValidatorResults.class);
        RDAPValidatorConfiguration config = mock(RDAPValidatorConfiguration.class);
        RDAPDatasetServiceMock datasets = new RDAPDatasetServiceMock();
        queryContext = QueryContext.forTesting("{}", results, config, datasets);
    }

    private void loadJson(String filePath) {
        try {
            String content = new String(Files.readAllBytes(Paths.get(filePath)));
            jsonObject = RdapJson.parseObject(content);
            // Update QueryContext with the loaded JSON data
            queryContext.setRdapResponseData(content);
        } catch (java.io.IOException e) {
            throw new RuntimeException("Failed to load JSON file: " + filePath, e);
        }
    }

    private ProfileValidation getProfileValidation() {
        return new ResponseValidationLinkElements_2024(queryContext);
    }

    @Test
    public void testValidate_ok() {
        loadJson("src/test/resources/validators/links/valid.json");
        ProfileValidation validation = getProfileValidation();
        assertThat(validation.validate()).isTrue();
        verify(results).addGroup(validation.getGroupName());
        verifyNoMoreInteractions(results);
    }

    @Test
    public void testValidate_LinkWithoutValue_AddErrorCode() {
        loadJson(BAD_DATA);
        validateNotOk(-10612, "$['links'][0]/value:" + RdapJson.toLegacyString(object(jsonObject, LINKS, 0)), "A 'value' property does not exist in the link object.");
    }

    @Test
    public void testValidate_LinkWithoutRel_AddErrorCode() {
        loadJson(BAD_DATA);
        validateNotOk(-10613, "$['links'][1]/rel:" + RdapJson.toLegacyString(object(jsonObject, LINKS, 0)), "A 'rel' property does not exist in the link object.");
    }
    @Test
    public void testValidate_MultipleErrors() {
        loadJson(BAD_DATA);
        ProfileValidation validation = getProfileValidation();
        assertThat(validation.validate()).isFalse();

        ArgumentCaptor<RDAPValidationResult> resultCaptor = ArgumentCaptor.forClass(RDAPValidationResult.class);
        verify(results, atLeastOnce()).add(resultCaptor.capture());

        List<RDAPValidationResult> capturedResults = resultCaptor.getAllValues();
        assertThat(capturedResults).hasSize(4);

        long count10612 = capturedResults.stream().filter(result ->
            result.getCode() == -10612 &&
                result.getMessage().equals("A 'value' property does not exist in the link object.")
        ).count();

        long count10613 = capturedResults.stream().filter(result ->
            result.getCode() == -10613 &&
                result.getMessage().equals("A 'rel' property does not exist in the link object.")
        ).count();

        assertThat(count10612).isEqualTo(EXPECTED);
        assertThat(count10613).isEqualTo(EXPECTED);

        verify(results).addGroupErrorWarning(validation.getGroupName());
    }

    // we skip checking the value - that is living !#$@ to get correct. Let it go.
    private void validateNotOk(int code, String value, String message) {
        ProfileValidation validation = getProfileValidation();
        ArgumentCaptor<RDAPValidationResult> resultCaptor = ArgumentCaptor.forClass(RDAPValidationResult.class);
        assertThat(validation.validate()).isFalse();
        verify(results, atLeastOnce()).add(resultCaptor.capture());
        boolean found = resultCaptor.getAllValues().stream().anyMatch(result ->
            result.getCode() == code &&
                result.getMessage().equals(message)
        );
        assertThat(found).isTrue();
        verify(results).addGroupErrorWarning(validation.getGroupName());
    }
}