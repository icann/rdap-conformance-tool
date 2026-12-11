package org.icann.rdapconformance.validator.workflow.rdap.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import java.net.InetAddress;
import java.net.URI;
import java.util.List;
import org.icann.rdapconformance.validator.ConnectionStatus;
import org.icann.rdapconformance.validator.DNSCacheResolver;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResultsImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * When the host has no local source address for the active stack (e.g. a container without
 * IPv6 egress), the connection must be reported as -13007 instead of failing silently.
 */
public class RDAPHttpRequestNoLocalAddressTest {

    private static final String HOST = "rdap.example.test";
    private static final String REMOTE_V6 = "2001:500:7967::30";
    private static final URI URI_UNDER_TEST = URI.create("https://" + HOST + "/domain/example.com");

    private RDAPValidatorResults results;
    private QueryContext qctx;

    @BeforeEach
    public void setUp() throws Exception {
        RDAPValidatorConfiguration config = mock(RDAPValidatorConfiguration.class);
        doReturn(10).when(config).getTimeout();
        doReturn(3).when(config).getMaxRedirects();
        doReturn(List.of()).when(config).getSsrfAllowedHosts();
        doReturn(URI_UNDER_TEST).when(config).getUri();

        RDAPDatasetServiceMock datasetService = new RDAPDatasetServiceMock();
        datasetService.download(true);

        results = new RDAPValidatorResultsImpl();
        qctx = QueryContext.forTesting("", results, config, datasetService);
        qctx.setStackToV6();

        DNSCacheResolver resolver = new DNSCacheResolver() {
            {
                getCacheV4().put(HOST + ".", List.of(InetAddress.getByName("192.0.2.30")));
                getCacheV6().put(HOST + ".", List.of(InetAddress.getByName(REMOTE_V6)));
            }
        };
        java.lang.reflect.Field field = QueryContext.class.getDeclaredField("dnsResolver");
        field.setAccessible(true);
        field.set(qctx, resolver);
    }

    @Test
    public void noLocalIPv6Address_recordsConnectionFailedWithoutStatusCode() throws Exception {
        RDAPHttpRequest.SimpleHttpResponse response;
        try (MockedStatic<RDAPHttpRequest> mocked = mockStatic(RDAPHttpRequest.class, CALLS_REAL_METHODS)) {
            mocked.when(RDAPHttpRequest::getDefaultIPv6Address).thenReturn(null);
            response = (RDAPHttpRequest.SimpleHttpResponse)
                RDAPHttpRequest.makeRequest(qctx, URI_UNDER_TEST, 5, "GET", true, true);
        }

        assertThat(response.statusCode()).isZero();
        assertThat(response.getConnectionStatusCode()).isEqualTo(ConnectionStatus.CONNECTION_FAILED);

        assertThat(results.getAll()).hasSize(1);
        RDAPValidationResult result = results.getAll().iterator().next();
        assertThat(result.getCode()).isEqualTo(-13007);
        assertThat(result.getHttpStatusCode()).isZero();
        assertThat(InetAddress.getByName(result.getServerIpAddress()))
            .isEqualTo(InetAddress.getByName(REMOTE_V6));
    }

    @Test
    public void noLocalIPv6Address_doesNotRecordErrorWhenNotAllowed() throws Exception {
        RDAPHttpRequest.SimpleHttpResponse response;
        try (MockedStatic<RDAPHttpRequest> mocked = mockStatic(RDAPHttpRequest.class, CALLS_REAL_METHODS)) {
            mocked.when(RDAPHttpRequest::getDefaultIPv6Address).thenReturn(null);
            response = (RDAPHttpRequest.SimpleHttpResponse)
                RDAPHttpRequest.makeRequest(qctx, URI_UNDER_TEST, 5, "GET", false, false);
        }

        assertThat(response.getConnectionStatusCode()).isEqualTo(ConnectionStatus.CONNECTION_FAILED);
        assertThat(results.getAll()).isEmpty();
    }
}
