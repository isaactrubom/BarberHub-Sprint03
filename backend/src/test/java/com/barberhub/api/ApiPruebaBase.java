package com.barberhub.api;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.report.LevelResolver;
import com.atlassian.oai.validator.report.ValidationReport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.file.Path;

import static com.atlassian.oai.validator.mockmvc.OpenApiValidationMatchers.openApi;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base de las pruebas de la API: BD real recreada desde el script, reloj fijo y, en CADA
 * llamada, validación de la petición y la respuesta contra api/barberhub_openapi.yaml.
 * Si el backend devuelve un campo de más, de menos o con otro tipo, la prueba falla.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiPruebaBase {

    protected static final OpenApiInteractionValidator CONTRATO = OpenApiInteractionValidator
            .createForSpecificationUrl(Path.of("..", "api", "barberhub_openapi.yaml").toAbsolutePath().toUri().toString())
            .withBasePathOverride("/api/v1")
            .build();

    /** Para las pruebas de error enviamos peticiones inválidas a propósito: solo se valida la respuesta. */
    protected static final OpenApiInteractionValidator CONTRATO_RESPUESTA = OpenApiInteractionValidator
            .createForSpecificationUrl(Path.of("..", "api", "barberhub_openapi.yaml").toAbsolutePath().toUri().toString())
            .withBasePathOverride("/api/v1")
            .withLevelResolver(LevelResolver.create()
                    .withLevel("validation.request", ValidationReport.Level.IGNORE).build())
            .build();

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;

    @BeforeAll
    static void baseDeDatos() {
        BaseDatosPruebas.reiniciar();
    }

    protected JsonNode llamar(HttpMethod metodo, String ruta, String token, Object cuerpo, int estadoEsperado)
            throws Exception {
        MockHttpServletRequestBuilder r = request(metodo, "/api/v1" + ruta).contextPath("/api/v1")
                .accept(MediaType.APPLICATION_JSON);
        if (token != null) r.header("Authorization", "Bearer " + token);
        if (cuerpo != null) r.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(cuerpo));
        MvcResult res = mvc.perform(r)
                .andExpect(status().is(estadoEsperado))
                .andExpect(openApi().isValid(estadoEsperado < 400 ? CONTRATO : CONTRATO_RESPUESTA))
                .andReturn();
        String texto = res.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return texto.isEmpty() ? null : json.readTree(texto);
    }

    protected String token(String email) throws Exception {
        return llamar(HttpMethod.POST, "/auth/login", null,
                java.util.Map.of("email", email, "password", "Barber2026!"), 200).get("token").asText();
    }

    protected String alex() throws Exception { return token("alex.romero@mail.example"); }
    protected String laura() throws Exception { return token("laura.gomez@navajastudio.example"); }
}
