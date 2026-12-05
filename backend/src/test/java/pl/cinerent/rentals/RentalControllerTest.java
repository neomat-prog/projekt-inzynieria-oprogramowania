package pl.cinerent.rentals;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.cinerent.common.config.CineRentProperties;
import pl.cinerent.common.config.SecurityConfig;
import pl.cinerent.common.web.GlobalExceptionHandler;

/** HTTP mapping of the counter API: security, validation and ORA-200xx -> 409. */
@WebMvcTest(RentalController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(CineRentProperties.class)
@TestPropertySource(properties = {
    "cinerent.jwt.secret=test-secret-test-secret-test-secret-1234",
    "cinerent.jwt.ttl=PT1H",
    "cinerent.notifications.from=noreply@test"
})
class RentalControllerTest {

    private static final String BODY = """
        {"customerId": 1017, "barcodes": ["KDR10001"], "paymentMethod": "CASH"}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RentalService service;

    @Test
    void requiresToken() throws Exception {
        mvc.perform(post("/api/rentals").contentType(MediaType.APPLICATION_JSON).content(BODY))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void frontendOnGitHubPagesPassesCorsPreflight() throws Exception {
        mvc.perform(options("/api/rentals")
                .header("Origin", "https://neomat-prog.github.io")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "https://neomat-prog.github.io"));
    }

    @Test
    void otherOriginFailsCorsPreflight() throws Exception {
        mvc.perform(options("/api/rentals")
                .header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "POST"))
            .andExpect(status().isForbidden());
    }

    @Test
    void customerRoleIsForbidden() throws Exception {
        mvc.perform(post("/api/rentals").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void limitExceededInDatabaseIsConflict() throws Exception {
        when(service.checkOut(any())).thenThrow(new UncategorizedSQLException("check_out", "{? = call ...}",
            new SQLException("ORA-20011: Rental limit exceeded (5)\nORA-06512: at line 1", "72000", 20011)));

        mvc.perform(post("/api/rentals").contentType(MediaType.APPLICATION_JSON).content(BODY)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLERK"))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.detail").value("Rental limit exceeded (5)"));
    }

    @Test
    void emptyBarcodesAreRejected() throws Exception {
        mvc.perform(post("/api/rentals").contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerId\": 1017, \"barcodes\": []}")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLERK"))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION"));
    }
}
