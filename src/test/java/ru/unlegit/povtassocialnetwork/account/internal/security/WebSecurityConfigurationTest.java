package ru.unlegit.povtassocialnetwork.account.internal.security;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import ru.unlegit.povtassocialnetwork.account.AccountAccess;
import ru.unlegit.povtassocialnetwork.account.AccountStatus;
import ru.unlegit.povtassocialnetwork.account.UserAccount;
import ru.unlegit.povtassocialnetwork.account.internal.dto.AccountDetailsResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.RegisterAccountRequest;
import ru.unlegit.povtassocialnetwork.account.internal.repository.RefreshSessionRepository;
import ru.unlegit.povtassocialnetwork.account.internal.repository.UserAccountRepository;
import ru.unlegit.povtassocialnetwork.account.internal.service.TokenService;
import ru.unlegit.povtassocialnetwork.account.internal.service.AccountService;
import ru.unlegit.povtassocialnetwork.account.internal.web.AccountController;
import ru.unlegit.povtassocialnetwork.support.BusinessConflictException;
import ru.unlegit.povtassocialnetwork.web.ApiExceptionHandler;
import ru.unlegit.povtassocialnetwork.web.ApiProblems;
import ru.unlegit.povtassocialnetwork.account.internal.web.LoginController;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitConfig(WebSecurityConfigurationTest.SecurityTestConfiguration.class)
@WebAppConfiguration
@FieldDefaults(level = AccessLevel.PRIVATE)
class WebSecurityConfigurationTest {
    private static final String EMAIL = "student@example.test";
    private static final String PASSWORD = "fixture-password";

    @Autowired
    WebApplicationContext context;
    @Autowired
    UserAccountRepository accounts;
    @Autowired
    PasswordEncoder encoder;
    @Autowired
    AccountService securedAccountService;
    @Autowired
    ObjectMapper json;

    MockMvc mvc;
    AccountService accountService;
    UserAccount account;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        accountService = AopTestUtils.getUltimateTargetObject(securedAccountService);
        reset(accountService);
        account = new UserAccount();
        ReflectionTestUtils.setField(account, "userId", 42L);
        account.setEmail(EMAIL);
        account.setAccountStatus(AccountStatus.ACTIVE);
        account.setPasswordHash("{pbkdf2@SpringSecurity_v5_8}"
                + Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(PASSWORD));
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        when(accounts.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(account));
        when(accounts.findByEmailIgnoreCase("Student@example.test")).thenReturn(Optional.of(account));
    }

    @Test
    void requiresAuthenticationForApplicationRoutes() throws Exception {
        mvc.perform(get("/protected").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    private String bearer() throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"Student@example.test\",\"password\":\"fixture-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshExpiresAt").isNotEmpty())
                .andReturn();
        assertNull(result.getRequest().getSession(false));
        return "Bearer " + json.readTree(result.getResponse().getContentAsString()).get("accessToken").asString();
    }

    @Test
    void rejectsWrongPasswordsAndInactiveAccounts() throws Exception {
        assertTrue(encoder.encode(PASSWORD).startsWith("{pbkdf2@SpringSecurity_v5_8}"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@example.test\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
        String token = bearer();
        account.setAccountStatus(AccountStatus.DISABLED);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@example.test\",\"password\":\"fixture-password\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/protected").header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsUnknownAndMissingRefreshTokens() throws Exception {
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"unknown\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsExpiredToken(@Autowired JwtEncoder jwtEncoder) throws Exception {
        var claims = JwtClaimsSet.builder().subject("42").expiresAt(Instant.now().minusSeconds(10)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var expired = jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
        mvc.perform(get("/protected").header("Authorization", "Bearer " + expired.getTokenValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void requiresValidBearerTokenForWrites() throws Exception {
        String token = bearer();
        mvc.perform(post("/protected").with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isUnauthorized());
        int signature = token.lastIndexOf('.') + 1;
        String altered = token.substring(0, signature) + (token.charAt(signature) == 'A' ? 'B' : 'A')
                + token.substring(signature + 1);
        mvc.perform(post("/protected").header("Authorization", altered))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/protected").header("Authorization", token))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatesApiRequestsUsingProblemDetailsAndTheStoredPrincipal() throws Exception {
        mvc.perform(get("/api/accounts/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        when(accountService.getOwnAccount(42L)).thenReturn(new AccountDetailsResponse(42L, EMAIL, null, "ACTIVE"));
        mvc.perform(get("/api/accounts/me").param("actorId", "999").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(42));
        verify(accountService).getOwnAccount(42L);
    }

    @Test
    void registersAnonymousClients() throws Exception {
        when(accountService.register(any())).thenReturn(new AccountDetailsResponse(42L, EMAIL, null, "ACTIVE"));

        mvc.perform(post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"student@example.test\",\"password\":\"fixture-password\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist());
        verify(accountService).register(new RegisterAccountRequest(EMAIL, PASSWORD));
    }

    @Test
    void returnsFieldErrorsAndHidesUnparseableBodyContents() throws Exception {
        mvc.perform(post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"invalid\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("password")));

        mvc.perform(post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"DO_NOT_ECHO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body must contain valid JSON"));
    }

    @Test
    void validatesPathAndPagingParametersAndReturnsStablePageMetadata() throws Exception {
        mvc.perform(get("/api/accounts/-1/profile").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("userId"));
        mvc.perform(get("/api/accounts/me/affiliations").param("size", "101").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));

        when(accountService.getOwnAffiliations(42L, PageRequest.of(0, 20, Sort.by("affiliationId"))))
                .thenReturn(Page.empty(PageRequest.of(0, 20)));
        mvc.perform(get("/api/accounts/me/affiliations").header("Authorization", bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page.size").value(20));
    }

    @Test
    void mapsMissingResourcesAndBusinessConflictsAndHidesSqlDetails() throws Exception {
        when(accountService.getOwnAccount(42L)).thenThrow(new NoSuchElementException("Account not found"));
        mvc.perform(get("/api/accounts/me").header("Authorization", bearer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Account not found"));

        when(accountService.register(any())).thenThrow(new BusinessConflictException("Email is already registered"));
        mvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@example.test\",\"password\":\"fixture-password\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email is already registered"));

        reset(accountService);
        when(accountService.register(any())).thenThrow(new DataIntegrityViolationException("SQL details"));
        mvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@example.test\",\"password\":\"fixture-password\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The operation conflicts with stored data"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({AccountSecurityConfiguration.class, WebSecurityConfiguration.class, ProtectedEndpoint.class,
            AccountController.class, AccountAccess.class, ApiProblems.class, ApiExceptionHandler.class, LoginController.class,
            TokenService.class})
    static class SecurityTestConfiguration {
        @Bean
        RefreshSessionRepository refreshSessions() {
            return mock(RefreshSessionRepository.class);
        }

        @Bean
        UserAccountRepository accounts() {
            return mock(UserAccountRepository.class);
        }

        @Bean
        ru.unlegit.povtassocialnetwork.support.ResponseReader reader() {
            return mock(ru.unlegit.povtassocialnetwork.support.ResponseReader.class);
        }

        @Bean
        AccountService accountService() {
            return mock(AccountService.class);
        }

        @Bean
        ObjectMapper json() {
            return JsonMapper.builder().build();
        }
    }

    @TestComponent
    @RestController
    static class ProtectedEndpoint {
        @GetMapping("/protected")
        String read() {
            return "OK";
        }

        @PostMapping("/protected")
        String write() {
            return "OK";
        }
    }
}
