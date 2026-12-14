package org.icann.rdapconformance.validator.workflow.profile.tig_section.registry;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.array;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RegistrarId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TigValidation3Dot2Test extends ProfileJsonValidationTestBase {

  private RDAPValidatorConfiguration config;
  private RDAPDatasetService datasetService;
  private RegistrarId registrarId;

  public TigValidation3Dot2Test() {
    super("/validators/profile/tig_section/links/valid.json",
        "tigSection_3_2_Validation");
  }

  @BeforeEach
  public void setUp() throws IOException {
    super.setUp();
    config = mock(RDAPValidatorConfiguration.class);
    doReturn(true).when(config).isGtldRegistry();

    datasetService = mock(RDAPDatasetService.class);
    registrarId = mock(RegistrarId.class);
    doReturn(registrarId).when(datasetService).get(RegistrarId.class);

    // Create QueryContext with our mocked config and datasetService
    queryContext = org.icann.rdapconformance.validator.QueryContext.forTesting(rdapContent, results, config, datasetService);
    queryContext.setQueryType(RDAPQueryType.DOMAIN);
  }

  public ProfileJsonValidation getProfileValidation() {
    return new TigValidation3Dot2(queryContext);
  }

  @Test
  public void testValidate_NoLinksInTopmostObject_AddResults23200() {
    jsonObject.remove("links");
    validate(-23200, "",
        "A links data structure in the topmost object exists, and the links object shall "
            + "contain the elements rel:related and href, but they were not found. "
            + "See section 3.2 of the RDAP_Technical_Implementation_Guide_2_1.");
  }

  @Test
  public void testValidate_NoRelatedLink_AddResults23200() {
    array(jsonObject, "links").forEach(l -> {
      ObjectNode link = (ObjectNode) l;
      if (RdapJson.getString(link, "rel").equals("related")) {
        link.put("rel", "self");
      }
    });

    validate(-23200, RdapJson.toLegacyString(array(jsonObject, "links")),
        "A links data structure in the topmost object exists, and the links object shall "
            + "contain the elements rel:related and href, but they were not found. "
            + "See section 3.2 of the RDAP_Technical_Implementation_Guide_2_1.");
  }

  @Test
  public void testValidate_RelatedLinkWithoutHref_AddResults23200() {
    array(jsonObject, "links").forEach(l -> {
      ObjectNode link = (ObjectNode) l;
      if (RdapJson.getString(link, "rel").equals("related")) {
        link.remove("href");
      }
    });

    validate(-23200, RdapJson.toLegacyString(array(jsonObject, "links")),
        "A links data structure in the topmost object exists, and the links object shall "
            + "contain the elements rel:related and href, but they were not found. "
            + "See section 3.2 of the RDAP_Technical_Implementation_Guide_2_1.");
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

  // RCT-104 only apply if the query is for a gtld registry and the value is not in excluded range (9994-9999)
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

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isTrue();
  }

  // RCT-104 only apply if the query is for a gtld registry and the value is not in excluded range (9994-9999)
  @Test
  public void testValidate_NoLinksInTopmostObjectWithRegistrar9998_AddResults23200() {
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

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isTrue();
  }

  @Test
  public void testValidate_ExcludedRegistrar9994_IsExcluded() {
    ObjectNode identifier = RdapJson.createObject();
    identifier.put("identifier", "9994");

    ArrayNode publicIdArray = RdapJson.createArray();
    publicIdArray.add(identifier);

    ObjectNode publicIds = RdapJson.createObject();
    publicIds.set("publicIds", publicIdArray);

    ArrayNode entities = RdapJson.createArray();
    entities.add(publicIds);
    jsonObject.set("entities", entities);

    // Update QueryContext with modified JSON data
    updateQueryContextJsonData();

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isTrue();
  }

  @Test
  public void testValidate_ExcludedRegistrar9995_IsExcluded() {
    ObjectNode identifier = RdapJson.createObject();
    identifier.put("identifier", "9995");

    ArrayNode publicIdArray = RdapJson.createArray();
    publicIdArray.add(identifier);

    ObjectNode publicIds = RdapJson.createObject();
    publicIds.set("publicIds", publicIdArray);

    ArrayNode entities = RdapJson.createArray();
    entities.add(publicIds);
    jsonObject.set("entities", entities);

    // Update QueryContext with modified JSON data
    updateQueryContextJsonData();

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isTrue();
  }

  @Test
  public void testValidate_ExcludedRegistrar9996_IsExcluded() {
    ObjectNode identifier = RdapJson.createObject();
    identifier.put("identifier", "9996");

    ArrayNode publicIdArray = RdapJson.createArray();
    publicIdArray.add(identifier);

    ObjectNode publicIds = RdapJson.createObject();
    publicIds.set("publicIds", publicIdArray);

    ArrayNode entities = RdapJson.createArray();
    entities.add(publicIds);
    jsonObject.set("entities", entities);

    // Update QueryContext with modified JSON data
    updateQueryContextJsonData();

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isTrue();
  }

  @Test
  public void testValidate_ExcludedRegistrar9997_IsExcluded() {
    ObjectNode identifier = RdapJson.createObject();
    identifier.put("identifier", "9997");

    ArrayNode publicIdArray = RdapJson.createArray();
    publicIdArray.add(identifier);

    ObjectNode publicIds = RdapJson.createObject();
    publicIds.set("publicIds", publicIdArray);

    ArrayNode entities = RdapJson.createArray();
    entities.add(publicIds);
    jsonObject.set("entities", entities);

    // Update QueryContext with modified JSON data
    updateQueryContextJsonData();

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isTrue();
  }

  @Test
  public void testValidate_NonExcludedRegistrar1000_NotExcluded() {
    ObjectNode identifier = RdapJson.createObject();
    identifier.put("identifier", "1000");

    ArrayNode publicIdArray = RdapJson.createArray();
    publicIdArray.add(identifier);

    ObjectNode publicIds = RdapJson.createObject();
    publicIds.set("publicIds", publicIdArray);

    ArrayNode entities = RdapJson.createArray();
    entities.add(publicIds);
    jsonObject.set("entities", entities);

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isFalse();
  }

  @Test
  public void testValidate_NoEntities_NotExcluded() {
    jsonObject.remove("entities");

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isFalse();
  }

  @Test
  public void testValidate_EmptyEntities_NotExcluded() {
    jsonObject.set("entities", RdapJson.createArray());

    TigValidation3Dot2 tigValidation3Dot2 = new TigValidation3Dot2(queryContext);
    assertThat(tigValidation3Dot2.isExcludedRegistrarId()).isFalse();
  }
}