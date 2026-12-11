package org.icann.rdapconformance.validator.workflow.rdap.http;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.temporaryRedirect;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.http.Fault;

import static java.net.HttpURLConnection.HTTP_OK;
import static org.assertj.core.api.Assertions.assertThat;

import java.security.Security;

import org.icann.rdapconformance.validator.ConformanceError;
import org.mockito.Mockito;
import org.opentest4j.TestAbortedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.mockito.MockedStatic;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.net.URI;
import java.net.http.HttpHeaders;
import java.util.Optional;

import static org.icann.rdapconformance.validator.CommonUtils.HTTP;
import static org.icann.rdapconformance.validator.CommonUtils.PAUSE;
import static org.icann.rdapconformance.validator.CommonUtils.ZERO;

import org.icann.rdapconformance.validator.ConnectionStatus;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.rdap.HttpTestingUtils;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResultsImpl;

public class RDAPHttpQueryTest extends HttpTestingUtils {

    public static final String HTTP_TEST_EXAMPLE = "http://test.example";
    public static final String LOCAL_8080 = "http://127.0.0.1:8080";
    public static final int REDIRECT = 302;
    public static final String LOCATION = "Location";
    public static final String NAMESERVERS = "/nameservers";
    private RDAPHttpQuery rdapHttpQuery;
    private QueryContext queryContext;

    public static Object[][] serverFault() {
        return new Object[][]{{Fault.EMPTY_RESPONSE}, {Fault.RANDOM_DATA_THEN_CLOSE}, {Fault.MALFORMED_RESPONSE_CHUNK},
            {Fault.CONNECTION_RESET_BY_PEER}};
    }

    public static Object[][] serverTlsErrors() {
        // TODO the following data rely on web resources that may change without notice, should create our own certificates, CRL, etc.
        // Note: we have our own certs now, the only issue is the revoked cert. This is kept in case we need to rollback to the original test cases.
        return new Object[][]{{"https://expired.badssl.com", ConnectionStatus.EXPIRED_CERTIFICATE},
            {"https://revoked.badssl.com", ConnectionStatus.REVOKED_CERTIFICATE},
            {"https://wrong.host.badssl.com", ConnectionStatus.INVALID_CERTIFICATE}
            // we don't test for untrusted roots, we just continue on.
            // {"https://untrusted-root.badssl.com", ConnectionStatus.CERTIFICATE_ERROR}
        };
    }

    @BeforeEach
    public void setUp(TestInfo testInfo) {
        super.setUp();
        WireMockConfiguration wmConfig = wireMockConfig().dynamicHttpsPort().bindAddress(WIREMOCK_HOST);
        if (testInfo.getTestMethod().orElseThrow().getName().contains("LocalTrustStore")) {
            setHttpsTrustStore(wmConfig);
        }
        prepareWiremock(wmConfig);

        rdapHttpQuery = new RDAPHttpQuery(config);
        rdapHttpQuery.ssrfProtectionEnabled = false;

        // Create dataset service for QueryContext
        org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService datasetService =
            new org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock();
        datasetService.download(true);

        // Create results object for QueryContext
        RDAPValidatorResults results = new RDAPValidatorResultsImpl();

        // Create QueryContext for thread-safe operations with proper results
        queryContext = QueryContext.forTesting("", results, config, datasetService);
        queryContext.setSsrfProtectionEnabled(false);
        rdapHttpQuery.setQueryContext(queryContext);
    }

    @Test
    @Disabled("System properties are not taken into account when launched among other tests, works as a standalone test though")
    public void test_WithHttps_LocalTrustStore() {
        givenUri("https");
        stubFor(get(urlEqualTo(REQUEST_PATH)).withPort(wireMockServer.httpsPort())
                                             .withScheme("https")
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(RDAP_RESPONSE)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.getData()).isEqualTo(RDAP_RESPONSE);
        assertThat(rdapHttpQuery.hasNameserverSearchResults()).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("serverFault")
    @Disabled("System properties are not taken into account when launched among other tests, works as a standalone test though")
    public void test_ServerFaultWithHttps_LocalTrustStore(Fault fault) {
        givenUri("https");
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme("https")
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withFault(fault)));

        assertThat(rdapHttpQuery.run()).isFalse();
        assertThat(rdapHttpQuery.getErrorStatus()).isEqualTo(ConnectionStatus.NETWORK_RECEIVE_FAIL);
    }

    @Test
    public void test_WithHttp() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(RDAP_RESPONSE)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.getData()).isEqualTo(RDAP_RESPONSE);
        assertThat(rdapHttpQuery.hasNameserverSearchResults()).isFalse();
    }


    @Disabled
    @ParameterizedTest(name = "{0}")
    @MethodSource("serverFault")
    public void test_ServerFault_ReturnsErrorStatus20(Fault fault) {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withFault(fault)));

        assertThat(rdapHttpQuery.run()).isFalse();

        // Different fault types should map to different connection statuses
        ConnectionStatus expectedStatus;
        RDAPValidationResult expectedResult;

        switch (fault) {
            case RANDOM_DATA_THEN_CLOSE:
            case MALFORMED_RESPONSE_CHUNK:
                expectedStatus = ConnectionStatus.HTTP_ERROR;
                expectedResult = RDAPValidationResult.builder()
                                                     .code(-13014)
                                                     .httpStatusCode(ZERO)
                                                     .value("no response available")
                                                     .message("HTTP error.")
                                                     .build();
                break;
            case EMPTY_RESPONSE:
                expectedStatus = ConnectionStatus.CONNECTION_FAILED;
                expectedResult = RDAPValidationResult.builder()
                                                     .code(-13007)
                                                     .httpStatusCode(ZERO)
                                                     .value("no response available")
                                                     .message("Failed to connect to server.")
                                                     .build();
                break;
            case CONNECTION_RESET_BY_PEER:
                expectedStatus = ConnectionStatus.NETWORK_RECEIVE_FAIL;
                expectedResult = RDAPValidationResult.builder()
                                                     .code(-13017)
                                                     .httpStatusCode(ZERO)
                                                     .value("no response available")
                                                     .message("Network receive fail")
                                                     .build();
                break;
            default:
                expectedStatus = ConnectionStatus.NETWORK_RECEIVE_FAIL;
                expectedResult = RDAPValidationResult.builder()
                                                     .code(-13017)
                                                     .httpStatusCode(ZERO)
                                                     .value("no response available")
                                                     .message("Network receive fail")
                                                     .build();
        }

        assertThat(rdapHttpQuery.getErrorStatus()).isEqualTo(expectedStatus);
        assertThat(results.getAll()).contains(expectedResult);
    }

    @Test
    public void test_ConnectionTimeout_ReturnsErrorStatus10() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();
//    rdapHttpQuery.setResults(results);

        givenUri(HTTP);
        doReturn(1).when(config).getTimeout();
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withFixedDelay(2000)
                                                                    .withHeader("Content-Type",
                                                                        "application/rdap+JSON;encoding=UTF-8")
                                                                    .withBody(RDAP_RESPONSE)));

        assertThat(rdapHttpQuery.run()).isFalse();
        assertThat(rdapHttpQuery.getErrorStatus()).isEqualTo(ConnectionStatus.NETWORK_RECEIVE_FAIL);
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13017)
                                                                  .httpStatusCode(ZERO)
                                                                  .value("no response available")
                                                                  .message("Network receive fail")
                                                                  .build(queryContext));
    }

    @Test
    public void test_ServerRedirectLessThanRetries_Returns200() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();
//    rdapHttpQuery.setResults(results);

        String path1 = "/domain/test1.example";
        String path2 = "/domain/test2.example";
        String path3 = "/domain/test3.example";

        givenUri(HTTP, path1);
        stubFor(get(urlEqualTo(path1)).withScheme(HTTP).willReturn(temporaryRedirect(path2)));
        stubFor(get(urlEqualTo(path2)).withScheme(HTTP).willReturn(temporaryRedirect(path3)));
        stubFor(get(urlEqualTo(path3)).withScheme(HTTP)
                                      .willReturn(
                                          aResponse().withHeader("Content-Type", "application/rdap+JSON;encoding=UTF-8")
                                                     .withBody(RDAP_RESPONSE)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.getData()).isEqualTo(RDAP_RESPONSE);

        verify(exactly(1), getRequestedFor(urlEqualTo(path1)));
        verify(exactly(1), getRequestedFor(urlEqualTo(path2)));
        verify(exactly(1), getRequestedFor(urlEqualTo(path3)));
    }

    @Test
    public void test_ServerRedirectMoreThanRetries_ReturnsErrorStatus16() throws Exception {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String path1 = "/domain/test1.example";
        String path2 = "/domain/test2.example";
        String path3 = "/domain/test3.example";
        String path4 = "/domain/test4.example";

        URI uri1 = URI.create(LOCAL_8080 + path1);
        URI uri2 = URI.create(LOCAL_8080 + path2);
        URI uri3 = URI.create(LOCAL_8080 + path3);
        URI uri4 = URI.create(LOCAL_8080 + path4);

        doReturn(uri1).when(config).getUri();
        doReturn(2).when(config).getMaxRedirects(); // Only allow 2 redirects

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
            when(response1.statusCode()).thenReturn(REDIRECT);
            when(response1.body()).thenReturn("");
            when(response1.uri()).thenReturn(uri1);
            when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(uri2.toString())), (k, v) -> true));
            when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

            RDAPHttpRequest.SimpleHttpResponse response2 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
            when(response2.statusCode()).thenReturn(REDIRECT);
            when(response2.body()).thenReturn("");
            when(response2.uri()).thenReturn(uri2);
            when(response2.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(uri3.toString())), (k, v) -> true));
            when(response2.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

            RDAPHttpRequest.SimpleHttpResponse response3 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
            when(response3.statusCode()).thenReturn(REDIRECT);
            when(response3.body()).thenReturn("");
            when(response3.uri()).thenReturn(uri3);
            when(response3.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(uri4.toString())), (k, v) -> true));
            when(response3.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                        .thenReturn(response1);
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(any(QueryContext.class), eq(uri2), anyInt(), eq("GET"), eq(true)))
                        .thenReturn(response2);
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(any(QueryContext.class), eq(uri3), anyInt(), eq("GET"), eq(true)))
                        .thenReturn(response3);

            boolean result = rdapHttpQuery.run();

            assertThat(rdapHttpQuery.getErrorStatus()).isEqualTo(ConnectionStatus.TOO_MANY_REDIRECTS);
            assertThat(result).isFalse();
            assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                      .code(-13013)
                                                                      .value("no response available")
                                                                      .message("Too many HTTP redirects.")
                                                                      .build(queryContext));
        }
    }

    @Test
    public void testIsBlindlyCopyingParams() {
        RDAPValidatorConfiguration config = mock(RDAPValidatorConfiguration.class);
        URI originalUri = URI.create("http://example.com?param=value");
        when(config.getUri()).thenReturn(originalUri);

        RDAPHttpQuery rdapHttpQuery = new RDAPHttpQuery(config);

        // Create dataset service for QueryContext
        org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService datasetService =
            new org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock();
        datasetService.download(true);

        // Create QueryContext for thread-safe operations
        QueryContext queryContext = QueryContext.forTesting(config, datasetService);
        rdapHttpQuery.setQueryContext(queryContext);

        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        HttpHeaders headers = mock(HttpHeaders.class);
        when(headers.firstValue(LOCATION)).thenReturn(Optional.of("http://example.com/redirected?param=value"));

        boolean result = rdapHttpQuery.isBlindlyCopyingParams(headers);

        assertThat(result).isTrue();
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13004)
                                                                  .value("<location header value>")
                                                                  .message(
                                                                      "Response redirect contained query parameters copied from the request.")
                                                                  .build(queryContext));
    }

    @Test
    public void testIsBlindlyCopyingParams_NotCopied() {
        RDAPValidatorConfiguration config = mock(RDAPValidatorConfiguration.class);
        URI originalUri = URI.create("http://example.com?param=value");
        when(config.getUri()).thenReturn(originalUri);

        RDAPHttpQuery rdapHttpQuery = new RDAPHttpQuery(config);

        // Create dataset service for QueryContext
        org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService datasetService =
            new org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock();
        datasetService.download(true);

        // Create QueryContext for thread-safe operations
        QueryContext queryContext = QueryContext.forTesting(config, datasetService);
        rdapHttpQuery.setQueryContext(queryContext);

        RDAPValidatorResults results = queryContext.getResults();
        results.clear();
        HttpHeaders headers = mock(HttpHeaders.class);
        when(headers.firstValue(LOCATION)).thenReturn(Optional.of("http://example.com/redirected"));

        boolean result = rdapHttpQuery.isBlindlyCopyingParams(headers);

        assertThat(result).isFalse();
        assertThat(results.getAll()).doesNotContain(RDAPValidationResult.builder()
                                                                        .code(-13004)
                                                                        .value("<location header value>")
                                                                        .message(
                                                                            "Response redirect contained query parameters copied from the request.")
                                                                        .build(queryContext));
    }

    @Test
    public void testIsBlindlyCopyingParams_WithMockedResponses() throws Exception {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String path1 = "/domain/test1.example";
        String path2 = "/domain/test2.example";

        URI uri1 = URI.create(LOCAL_8080 + path1 + "?param=value");
        URI uri2 = URI.create(LOCAL_8080 + path2 + "?param=value");

        doReturn(uri1).when(config).getUri();

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);

        HttpHeaders headers1 = mock(HttpHeaders.class);
        when(headers1.firstValue(LOCATION)).thenReturn(Optional.of(uri2.toString()));

        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.headers()).thenReturn(headers1);
        when(response1.body()).thenReturn("{}");
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                        .thenReturn(response1);

            rdapHttpQuery.run();

            assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                      .code(-13004)
                                                                      .value("<location header value>")
                                                                      .message(
                                                                          "Response redirect contained query parameters copied from the request.")
                                                                      .build(queryContext));
        }
    }

    @Test
    public void test_RedirectWithoutLocationHeader_BreaksLoop() {
        String path1 = "/domain/test1.example";

        givenUri(HTTP, path1);
        stubFor(get(urlEqualTo(path1)).withScheme(HTTP)
                                      .willReturn(
                                          aResponse().withStatus(REDIRECT))); // Redirect status without Location header

        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        assertThat(rdapHttpQuery.run()).isFalse();
        List<URI> redirects = rdapHttpQuery.getRedirects();
        assertThat(redirects).isEmpty(); // No redirects should be followed
    }

    @Test
    public void test_NoContentType_ErrorCode13000AddedInResults() throws Exception {
        RDAPValidatorConfiguration config = mock(RDAPValidatorConfiguration.class);
        URI testUri = URI.create("https://example.com/domain/example.com");
        when(config.getUri()).thenReturn(testUri);
        when(config.getTimeout()).thenReturn(30);
        when(config.getMaxRedirects()).thenReturn(5);

        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        try (MockedStatic<RDAPHttpRequest> httpRequestMock = Mockito.mockStatic(RDAPHttpRequest.class)) {

            // DNS resolution now happens through QueryContext's DNSCacheResolver instance
            // No need to mock DNS calls for this test case

            Map<String, List<String>> headers = new HashMap<>();
            headers.put("Content-Type", List.of("application/json")); // Not application/rdap+JSON

            String responseBody = "{\"objectClassName\": \"domain\"}";

            RDAPHttpRequest.SimpleHttpResponse response = mock(RDAPHttpRequest.SimpleHttpResponse.class);
            when(response.statusCode()).thenReturn(200);
            when(response.body()).thenReturn(responseBody);
            when(response.headers()).thenReturn(HttpHeaders.of(headers, (k, v) -> true));
            when(response.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

            httpRequestMock.when(() -> RDAPHttpRequest.makeRequest(any(QueryContext.class), any(URI.class), anyInt(), anyString(), anyBoolean()))
                           .thenReturn(response);

            RDAPHttpQuery query = new RDAPHttpQuery(config);
            query.setQueryContext(queryContext);
            query.run();

            assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                      .code(-13000)
                                                                      .value("application/json")
                                                                      .message(
                                                                          "The content-type header does not contain the application/rdap+json media type.")
                                                                      .build(queryContext));

            assertThat(results.getAll()).hasSize(1);
        }
    }

    @Test
    public void test_InvalidJson_ErrorCode13001AddedInResults() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"objectClassName\"}";
        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(response)));

        assertThat(rdapHttpQuery.run()).isFalse();
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13001)
                                                                  .value("response body not given")
                                                                  .message("The response was not valid JSON.")
                                                                  .build(queryContext));
    }

    @Test
    public void test_InvalidHttpStatus_ErrorCode13002AddedInResults() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String path = "/nameservers?ip=.*";
        String response = "{\"nameserverSearchResults\": [ {\"objectClassName\":\"nameserver\"} ]}";
        givenUri(HTTP);
        stubFor(
            get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP).willReturn(aResponse().withStatus(403).withBody(response)));

        assertThat(
            rdapHttpQuery.run()).isFalse(); // Client errors (4xx) should cause early termination
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13002)
                                                                  .value("403")
                                                                  .message(
                                                                      "The HTTP status code was neither 200 nor 404.")
                                                                  .build(queryContext));
    }

    public static Object[][] clientErrorStatusCodes() {
        return new Object[][]{{400}, {401}, {403}, {409}, {422}, {499}};
    }

    public static Object[][] serverErrorStatusCodes() {
        return new Object[][]{{500}, {502}, {503}, {504}};
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clientErrorStatusCodes")
    public void test_ClientErrorStatus_CausesEarlyTermination(int statusCode) {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"nameserverSearchResults\": [ {\"objectClassName\":\"nameserver\"} ]}";
        givenUri(HTTP);
        stubFor(
            get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                .willReturn(aResponse().withStatus(statusCode).withBody(response)));

        // Client errors (4xx) should cause early termination (except 404)
        assertThat(rdapHttpQuery.run()).isFalse();
        
        // Error -13002 should still be recorded
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13002)
                                                                  .value(String.valueOf(statusCode))
                                                                  .message(
                                                                      "The HTTP status code was neither 200 nor 404.")
                                                                  .build(queryContext));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("serverErrorStatusCodes")
    public void test_ServerErrorStatus_ContinuesValidation(int statusCode) {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"nameserverSearchResults\": [ {\"objectClassName\":\"nameserver\"} ]}";
        givenUri(HTTP);
        stubFor(
                get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                        .willReturn(aResponse().withStatus(statusCode).withBody(response)));

        // Server errors (5xx) now continue validation without blocking the query flow
        // -12107/-12108 checks are only applied for 404 responses via addErrorsTo404RdapResponse()
        assertThat(rdapHttpQuery.run()).isTrue();

        // Error -13002 should still be recorded
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                .code(-13002)
                .value(String.valueOf(statusCode))
                .message(
                        "The HTTP status code was neither 200 nor 404.")
                .build(queryContext));
    }


    @Test
    public void test_400ErrorSpecifically_DocumentsIntendedBehavior() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"errorCode\": 400, \"title\": \"Bad Request\", \"description\": [\"Invalid domain name\"]}";
        givenUri(HTTP);
        stubFor(
            get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                .willReturn(aResponse().withStatus(400)
                    .withHeader("Content-Type", "application/rdap+json")
                    .withBody(response)));

        // 400 Bad Request should cause early termination - the request is malformed
        // and no further validation is meaningful
        assertThat(rdapHttpQuery.run()).isFalse();
        
        // Verify the appropriate error was recorded
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13002)
                                                                  .value("400")
                                                                  .message(
                                                                      "The HTTP status code was neither 200 nor 404.")
                                                                  .build(queryContext));
    }

    @Test
    public void test_404Error_ContinuesValidation() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"errorCode\": 404, \"title\": \"Not Found\", \"description\": [\"Domain not found\"]}";
        givenUri(HTTP);
        stubFor(
                get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                        .willReturn(aResponse().withStatus(404)
                                .withHeader("Content-Type", "application/rdap+json")
                                .withBody(response)));

        // 404 is a valid status code — run() succeeds, error validation happens
        // later via addErrorsTo404RdapResponse() called from RDAPValidator
        assertThat(rdapHttpQuery.run()).isTrue();

        // Should NOT have error -13002 for 404 (since 404 is an accepted status code)
        assertThat(results.getAll()).noneMatch(result -> result.getCode() == -13002);
    }


    @ParameterizedTest(name = "{0}")
    @MethodSource("serverTlsErrors")
    public void test_WithHttpsCertificateError_ReturnsAppropriateErrorStatus(String url,
                                                                             ConnectionStatus expectedStatus) {
        // Skip in CI due to external dependency and network restrictions
        if (System.getenv("GITHUB_ACTIONS") != null || System.getenv("CI") != null) {
            throw new TestAbortedException("Skipping external SSL test in CI environment");
        }

        // These need to be set before the first call to RDAPHttpQuery.run()
        System.setProperty("com.sun.net.ssl.checkRevocation", "true");
        System.setProperty("com.sun.security.enableCRLDP", "true");
        Security.setProperty("ocsp.enable", "true");
        System.setProperty("jdk.tls.client.enableSessionTicketExtension", "false");
        System.setProperty("jdk.tls.disableCompression", "true");
        doReturn(URI.create(url)).when(config).getUri();

        assertThat(rdapHttpQuery.run()).isFalse();

        // getErrorStatus() returns ConformanceError (ConnectionStatus implements it).
        ConformanceError actual = rdapHttpQuery.getErrorStatus();
        // This test relies on external public endpoints (e.g. expired.badssl.com).
        // Behind a VPN, corporate proxy, or TLS-inspection appliance, the TLS
        // handshake can fail BEFORE the certificate is evaluated, yielding
        // HANDSHAKE_FAILED instead of the expected certificate-specific status.
        // Treat that as an environment-induced condition and skip, so the build
        // remains reproducible for the general public.
        if (actual == ConnectionStatus.HANDSHAKE_FAILED
                && expectedStatus != ConnectionStatus.HANDSHAKE_FAILED) {
            throw new TestAbortedException(
                    "Skipping: TLS handshake failed before certificate evaluation "
                            + "(likely VPN/proxy/network interception of external endpoint " + url + ")");
        }
        assertThat(actual).isEqualTo(expectedStatus);
    }


    @Test
    public void test_WithHttpsExpiredCertificate_GtldProfileV3_Reports13011And66009() {
        // Drives the real request path against a server with an expired leaf certificate.
        if (System.getenv("GITHUB_ACTIONS") != null || System.getenv("CI") != null) {
            throw new TestAbortedException("Skipping external SSL test in CI environment");
        }
        String url = "https://expired.badssl.com";
        doReturn(URI.create(url)).when(config).getUri();
        doReturn(true).when(config).useGtldProfileV3();
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        assertThat(rdapHttpQuery.run()).isFalse();
        ConformanceError actual = rdapHttpQuery.getErrorStatus();
        if (actual == ConnectionStatus.HANDSHAKE_FAILED) {
            throw new TestAbortedException("Skipping: TLS handshake failed before certificate evaluation "
                + "(likely VPN/proxy/network interception of external endpoint " + url + ")");
        }
        assertThat(actual).isEqualTo(ConnectionStatus.EXPIRED_CERTIFICATE);
        assertThat(results.getAll()).extracting(RDAPValidationResult::getCode).contains(-13011, -66009);
        assertThat(results.getAll()).filteredOn(r -> r.getCode() == -66009)
            .extracting(RDAPValidationResult::getValue, RDAPValidationResult::getMessage)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(url, "The TLS certificate has expired."));
    }

    @Test
    public void test_HandleRequestException_ExpiredCertificate_GtldProfileV3_Adds66009() {
        doReturn(URI.create("https://rdap.example.com/domain/test.example")).when(config).getUri();
        doReturn(true).when(config).useGtldProfileV3();
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        ConnectionStatus status = RDAPHttpRequest.handleRequestException(queryContext, expiredCertificateException(), true);

        assertThat(status).isEqualTo(ConnectionStatus.EXPIRED_CERTIFICATE);
        assertThat(results.getAll()).extracting(RDAPValidationResult::getCode).containsExactlyInAnyOrder(-13011, -66009);
        assertThat(results.getAll()).filteredOn(r -> r.getCode() == -66009)
            .extracting(RDAPValidationResult::getValue, RDAPValidationResult::getMessage)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(
                "https://rdap.example.com/domain/test.example", "The TLS certificate has expired."));
    }

    @Test
    public void test_HandleRequestException_ExpiredCertificate_NotGtldProfileV3_Only13011() {
        doReturn(URI.create("https://rdap.example.com/domain/test.example")).when(config).getUri();
        doReturn(false).when(config).useGtldProfileV3();
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        RDAPHttpRequest.handleRequestException(queryContext, expiredCertificateException(), true);

        assertThat(results.getAll()).extracting(RDAPValidationResult::getCode).containsExactly(-13011);
    }

    @Test
    public void test_HandleRequestException_ExpiredCertificate_NoRecordError_NoResults() {
        doReturn(URI.create("https://rdap.example.com/domain/test.example")).when(config).getUri();
        doReturn(true).when(config).useGtldProfileV3();
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        RDAPHttpRequest.handleRequestException(queryContext, expiredCertificateException(), false);

        assertThat(results.getAll()).isEmpty();
    }

    @Test
    public void test_HandleRequestException_ExpiredCertificate_NonHttpsUri_Only13011() {
        // Guards the literal profile requirement ("if the scheme of the URI is HTTPS"),
        // even though a certificate exception can only arise over TLS on this path.
        doReturn(URI.create("http://rdap.example.com/domain/test.example")).when(config).getUri();
        doReturn(true).when(config).useGtldProfileV3();
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        ConnectionStatus status = RDAPHttpRequest.handleRequestException(queryContext, expiredCertificateException(), true);

        assertThat(status).isEqualTo(ConnectionStatus.EXPIRED_CERTIFICATE);
        assertThat(results.getAll()).extracting(RDAPValidationResult::getCode).containsExactly(-13011);
    }

    @Test
    public void test_HandleRequestException_ExpiredCertificate_NullConfig_Only13011() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();
        QueryContext noConfigContext = Mockito.spy(queryContext);
        doReturn(null).when(noConfigContext).getConfig();

        ConnectionStatus status = RDAPHttpRequest.handleRequestException(noConfigContext, expiredCertificateException(), true);

        assertThat(status).isEqualTo(ConnectionStatus.EXPIRED_CERTIFICATE);
        assertThat(results.getAll()).extracting(RDAPValidationResult::getCode).containsExactly(-13011);
    }

    private static Exception expiredCertificateException() {
        javax.net.ssl.SSLHandshakeException handshake =
            new javax.net.ssl.SSLHandshakeException("PKIX path validation failed");
        handshake.initCause(new java.security.cert.CertificateExpiredException("NotAfter: Jan 1 00:00:00 2020"));
        return new java.io.IOException("request failed", handshake);
    }

    @Test
    public void checkWithQueryType_ObjectClassNameInJsonResponse_IsOk() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(RDAP_RESPONSE)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.validateStructureByQueryType(RDAPQueryType.DOMAIN)).isTrue();

    }

    @Test
    public void checkWithQueryType_NoObjectClassNameInJsonResponse_ReturnsErrorCode13003InResults() {
        givenUri(HTTP);
        String response = "{\"NoObjectClassName\": \"domain\"}";
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.validateStructureByQueryType(RDAPQueryType.DOMAIN)).isFalse();
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13003)
                                                                  .value(response)
                                                                  .message(
                                                                      "The response does not have an objectClassName string.")
                                                                  .build(queryContext));
    }

    @Test
    public void test_WithJsonArray() {
        String path = "/nameservers?ip=.*";
        String response = "{\"nameserverSearchResults\": [ {\"objectClassName\":\"nameserver\"} ]}";
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        givenUri(HTTP, path);
        stubFor(get(urlEqualTo(path)).withScheme(HTTP)
                                     .willReturn(
                                         aResponse().withHeader("Content-Type", "application/rdap+JSON;encoding=UTF-8")
                                                    .withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.getData()).isEqualTo(response);
        assertThat(rdapHttpQuery.hasNameserverSearchResults()).isTrue();
    }

    @Test
    public void checkWithQueryType_JsonResponseIsAnArray_IsOk() {
        String path = "/nameservers?ip=.*";
        String response = "{\"nameserverSearchResults\": [ {\"objectClassName\":\"nameserver\"} ]}";
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        givenUri(HTTP, path);
        stubFor(get(urlEqualTo(path)).withScheme(HTTP)
                                     .willReturn(
                                         aResponse().withHeader("Content-Type", "application/rdap+JSON;encoding=UTF-8")
                                                    .withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.validateStructureByQueryType(RDAPQueryType.NAMESERVERS)).isTrue();
    }

    @Test
    public void checkWithQueryType_JsonResponseIsNotAnArray_ReturnsErrorCode13003InResults() {
        String path = "/nameservers?ip=.*";
        String response = "{\"nameserverSearchResults\": { \"objectClassName\":\"nameserver\" }}";
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        givenUri(HTTP, path);
        stubFor(get(urlEqualTo(path)).withScheme(HTTP)
                                     .willReturn(
                                         aResponse().withHeader("Content-Type", "application/rdap+JSON;encoding=UTF-8")
                                                    .withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.validateStructureByQueryType(RDAPQueryType.NAMESERVERS)).isFalse();
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-13003)
                                                                  .value(response)
                                                                  .message(
                                                                      "The response does not have an objectClassName string.")
                                                                  .build(queryContext));
    }

    @Test
    public void checkWithQueryType_JsonResponseIsNotAnArray_ReturnsErrorCode12610InResults() {
        String path = "/nameservers?ip=.*";
        String response = "{\"nameserverSearchResults\": { \"objectClassName\":\"nameserver\" }}";
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        // enable 2024 profile
        doReturn(true).when(config).useRdapProfileFeb2024();

        givenUri(HTTP, path);
        stubFor(get(urlEqualTo(path)).withScheme(HTTP)
                                     .willReturn(
                                         aResponse().withHeader("Content-Type", "application/rdap+JSON;encoding=UTF-8")
                                                    .withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.validateStructureByQueryType(RDAPQueryType.NAMESERVERS)).isFalse();
        assertThat(results.getAll()).contains(RDAPValidationResult.builder()
                                                                  .code(-12610)
                                                                  .value(response)
                                                                  .message(
                                                                      "The nameserverSearchResults structure is required.")
                                                                  .build(queryContext));

        // disable 2024 profile after testing
        doReturn(false).when(config).useRdapProfileFeb2024();
    }

    @Test
    public void jsonResponseValid_ReturnsFalseUsingNoObjectClassName() {
        String path = "/nameservers?ip=.*";
        String response = "{\"nameserverSearchResults\": { \"objectClassName\":\"nameserver\" }}";

        givenUri(HTTP, path);
        stubFor(get(urlEqualTo(path)).withScheme(HTTP)
                                     .willReturn(
                                         aResponse().withHeader("Content-Type", "application/rdap+JSON;encoding=UTF-8")
                                                    .withBody(response)));

        assertThat(rdapHttpQuery.jsonResponseValid()).isFalse();
    }

    @Test
    public void jsonResponseValid_TopLevelObjectClassNameMissing_ReturnsFalse() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"entities\": [{\"objectClassName\": \"entity\"}]}";
        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.jsonResponseValid()).isFalse();
    }

    @Test
    public void jsonResponseValid_EntitiesListInvalid_ReturnsFalse() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"objectClassName\": \"domain\", \"entities\": [\"invalidElement\"]}";
        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.jsonResponseValid()).isFalse();
    }

    @Test
    public void jsonResponseValid_NameserversListInvalid_ReturnsFalse() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"objectClassName\": \"domain\", \"nameservers\": [\"invalidElement\"]}";
        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.jsonResponseValid()).isFalse();
    }

    @Test
    public void jsonResponseValid_ValidTopLevelAndNestedEntities_ReturnsTrue() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"objectClassName\": \"domain\", \"entities\": [{\"objectClassName\": \"entity\"}]}";
        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.jsonResponseValid()).isTrue();
    }

    @Test
    public void jsonResponseValid_ValidTopLevelAndNestedNameservers_ReturnsTrue() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String response = "{\"objectClassName\": \"domain\", \"nameservers\": [{\"objectClassName\": \"nameserver\"}]}";
        givenUri(HTTP);
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                                             .willReturn(aResponse().withHeader("Content-Type",
                                                 "application/rdap+JSON;encoding=UTF-8").withBody(response)));

        assertThat(rdapHttpQuery.run()).isTrue();
        assertThat(rdapHttpQuery.jsonResponseValid()).isTrue();
    }

    @Test
    public void testGetRedirects_NoRedirects() {
        doReturn(URI.create("http://example.com")).when(config).getUri();
        stubFor(get(urlEqualTo("/")).willReturn(
            aResponse().withHeader("Content-Type", "application/rdap+JSON;encoding=UTF-8").withBody("{}")));
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        rdapHttpQuery.run();

        List<URI> redirects = rdapHttpQuery.getRedirects();
        assertThat(redirects).isEmpty();
    }

    @Test
    public void testGetRedirects_WithRedirects() throws Exception {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String path1 = "/domain/test1.example";
        String path2 = "/domain/test2.example";
        String path3 = "/domain/test3.example";

        URI uri1 = URI.create(LOCAL_8080 + path1);
        URI uri2 = URI.create(LOCAL_8080 + path2);
        URI uri3 = URI.create(LOCAL_8080 + path3);

        doReturn(uri1).when(config).getUri();

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        RDAPHttpRequest.SimpleHttpResponse response2 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        RDAPHttpRequest.SimpleHttpResponse response3 = mock(RDAPHttpRequest.SimpleHttpResponse.class);

        HttpHeaders headers1 = mock(HttpHeaders.class);
        HttpHeaders headers2 = mock(HttpHeaders.class);
        HttpHeaders headers3 = mock(HttpHeaders.class);

        when(response1.statusCode()).thenReturn(302);
        when(response1.headers()).thenReturn(headers1);
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);
        when(headers1.firstValue(LOCATION)).thenReturn(Optional.of(uri2.toString()));

        when(response2.statusCode()).thenReturn(302);
        when(response2.headers()).thenReturn(headers2);
        when(response2.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);
        when(headers2.firstValue(LOCATION)).thenReturn(Optional.of(uri3.toString()));

        when(response3.statusCode()).thenReturn(HTTP_OK);
        when(response3.headers()).thenReturn(headers3);
        when(response3.body()).thenReturn("{}");
        when(response3.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);
        when(headers3.allValues("Content-Type")).thenReturn(List.of("application/rdap+JSON"));

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(any(QueryContext.class), any(URI.class), anyInt(), anyString(), anyBoolean()))
                        .thenReturn(response1, response2, response3);

            rdapHttpQuery.run();
            List<URI> redirects = rdapHttpQuery.getRedirects();
            assertThat(redirects).containsExactly(uri2, uri3);
        }
    }

    @Test
    public void test_HandleRequestException_Timeout() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        doReturn(URI.create(HTTP_TEST_EXAMPLE)).when(config).getUri();
        doReturn(1).when(config).getTimeout();

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            RDAPHttpRequest.SimpleHttpResponse timeoutResponse = mock(RDAPHttpRequest.SimpleHttpResponse.class);
            when(timeoutResponse.getConnectionStatusCode()).thenReturn(ConnectionStatus.CONNECTION_FAILED);

            mockedStatic.when(
                            () -> RDAPHttpRequest.makeRequest(any(QueryContext.class), any(URI.class), anyInt(), anyString(), anyBoolean()))
                        .thenReturn(timeoutResponse);

            rdapHttpQuery.run();
            assertThat(rdapHttpQuery.getErrorStatus()).isEqualTo(ConnectionStatus.CONNECTION_FAILED);
        }
    }

    @Test
    public void test_AnalyzeIOException_ExpiredCertificate() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        doReturn(URI.create(HTTP_TEST_EXAMPLE)).when(config).getUri();
        doReturn(PAUSE).when(config).getTimeout();

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            RDAPHttpRequest.SimpleHttpResponse expiredCertResponse = mock(RDAPHttpRequest.SimpleHttpResponse.class);
            when(expiredCertResponse.getConnectionStatusCode()).thenReturn(ConnectionStatus.EXPIRED_CERTIFICATE);

            mockedStatic.when(
                            () -> RDAPHttpRequest.makeRequest(any(QueryContext.class), any(URI.class), anyInt(), anyString(), anyBoolean()))
                        .thenReturn(expiredCertResponse);

            rdapHttpQuery.run();
            assertThat(rdapHttpQuery.getErrorStatus()).isEqualTo(ConnectionStatus.EXPIRED_CERTIFICATE);
        }
    }


    @Test
    public void testValidateIfContainsErrorCode_HttpStatus200_ReturnsTrue() {
        String response = "{\"errorCode\":404,\"rdapConformance\":[\"rdap_level_0\"]}";
        assertThat(rdapHttpQuery.validateIfContainsErrorCode(200, response)).isTrue();
    }

    @Test
    public void testValidateIfContainsErrorCode_NullResponse_ReturnsFalse() {
        assertThat(rdapHttpQuery.validateIfContainsErrorCode(404, null)).isFalse();
    }

    @Test
    public void testValidateIfContainsErrorCode_BlankResponse_ReturnsFalse() {
        assertThat(rdapHttpQuery.validateIfContainsErrorCode(404, " ")).isFalse();
    }

    @Test
    public void testValidateIfContainsErrorCode_ValidJsonWithoutRequiredKeys_ReturnsFalse() {
        String response = "{\"lang\":\"en-US\",\"title\":\"Error processing request\"}";
        assertThat(rdapHttpQuery.validateIfContainsErrorCode(404, response)).isFalse();
    }

    @Test
    public void testValidateIfContainsErrorCode_ValidJsonWithRequiredKeys_ReturnsTrue() {
        String response = "{\"errorCode\":404,\"rdapConformance\":[\"rdap_level_0\"]}";
        assertThat(rdapHttpQuery.validateIfContainsErrorCode(404, response)).isTrue();
    }

    @Test
    public void testValidateIfContainsErrorCode_InvalidJson_ReturnsFalse() {
        String response = "{\"errorCode\":404,\"rdapConformance\":";
        assertThat(rdapHttpQuery.validateIfContainsErrorCode(404, response)).isFalse();
    }

    @Test
    public void testValidateIfContainsErrorCode500_InvalidJson_ReturnsFalse() {
        String response = "{\"errorCode\":500,\"rdapConformance\":";
        assertThat(rdapHttpQuery.validateIfContainsErrorCode(500, response)).isFalse();
    }


    // More code coverage for verifyIfObjectClassPropExits
    @Test
    public void testVerifyIfObjectClassPropExits_EmptyList_ReturnsTrue() {
        List<?> propertyCollection = List.of();
        assertThat(rdapHttpQuery.verifyIfObjectClassPropExits(propertyCollection, "entities")).isTrue();
    }

    @Test
    public void testVerifyIfObjectClassPropExits_ValidObjects_ReturnsTrue() {
        List<Map<String, Object>> propertyCollection = List.of(
            Map.of("objectClassName", "domain", "entities", List.of(Map.of("objectClassName", "entity"))),
            Map.of("objectClassName", "nameserver"));
        assertThat(rdapHttpQuery.verifyIfObjectClassPropExits(propertyCollection, "entities")).isTrue();
    }

    @Test
    public void testVerifyIfObjectClassPropExits_MissingObjectClassName_ReturnsFalse() {
        List<Map<String, Object>> propertyCollection = List.of(
            Map.of("entities", List.of(Map.of("objectClassName", "entity"))), Map.of("objectClassName", "nameserver"));
        assertThat(rdapHttpQuery.verifyIfObjectClassPropExits(propertyCollection, "entities")).isFalse();
    }

    @Test
    public void testVerifyIfObjectClassPropExits_InvalidNestedStructure_ReturnsFalse() {
        List<Map<String, Object>> propertyCollection = List.of(
            Map.of("objectClassName", "domain", "entities", List.of(Map.of("invalidKey", "value"))),
            Map.of("objectClassName", "nameserver"));
        assertThat(rdapHttpQuery.verifyIfObjectClassPropExits(propertyCollection, "entities")).isFalse();
    }

    @Test
    public void testVerifyIfObjectClassPropExits_NonMapElement_ReturnsFalse() {
        List<?> propertyCollection = List.of(Map.of("objectClassName", "domain"), "invalidElement");
        assertThat(rdapHttpQuery.verifyIfObjectClassPropExits(propertyCollection, "entities")).isFalse();
    }

    @Test
    public void test_RedirectToLocalhost_IsBlocked() throws Exception {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        String path1 = "/domain/test1.example";
        URI uri1 = URI.create("http://external.example.com" + path1);
        URI localhostUri = URI.create("http://127.0.0.1:8080/domain/secret");

        doReturn(uri1).when(config).getUri();

        // Re-enable SSRF protection for this specific test
        rdapHttpQuery.ssrfProtectionEnabled = true;

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(localhostUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);

            rdapHttpQuery.run();

            // The redirect to 127.0.0.1 should be blocked
            List<URI> redirects = rdapHttpQuery.getRedirects();
            assertThat(redirects).isEmpty(); // No redirects should be followed
        }
    }

    @Test
    public void test_RedirectToPrivateIP_IsBlocked() throws Exception {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        URI uri1 = URI.create("http://external.example.com/domain/test.example");
        URI privateUri = URI.create("http://10.0.0.1/admin");

        doReturn(uri1).when(config).getUri();

        rdapHttpQuery.ssrfProtectionEnabled = true;

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(privateUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);

            rdapHttpQuery.run();

            List<URI> redirects = rdapHttpQuery.getRedirects();
            assertThat(redirects).isEmpty();
        }
    }

    @Test
    public void test_isIPv6UniqueLocalAddress_FdPrefix_ReturnsTrue() throws Exception {
        InetAddress fdAddress = InetAddress.getByName("fd12:3456:789a::1");
        assertThat(RDAPHttpQuery.isIPv6UniqueLocalAddress(fdAddress)).isTrue();
    }

    @Test
    public void test_isIPv6UniqueLocalAddress_FcPrefix_ReturnsTrue() throws Exception {
        InetAddress fcAddress = InetAddress.getByName("fc00::1");
        assertThat(RDAPHttpQuery.isIPv6UniqueLocalAddress(fcAddress)).isTrue();
    }

    @Test
    public void test_isIPv6UniqueLocalAddress_DeprecatedSiteLocal_ReturnsFalse() throws Exception {
        // fec0::/10 is covered by isSiteLocalAddress(), not by our ULA check
        InetAddress siteLocal = InetAddress.getByName("fec0::1");
        assertThat(RDAPHttpQuery.isIPv6UniqueLocalAddress(siteLocal)).isFalse();
    }

    @Test
    public void test_isIPv6UniqueLocalAddress_PublicIPv6_ReturnsFalse() throws Exception {
        InetAddress publicAddr = InetAddress.getByName("2001:db8::1");
        assertThat(RDAPHttpQuery.isIPv6UniqueLocalAddress(publicAddr)).isFalse();
    }

    @Test
    public void test_isIPv6UniqueLocalAddress_IPv4_ReturnsFalse() throws Exception {
        InetAddress ipv4 = InetAddress.getByName("192.168.1.1");
        assertThat(RDAPHttpQuery.isIPv6UniqueLocalAddress(ipv4)).isFalse();
    }

    @Test
    public void test_isIPv6UniqueLocalAddress_Loopback_ReturnsFalse() throws Exception {
        InetAddress loopback = InetAddress.getByName("::1");
        assertThat(RDAPHttpQuery.isIPv6UniqueLocalAddress(loopback)).isFalse();
    }

    @Test
    public void test_RedirectToIPv6ULA_IsBlocked() throws Exception {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        URI uri1 = URI.create("http://external.example.com/domain/test.example");
        URI ulaUri = URI.create("http://[fd12:3456:789a::1]/admin");

        doReturn(uri1).when(config).getUri();

        // Re-enable SSRF protection for this specific test
        rdapHttpQuery.ssrfProtectionEnabled = true;

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(ulaUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);

            rdapHttpQuery.run();

            // The redirect to fd12:3456:789a::1 (ULA) should be blocked
            List<URI> redirects = rdapHttpQuery.getRedirects();
            assertThat(redirects).isEmpty();
        }
    }

    @Test
    public void test_RedirectToPublicIPInConfiguredBlockedCidr_IsBlocked() throws Exception {
        queryContext.getResults().clear();

        URI uri1 = URI.create("http://external.example.com/domain/test.example");
        // TEST-NET-1 (RFC 5737): globally "public" as far as the JDK is concerned
        URI orgUri = URI.create("http://192.0.2.77/internal/acl-protected");

        doReturn(uri1).when(config).getUri();
        rdapHttpQuery.ssrfProtectionEnabled = true;
        queryContext.setSsrfBlockedCidrs(List.of("192.0.2.0/24", "2001:db8::/32"));

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(orgUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);

            rdapHttpQuery.run();

            assertThat(rdapHttpQuery.getRedirects()).isEmpty();
        }
    }

    @Test
    public void test_RedirectToPublicIPv6InConfiguredBlockedCidr_IsBlocked() throws Exception {
        queryContext.getResults().clear();

        URI uri1 = URI.create("http://external.example.com/domain/test.example");
        URI orgUri = URI.create("http://[2001:db8:0:270::173]/internal");

        doReturn(uri1).when(config).getUri();
        rdapHttpQuery.ssrfProtectionEnabled = true;
        queryContext.setSsrfBlockedCidrs(List.of("2001:db8::/32"));

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(orgUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);

            rdapHttpQuery.run();

            assertThat(rdapHttpQuery.getRedirects()).isEmpty();
        }
    }

    @Test
    public void test_RedirectToPublicIPInConfiguredBlockedCidr_AllowlistTakesPrecedence() throws Exception {
        queryContext.getResults().clear();

        URI uri1 = URI.create("http://external.example.com/domain/test.example");
        URI qaUri = URI.create("http://192.0.2.77/domain/test.example");

        doReturn(uri1).when(config).getUri();
        rdapHttpQuery.ssrfProtectionEnabled = true;
        queryContext.setSsrfBlockedCidrs(List.of("192.0.2.0/24"));
        queryContext.addSsrfAllowedHost("192.0.2.77");

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(qaUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        RDAPHttpRequest.SimpleHttpResponse response2 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response2.statusCode()).thenReturn(200);
        when(response2.body()).thenReturn(RDAP_RESPONSE);
        when(response2.uri()).thenReturn(qaUri);
        when(response2.headers()).thenReturn(
                HttpHeaders.of(Map.of("Content-Type", List.of("application/rdap+json")), (k, v) -> true));
        when(response2.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(qaUri), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response2);

            rdapHttpQuery.run();

            assertThat(rdapHttpQuery.getRedirects()).containsExactly(qaUri);
        }
    }

    /**
     * Allowlist entries are stored as hostnames; the redirect gate must honour them by name
     * even when every address the name resolves to is private or inside a blocked CIDR.
     */
    /**
     * Redirect to a hostname on the hostname blocklist is refused even though the name resolves
     * to an address that is otherwise allowed; with the same name allowlisted it is followed
     * (allowlist > hostname blocklist).
     */
    @Test
    public void test_RedirectToBlocklistedHostname_IsBlocked_UnlessAllowlisted() throws Exception {
        String localName = java.net.InetAddress.getLocalHost().getHostName();
        boolean resolvable;
        try {
            resolvable = java.net.InetAddress.getAllByName(localName).length > 0;
        } catch (java.net.UnknownHostException e) {
            resolvable = false;
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(
                !"localhost".equalsIgnoreCase(localName) && resolvable,
                "No usable local hostname for this test");

        URI uri1 = URI.create("http://external.example.com/domain/test.example");
        URI blockedUri = URI.create("http://" + localName + "/domain/test.example");

        doReturn(uri1).when(config).getUri();
        rdapHttpQuery.ssrfProtectionEnabled = true;
        queryContext.setSsrfProtectionEnabled(true); // hostname policy lives in the context
        // Let every resolved address through so only the hostname rule can block the hop
        for (java.net.InetAddress a : java.net.InetAddress.getAllByName(localName)) {
            queryContext.addSsrfAllowedHost(a.getHostAddress());
        }
        queryContext.setSsrfBlockedHosts(List.of(localName));

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(blockedUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        RDAPHttpRequest.SimpleHttpResponse response2 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response2.statusCode()).thenReturn(200);
        when(response2.body()).thenReturn(RDAP_RESPONSE);
        when(response2.uri()).thenReturn(blockedUri);
        when(response2.headers()).thenReturn(
                HttpHeaders.of(Map.of("Content-Type", List.of("application/rdap+json")), (k, v) -> true));
        when(response2.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(blockedUri), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response2);

            queryContext.getResults().clear();
            rdapHttpQuery.run();
            assertThat(rdapHttpQuery.getRedirects())
                    .as("hop to blocklisted hostname must not be followed").isEmpty();

            // Same name allowlisted: the hop is followed again
            queryContext.addSsrfAllowedHost(localName);
            queryContext.getResults().clear();
            rdapHttpQuery.run();
            assertThat(rdapHttpQuery.getRedirects()).containsExactly(blockedUri);
        }
    }

    @Test
    public void test_RedirectToAllowlistedHostname_IsNotBlocked_EvenIfResolvedIpIsBlocked() throws Exception {
        String localName = java.net.InetAddress.getLocalHost().getHostName();
        java.net.InetAddress[] resolved;
        try {
            resolved = java.net.InetAddress.getAllByName(localName);
        } catch (java.net.UnknownHostException e) {
            resolved = new java.net.InetAddress[0];
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(
                !"localhost".equalsIgnoreCase(localName) && resolved.length > 0,
                "No usable local hostname for this test");

        queryContext.getResults().clear();
        URI uri1 = URI.create("http://external.example.com/domain/test.example");
        URI qaUri = URI.create("http://" + localName + "/domain/test.example");

        doReturn(uri1).when(config).getUri();
        rdapHttpQuery.ssrfProtectionEnabled = true;
        // Block every address the name resolves to, then allowlist the name itself
        queryContext.setSsrfBlockedCidrs(
                java.util.Arrays.stream(resolved).map(java.net.InetAddress::getHostAddress).toList());
        queryContext.addSsrfAllowedHost(localName.toUpperCase());

        RDAPHttpRequest.SimpleHttpResponse response1 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response1.statusCode()).thenReturn(REDIRECT);
        when(response1.body()).thenReturn("");
        when(response1.uri()).thenReturn(uri1);
        when(response1.headers()).thenReturn(
                HttpHeaders.of(Map.of(LOCATION, List.of(qaUri.toString())), (k, v) -> true));
        when(response1.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        RDAPHttpRequest.SimpleHttpResponse response2 = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(response2.statusCode()).thenReturn(200);
        when(response2.body()).thenReturn(RDAP_RESPONSE);
        when(response2.uri()).thenReturn(qaUri);
        when(response2.headers()).thenReturn(
                HttpHeaders.of(Map.of("Content-Type", List.of("application/rdap+json")), (k, v) -> true));
        when(response2.getConnectionStatusCode()).thenReturn(ConnectionStatus.SUCCESS);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri1), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response1);
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(qaUri), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(response2);

            rdapHttpQuery.run();

            assertThat(rdapHttpQuery.getRedirects()).containsExactly(qaUri);
        }
    }

    @Test
    public void test_NoResponse_SsrfBlocked_DoesNotEmit13002() throws Exception {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        URI uri = URI.create("http://10.0.0.1/domain/test.example");
        doReturn(uri).when(config).getUri();

        // Simulate what RDAPHttpRequest returns when SSRF blocks the connection:
        // a SimpleHttpResponse with statusCode=0 and UNKNOWN_HOST
        RDAPHttpRequest.SimpleHttpResponse blockedResponse = mock(RDAPHttpRequest.SimpleHttpResponse.class);
        when(blockedResponse.statusCode()).thenReturn(0);
        when(blockedResponse.body()).thenReturn("");
        when(blockedResponse.uri()).thenReturn(uri);
        when(blockedResponse.headers()).thenReturn(HttpHeaders.of(Map.of(), (k, v) -> true));
        when(blockedResponse.getConnectionStatusCode()).thenReturn(ConnectionStatus.UNKNOWN_HOST);

        try (MockedStatic<RDAPHttpRequest> mockedStatic = mockStatic(RDAPHttpRequest.class)) {
            mockedStatic.when(() -> RDAPHttpRequest.makeRequest(
                            any(QueryContext.class), eq(uri), anyInt(), eq("GET"), eq(true)))
                    .thenReturn(blockedResponse);

            rdapHttpQuery.run();

            // -13002 must NOT be emitted when there is no HTTP response
            assertThat(results.getAll())
                    .as("SSRF-blocked (null response) must not emit -13002")
                    .noneMatch(r -> r.getCode() == -13002);
        }
    }

    @Test
    public void test429AfterRetries_Emits13022NotGeneric13002() {
        RDAPValidatorResults results = queryContext.getResults();
        results.clear();

        givenUri(HTTP);
        // Retry-After: 1 keeps the retry backoff short (1+1=2s) instead of the 30s fallback
        stubFor(get(urlEqualTo(REQUEST_PATH)).withScheme(HTTP)
                .willReturn(aResponse()
                        .withStatus(429)
                        .withHeader("Retry-After", "1")
                        .withHeader("Content-Type", "application/rdap+json")));

        // 429 is a 4xx -> early termination after retries are exhausted
        assertThat(rdapHttpQuery.run()).isFalse();

        assertThat(results.getAll())
                .anyMatch(r -> r.getCode() == -13022
                        && "Query failed due to excessive rate limiting by the server.".equals(r.getMessage()));
        assertThat(results.getAll())
                .noneMatch(r -> r.getCode() == -13002);
    }
}