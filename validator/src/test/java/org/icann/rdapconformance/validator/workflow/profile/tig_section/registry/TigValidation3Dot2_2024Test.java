package org.icann.rdapconformance.validator.workflow.profile.tig_section.registry;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.array;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RegistrarId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TigValidation3Dot2_2024Test extends ProfileJsonValidationTestBase {

    private RDAPValidatorConfiguration config;
    private RDAPDatasetService datasetService;
    private RegistrarId registrarId;

    public TigValidation3Dot2_2024Test() {
        super("/validators/profile/tig_section/links/valid.json",
            "tigSection_3_2_Validation");
    }

    @BeforeEach
    public void setUp() throws IOException {
        super.setUp();
        config = mock(RDAPValidatorConfiguration.class);
        doReturn(true).when(config).isGtldRegistry();

        try {
            doReturn(new URI("https://rdap.example.com/com/v1/domain/EXAMPLE.COM")).when(config).getUri();
        } catch (URISyntaxException uriSyntaxException) {
            throw new RuntimeException("uriSyntax exception, stopping testing");
        }

        datasetService = mock(RDAPDatasetService.class);
        registrarId = mock(RegistrarId.class);
        doReturn(registrarId).when(datasetService).get(RegistrarId.class);

        // Create QueryContext with our mocked config and datasetService
        queryContext = org.icann.rdapconformance.validator.QueryContext.forTesting(rdapContent, results, config, datasetService);
        queryContext.setQueryType(RDAPQueryType.DOMAIN);
    }

    public ProfileJsonValidation getProfileValidation() {
        return new TigValidation3Dot2_2024(queryContext);
    }


    @Test
    public void testDoLaunch_NotARegistry_IsFalse() {
        doReturn(false).when(config).isGtldRegistry();
        assertThat(getProfileValidation().doLaunch()).isFalse();
    }

    @Test
    public void testDoLaunch_NotADomainQuery_IsFalse() {
        doReturn(true).when(config).isGtldRegistry();
        queryContext.setQueryType(RDAPQueryType.NAMESERVER);
        assertThat(getProfileValidation().doLaunch()).isFalse();
    }

    // RCT-104 only apply if the query is for a gtld registry and the value is not 9999
    @Test
    public void testValidate_NoLinksInTopmostObjectWithRegistrar9999_AddResults23200() {
        ObjectNode identifier = RdapJson.createObject();
        identifier.put("identifier", "9999");

        ArrayNode publicIdArray = RdapJson.createArray();
        publicIdArray.add(identifier);

        ObjectNode publicIds = RdapJson.createObject();
        publicIds.set("publicIds", publicIdArray);

        ArrayNode entities = RdapJson.createArray();
        entities.add(publicIds);
        jsonObject.set("entities", entities);

        // Update QueryContext with modified JSON data
        updateQueryContextJsonData();

        TigValidation3Dot2_2024 tigValidation3Dot2_2024 = new TigValidation3Dot2_2024(queryContext);
        assertThat(tigValidation3Dot2_2024.isRegistrarId9999()).isTrue();
    }

    // RCT-104 only apply if the query is for a gtld registry and the value is not in excluded range (9994-9999)
    @Test
    public void testValidate_NoLinksInTopmostObjectWithRegistrar9998_IsExcluded() {
        ObjectNode identifier = RdapJson.createObject();
        identifier.put("identifier", "9998");

        ArrayNode publicIdArray = RdapJson.createArray();
        publicIdArray.add(identifier);

        ObjectNode publicIds = RdapJson.createObject();
        publicIds.set("publicIds", publicIdArray);

        ArrayNode entities = RdapJson.createArray();
        entities.add(publicIds);
        jsonObject.set("entities", entities);

        // Update QueryContext with modified JSON data
        updateQueryContextJsonData();

        TigValidation3Dot2_2024 tigValidation3Dot2_2024 = new TigValidation3Dot2_2024(queryContext);
        assertThat(tigValidation3Dot2_2024.isExcludedRegistrarId()).isTrue();
        assertThat(tigValidation3Dot2_2024.isRegistrarId9999()).isTrue(); // Backward compatibility
    }

    @Test
    public void testValidate_NoLinksInTopmostObject_AddResults23201() throws URISyntaxException {
        doReturn(new URI("https://dummy.com")).when(config).getUri();
        validate(-23201, RdapJson.toLegacyString(array(jsonObject, "links")),
            "a value property must be specified and it must match the URI of the query.");
    }

    @Test
    public void testValidate_CaseSensitiveValueMismatch_AddResults23201() throws URISyntaxException {
        // Value differs only in case from the configured URI — must trigger -23201
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", "https://rdap.example.com/com/v1/domain/example.com"); // lowercase domain
        link1.put("rel", "related");
        link1.put("href", "https://rdap.markmonitor.com/rdap/domain/EXAMPLE.COM");
        links.add(link1);

        jsonObject.set("links", links);
        validate(-23201, RdapJson.toLegacyString(links),
                "a value property must be specified and it must match the URI of the query.");
    }

    // -23202 Test cases: href domain query validation
    @Test
    public void testValidate_ValidDomainQueryHref_NoError() {
        // Valid case: href contains proper domain query
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        link1.put("href", "https://rdap.example.com/rdap/domain/example.com");
        links.add(link1);

        jsonObject.set("links", links);
        validate(); // Should not generate any -23202 errors
    }

    @Test
    public void testValidate_VersionedUrlDomainQuery_NoError() {
        // Valid case: href contains versioned domain query (testing flexible pattern)
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        link1.put("href", "https://rdap.example.com/rdap/v2/test_code/domain/example.org");
        links.add(link1);

        jsonObject.set("links", links);
        validate(); // Should not generate any -23202 errors
    }

    @Test
    public void testValidate_ApiVersionedDomainQuery_NoError() {
        // Valid case: href contains API versioned domain query
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        link1.put("href", "https://rdap.corenic.net/domain/core.swiss");
        links.add(link1);

        jsonObject.set("links", links);
        validate(); // Should not generate any -23202 errors
    }

    @Test
    public void testValidate_InvalidHrefNotDomainQuery_AddResults23202() {
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        link1.put("href", "https://rdap.example.com/rdap/nameserver/ns1.example.com");
        links.add(link1);
        
        jsonObject.set("links", links);
        validate(-23202, RdapJson.toLegacyString(link1),
            "the href property must be domain query as defined by Section 3.1.3 of RFC 9082.");
    }

    @Test
    public void testValidate_EmptyHref_AddResults23202() {
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        link1.put("href", "");
        links.add(link1);
        
        jsonObject.set("links", links);
        validate(-23202, RdapJson.toLegacyString(link1),
            "the href property must be domain query as defined by Section 3.1.3 of RFC 9082.");
    }

    @Test
    public void testValidate_MalformedUrl_AddResults23202() {
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        link1.put("href", "not-a-valid-url");
        links.add(link1);
        
        jsonObject.set("links", links);
        validate(-23202, RdapJson.toLegacyString(link1),
            "the href property must be domain query as defined by Section 3.1.3 of RFC 9082.");
    }

    @Test
    public void testValidate_NonRelatedLink_NoValidation() {
        // Only links with rel="related" should be validated for -23202
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "self");
        link1.put("href", "https://rdap.example.com/rdap/nameserver/ns1.example.com"); // Not a domain query
        links.add(link1);
        
        jsonObject.set("links", links);
        validate(); // Should not generate -23202 error since rel != "related"
    }

    @Test
    public void testValidate_LinkWithoutHref_NoValidation() {
        // Links without href should not trigger -23202 (they're handled by -23200)
        ArrayNode links = RdapJson.createArray();
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        // No href property
        links.add(link1);
        
        jsonObject.set("links", links);
        validate(); // Should not generate -23202 error
    }

    @Test
    public void testValidate_MultipleLinksWithMixedHrefs_AddResults23202() {
        ArrayNode links = RdapJson.createArray();
        
        // Valid domain query
        ObjectNode validLink = RdapJson.createObject();
        validLink.put("value", config.getUri().toString()); // Must match for -23201 to pass
        validLink.put("rel", "related");
        validLink.put("href", "https://rdap.example.com/rdap/domain/example.com");
        links.add(validLink);
        
        // Invalid href
        ObjectNode invalidLink = RdapJson.createObject();
        invalidLink.put("rel", "related");
        invalidLink.put("href", "https://rdap.example.com/rdap/entity/EXAMPLE");
        links.add(invalidLink);
        
        jsonObject.set("links", links);
        validate(-23202, RdapJson.toLegacyString(invalidLink),
            "the href property must be domain query as defined by Section 3.1.3 of RFC 9082.");
    }

    @Test
    public void testValidate_DifferentDomainQueryFormats_Valid() {
        // Test various valid domain query formats
        ArrayNode links = RdapJson.createArray();
        
        // Standard domain (with matching value for -23201)
        ObjectNode link1 = RdapJson.createObject();
        link1.put("value", config.getUri().toString()); // Must match for -23201 to pass
        link1.put("rel", "related");
        link1.put("href", "https://rdap.registrar.com/rdap/domain/example.com");
        links.add(link1);
        
        // Subdomain (no value property, only testing -23202)
        ObjectNode link2 = RdapJson.createObject();
        link2.put("rel", "related");
        link2.put("href", "http://rdap.example.net/rdap/domain/sub.example.com");
        links.add(link2);
        
        // IDN domain (A-label, no value property, only testing -23202)
        ObjectNode link3 = RdapJson.createObject();
        link3.put("rel", "related");
        link3.put("href", "https://rdap.example.org/rdap/domain/xn--fo-5ja.example");
        links.add(link3);
        
        jsonObject.set("links", links);
        validate(); // Should not generate any -23202 errors
    }

    @Test
    public void testValidate_ExcludedRegistrarIds_NoValidation() throws IOException {
        // Test that validation is skipped for all excluded registrar IDs
        String[] excludedIds = {"9994", "9995", "9996", "9997", "9998", "9999"};
        
        for (String excludedId : excludedIds) {
            // Reset jsonObject for each test
            setUp();
            
            // Set up excluded registrar ID
            ObjectNode identifier = RdapJson.createObject();
            identifier.put("identifier", excludedId);

            ArrayNode publicIdArray = RdapJson.createArray();
            publicIdArray.add(identifier);

            ObjectNode publicIds = RdapJson.createObject();
            publicIds.set("publicIds", publicIdArray);

            ArrayNode entities = RdapJson.createArray();
            entities.add(publicIds);
            jsonObject.set("entities", entities);
            
            // Add invalid href that would normally trigger -23202
            ArrayNode links = RdapJson.createArray();
            ObjectNode invalidLink = RdapJson.createObject();
            invalidLink.put("value", config.getUri().toString()); // Must match for -23201 to pass
            invalidLink.put("rel", "related");
            invalidLink.put("href", "https://rdap.example.com/rdap/nameserver/ns1.example.com");
            links.add(invalidLink);
            jsonObject.set("links", links);
            
            // Should not generate -23202 error due to excluded registrar ID
            validate();
        }
    }

    // Branch coverage improvement tests for isExcludedRegistrarId()
    @Test
    public void testIsExcludedRegistrarId_NoEntities_ReturnsFalse() {
        // Test case: no entities field at all
        TigValidation3Dot2_2024 validation = new TigValidation3Dot2_2024(queryContext);
        assertThat(validation.isExcludedRegistrarId()).isFalse();
    }

    @Test
    public void testIsExcludedRegistrarId_NullPublicIds_ReturnsFalse() {
        // Test case: entity exists but no publicIds field
        ObjectNode entityWithoutPublicIds = RdapJson.createObject();
        // No publicIds field added
        
        ArrayNode entities = RdapJson.createArray();
        entities.add(entityWithoutPublicIds);
        jsonObject.set("entities", entities);
        
        TigValidation3Dot2_2024 validation = new TigValidation3Dot2_2024(queryContext);
        assertThat(validation.isExcludedRegistrarId()).isFalse();
    }

    @Test
    public void testIsExcludedRegistrarId_EmptyPublicIds_ReturnsFalse() {
        // Test case: entity has publicIds but it's empty
        ObjectNode entity = RdapJson.createObject();
        entity.set("publicIds", RdapJson.createArray()); // Empty array
        
        ArrayNode entities = RdapJson.createArray();
        entities.add(entity);
        jsonObject.set("entities", entities);
        
        TigValidation3Dot2_2024 validation = new TigValidation3Dot2_2024(queryContext);
        assertThat(validation.isExcludedRegistrarId()).isFalse();
    }

    @Test
    public void testIsExcludedRegistrarId_NonExcludedId_ReturnsFalse() {
        // Test case: publicId exists but not in excluded range
        ObjectNode identifier = RdapJson.createObject();
        identifier.put("identifier", "1234"); // Not in excluded range

        ArrayNode publicIdArray = RdapJson.createArray();
        publicIdArray.add(identifier);

        ObjectNode entity = RdapJson.createObject();
        entity.set("publicIds", publicIdArray);

        ArrayNode entities = RdapJson.createArray();
        entities.add(entity);
        jsonObject.set("entities", entities);
        
        TigValidation3Dot2_2024 validation = new TigValidation3Dot2_2024(queryContext);
        assertThat(validation.isExcludedRegistrarId()).isFalse();
    }

    @Test
    public void testIsExcludedRegistrarId_MultipleEntitiesFirstWithoutPublicIds_ReturnsFalse() {
        // Test case: multiple entities, first without publicIds, second with non-excluded ID
        ObjectNode entityWithoutPublicIds = RdapJson.createObject();
        // No publicIds field
        
        ObjectNode identifier = RdapJson.createObject();
        identifier.put("identifier", "1234"); // Not excluded

        ArrayNode publicIdArray = RdapJson.createArray();
        publicIdArray.add(identifier);

        ObjectNode entityWithPublicIds = RdapJson.createObject();
        entityWithPublicIds.set("publicIds", publicIdArray);

        ArrayNode entities = RdapJson.createArray();
        entities.add(entityWithoutPublicIds); // First entity without publicIds
        entities.add(entityWithPublicIds);    // Second entity with non-excluded ID
        jsonObject.set("entities", entities);
        
        TigValidation3Dot2_2024 validation = new TigValidation3Dot2_2024(queryContext);
        assertThat(validation.isExcludedRegistrarId()).isFalse();
    }

    @Test  
    public void testIsExcludedRegistrarId_MultiplePublicIdsNoneExcluded_ReturnsFalse() {
        // Test case: multiple publicIds, none are excluded
        ObjectNode id1 = RdapJson.createObject();
        id1.put("identifier", "1234");
        
        ObjectNode id2 = RdapJson.createObject();
        id2.put("identifier", "5678");

        ArrayNode publicIdArray = RdapJson.createArray();
        publicIdArray.add(id1);
        publicIdArray.add(id2);

        ObjectNode entity = RdapJson.createObject();
        entity.set("publicIds", publicIdArray);

        ArrayNode entities = RdapJson.createArray();
        entities.add(entity);
        jsonObject.set("entities", entities);
        
        TigValidation3Dot2_2024 validation = new TigValidation3Dot2_2024(queryContext);
        assertThat(validation.isExcludedRegistrarId()).isFalse();
    }
}