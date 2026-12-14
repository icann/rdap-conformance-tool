package org.icann.rdapconformance.validator.workflow.profile.rdap_response.general;

import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.array;
import static org.icann.rdapconformance.validator.util.TestJson.object;

import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.junit.jupiter.api.Test;

public class ResponseValidationVcardEmailFormatTest extends ProfileJsonValidationTestBase {

    public ResponseValidationVcardEmailFormatTest() {
        super("/validators/profile/rdapConformance/valid-email.json",
                "rdapResponseProfile_vcard_email_format_Validation");
    }

    @Override
    public ProfileValidation getProfileValidation() {
        return new ResponseValidationVcardEmailFormat(queryContext);
    }

    @Test
    public void testValid_ValidEmail_ShouldPass() {
        // Fixture already has a valid email (registrant@example.com) — should pass
        validateOk(results);
    }

    @Test
    public void test12320_UrlInsteadOfEmail_ShouldFail() {
        replaceRegistrantEmail("https://whois.xinnet.com/sendemail/xinnet.com");
        validate(-12320, "https://whois.xinnet.com/sendemail/xinnet.com",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    @Test
    public void test12320_EmptyEmail_ShouldFail() {
        replaceRegistrantEmail("");
        validate(-12320, "",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    @Test
    public void testValid_NoEntities_ShouldPass() {
        jsonObject.remove("entities");
        updateQueryContextJsonData();

        validateOk(results);
    }

    @Test
    public void testValid_EntityWithoutVcard_ShouldPass() {
        object(jsonObject, "entities", 0)
                .remove("vcardArray");
        updateQueryContextJsonData();

        validateOk(results);
    }

    @Test
    public void test12320_SpaceInLocalPart_ShouldFail() {
        // "user @domain.com" — unquoted space violates RFC 5322 addr-spec dot-atom rules
        replaceRegistrantEmail("user @domain.com");
        validate(-12320, "user @domain.com",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    @Test
    public void test12320_InvalidEmail_InNestedEntity_ShouldFail() {
        // Nested entity: registrar (index 1) > abuse contact (index 0) has email
        ArrayNode nestedVcardProperties = array(jsonObject, "entities", 1, "entities", 0, "vcardArray", 1);

        for (int i = 0; i < nestedVcardProperties.size(); i++) {
            ArrayNode prop = array(nestedVcardProperties, i);
            if ("email".equals(prop.get(0).stringValue())) {
                prop.set(3, "not-an-email");
                break;
            }
        }
        updateQueryContextJsonData();

        validate(-12320, "not-an-email",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    @Test
    public void test12320_InvalidEmail_EntityLookupResponse_ShouldFail() {
        // Topmost object IS the entity (entity lookup response)
        jsonObject.remove("entities");
        jsonObject.put("objectClassName", "entity");
        jsonObject.set("vcardArray", RdapJson.createArray()
                .add("vcard")
                .add(RdapJson.createArray()
                        .add(RdapJson.createArray().add("version").add(RdapJson.createObject()).add("text").add("4.0"))
                        .add(RdapJson.createArray().add("fn").add(RdapJson.createObject()).add("text").add("Test Entity"))
                        .add(RdapJson.createArray().add("email").add(RdapJson.createObject()).add("text").add("bad-email"))));
        updateQueryContextJsonData();

        validate(-12320, "bad-email",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    @Test
    public void testValid_EntityLookupResponse_ValidEmail_ShouldPass() {
        // Topmost object IS the entity with a valid email
        jsonObject.remove("entities");
        jsonObject.put("objectClassName", "entity");
        jsonObject.set("vcardArray", RdapJson.createArray()
                .add("vcard")
                .add(RdapJson.createArray()
                        .add(RdapJson.createArray().add("version").add(RdapJson.createObject()).add("text").add("4.0"))
                        .add(RdapJson.createArray().add("fn").add(RdapJson.createObject()).add("text").add("Test Entity"))
                        .add(RdapJson.createArray().add("email").add(RdapJson.createObject()).add("text").add("valid@example.com"))));
        updateQueryContextJsonData();

        validateOk(results);
    }

    @Test
    public void test12320_QuotedStringLocalPart_ShouldFail() {
        // Quoted-string local-parts are out of scope for RDAP registration data
        replaceRegistrantEmail("\"john doe\"@example.com");
        validate(-12320, "\"john doe\"@example.com",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    @Test
    public void test12320_DomainLiteral_ShouldFail() {
        // Domain-literals are out of scope for RDAP registration data
        replaceRegistrantEmail("user@[192.0.2.1]");
        validate(-12320, "user@[192.0.2.1]",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    @Test
    public void test12320_DotlessDomain_ShouldFail() {
        // user@localhost — single-atom domain is technically RFC 5322 valid
        // but not acceptable in RDAP registration data (FQDN required)
        replaceRegistrantEmail("user@localhost");
        validate(-12320, "user@localhost",
                "Email addresses must adhere to the 'addr-spec' format of RFC 5322 Section 3.4.1");
    }

    private void replaceRegistrantEmail(String emailValue) {
        ArrayNode vcardProperties = array(jsonObject, "entities", 0, "vcardArray", 1);
        for (int i = 0; i < vcardProperties.size(); i++) {
            ArrayNode prop = array(vcardProperties, i);
            if ("email".equals(prop.get(0).stringValue())) {
                prop.set(3, emailValue);
                break;
            }
        }
        updateQueryContextJsonData();
    }
}