package org.icann.rdapconformance.validator.workflow.profile.rdap_response.entity;

import org.icann.rdapconformance.validator.json.RdapJson;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

public class ResponseValidation3Dot1Test extends ProfileJsonValidationTestBase {

  private RDAPValidatorConfiguration config;


  public ResponseValidation3Dot1Test() {
    super("/validators/entity/valid.json", "rdapResponseProfile_3_1_Validation");
  }

  public static Object[][] vcardMemberIndex() {
    return new Object[][]{{1}, {2}, {3}, {4}};
  }

  public static Object[][] rddsFieldIndex() {
    return new Object[][]{{2}, {3}, {6}};
  }


  @BeforeEach
  public void setUp() throws IOException {
    super.setUp();

    // Create mock config
    config = mock(RDAPValidatorConfiguration.class);
    doReturn(true).when(config).isGtldRegistry();

    // Recreate QueryContext with our mocked config
    queryContext = org.icann.rdapconformance.validator.QueryContext.forTesting(rdapContent, results, config);
    queryContext.setQueryType(RDAPQueryType.ENTITY);
  }

  public ProfileValidation getProfileValidation() {
    return new ResponseValidation3Dot1(queryContext);
  }

  @Test
  public void testValidate_NoRegistrarEntity_AddResults60100() {
    replaceValue("$['roles'][0]", "registrant");
    validate(-60100, RdapJson.toLegacyString(jsonObject),
        "An entity with the registrar role was not found as the topmost object. "
            + "See section 3.1 of the RDAP_Response_Profile_2_1");
  }


  @ParameterizedTest(name = "{0}")
  @MethodSource("vcardMemberIndex")
  public void testValidate_vcardDoesNotContainMember_AddResults60101(int index) {
    removeKey(String.format("$['vcardArray'][1][%d]", index));
    validate(-60101, RdapJson.toLegacyString(jsonObject),
        "The required members for a registrar entity were not found. "
            + "See section 3.1 of the RDAP_Response_Profile_2_1.");
  }


  @ParameterizedTest(name = "{0}")
  @MethodSource("rddsFieldIndex")
  public void testValidate_vcardAdrDoesNotContainRDDSField_AddResults60101(int index) {
    replaceValue(String.format("$['vcardArray'][1][2][3][%d]", index), "");
    validate(-60101, RdapJson.toLegacyString(jsonObject),
        "The required members for a registrar entity were not found. "
            + "See section 3.1 of the RDAP_Response_Profile_2_1.");
  }

  @Test
  public void testValidate_NoHandle_AddResults60101() {
    removeKey("handle");
    validate(-60101, RdapJson.toLegacyString(jsonObject),
        "The required members for a registrar entity were not found. "
            + "See section 3.1 of the RDAP_Response_Profile_2_1.");
  }

  @Test
  public void testDoLaunch() {
    queryContext.setQueryType(RDAPQueryType.HELP);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.NAMESERVERS);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.NAMESERVER);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.DOMAIN);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.ENTITY);
    assertThat(getProfileValidation().doLaunch()).isTrue();
    doReturn(false).when(config).isGtldRegistry();
    assertThat(getProfileValidation().doLaunch()).isFalse();
  }

}