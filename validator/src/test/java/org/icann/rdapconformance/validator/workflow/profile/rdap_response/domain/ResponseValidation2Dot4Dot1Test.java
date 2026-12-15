package org.icann.rdapconformance.validator.workflow.profile.rdap_response.domain;

import tools.jackson.databind.node.ObjectNode;
import org.icann.rdapconformance.validator.json.RdapJson;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.junit.jupiter.api.Test;

public class ResponseValidation2Dot4Dot1Test extends ResponseDomainValidationTestBase {


  public ResponseValidation2Dot4Dot1Test() {
    super("rdapResponseProfile_2_4_1_Validation");
  }

  @Override
  public ProfileValidation getProfileValidation() {
    QueryContext domainContext = new QueryContext(
        queryContext.getQueryId(),
        queryContext.getConfig(),
        queryContext.getDatasetService(),
        queryContext.getQuery(),
        queryContext.getResults(),
        RDAPQueryType.DOMAIN
    );
    domainContext.setRdapResponseData(queryContext.getRdapResponseData());
    return new ResponseValidation2Dot4Dot1(domainContext);
  }

  @Test
  @Override
  public void testDoLaunch() {
    // Test doLaunch behavior by creating validation instances with different query types
    // Domain validations should return true only when query type is DOMAIN

    QueryContext helpContext = new QueryContext(queryContext.getQueryId(),
        queryContext.getConfig(), queryContext.getDatasetService(),
        queryContext.getQuery(), queryContext.getResults(), RDAPQueryType.HELP);
    helpContext.setRdapResponseData(queryContext.getRdapResponseData());
    assertThat(new ResponseValidation2Dot4Dot1(helpContext).doLaunch()).isFalse();

    QueryContext nameserversContext = new QueryContext(queryContext.getQueryId(),
        queryContext.getConfig(), queryContext.getDatasetService(),
        queryContext.getQuery(), queryContext.getResults(), RDAPQueryType.NAMESERVERS);
    nameserversContext.setRdapResponseData(queryContext.getRdapResponseData());
    assertThat(new ResponseValidation2Dot4Dot1(nameserversContext).doLaunch()).isFalse();

    QueryContext nameserverContext = new QueryContext(queryContext.getQueryId(),
        queryContext.getConfig(), queryContext.getDatasetService(),
        queryContext.getQuery(), queryContext.getResults(), RDAPQueryType.NAMESERVER);
    nameserverContext.setRdapResponseData(queryContext.getRdapResponseData());
    assertThat(new ResponseValidation2Dot4Dot1(nameserverContext).doLaunch()).isFalse();

    QueryContext entityContext = new QueryContext(queryContext.getQueryId(),
        queryContext.getConfig(), queryContext.getDatasetService(),
        queryContext.getQuery(), queryContext.getResults(), RDAPQueryType.ENTITY);
    entityContext.setRdapResponseData(queryContext.getRdapResponseData());
    assertThat(new ResponseValidation2Dot4Dot1(entityContext).doLaunch()).isFalse();

    QueryContext domainContext = new QueryContext(queryContext.getQueryId(),
        queryContext.getConfig(), queryContext.getDatasetService(),
        queryContext.getQuery(), queryContext.getResults(), RDAPQueryType.DOMAIN);
    domainContext.setRdapResponseData(queryContext.getRdapResponseData());
    assertThat(new ResponseValidation2Dot4Dot1(domainContext).doLaunch()).isTrue();
  }


  @Test
  public void testValidate_NoEntities_AddResults47300() {
    removeKey("entities");
    validate(-47300, RdapJson.toLegacyString(jsonObject),
        "An entity with the registrar role was not found in the domain topmost object.");
  }

  @Test
  public void testValidate_NoRegistrarEntity_AddResults47300() {
    replaceValue("$['entities'][0]['roles'][0]", "registry");
    validate(-47300, RdapJson.toLegacyString(jsonObject),
        "An entity with the registrar role was not found in the domain topmost object.");
  }

  @Test
  public void testValidate_MoreThanOneRegistrarEntities_AddResults47301() {
    replaceValue("entities",
        List.of((Map<String, Object>) RdapJson.toJava(RdapJson.parseObject("{\"objectClassName\":\"entity\",\"handle\":\"292\","
                + "\"roles\":[\"registrar\"],\"publicIds\":[{\"type\":\"IANA Registrar ID\","
                + "\"identifier\":\"292\"}],\"vcardArray\":[\"vcard\","
                + "[[\"version\",{},\"text\",\"4.0\"],[\"fn\",{},\"text\",\"Example Inc.\"]]]}")),
            (Map<String, Object>) RdapJson.toJava(RdapJson.parseObject("{\"objectClassName\":\"entity\",\"handle\":\"292\","
                + "\"roles\":[\"registrar\"],\"publicIds\":[{\"type\":\"IANA Registrar ID\","
                + "\"identifier\":\"292\"}],\"vcardArray\":[\"vcard\","
                + "[[\"version\",{},\"text\",\"4.0\"],[\"fn\",{},\"text\",\"Example Inc.\"]]]}"))));
    validate(-47301, RdapJson.toLegacyString(jsonObject),
        "More than one entities with the registrar role were found in the domain topmost object.");
  }

  @Test
  public void testValidate_EntityWithVcardWithoutFn_AddResults47302() {
    removeKey("$['entities'][0]['vcardArray'][1][1]");
    validate(-47302, "#/entities/0/vcardArray:[\"vcard\",[[\"version\",{},\"text\",\"4.0\"]]]",
        "An fn member was not found in one or more vcard objects of the entity with the registrar role.");
  }
}