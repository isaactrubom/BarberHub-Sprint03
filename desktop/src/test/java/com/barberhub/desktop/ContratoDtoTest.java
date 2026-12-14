package com.barberhub.desktop;

import com.barberhub.desktop.api.HttpApiCliente;
import com.barberhub.desktop.modelo.Dto;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.File;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prueba SDD: los DTOs de la app de escritorio coinciden con el contrato OpenAPI.
 * 1) Cada esquema del contrato que usa la app tiene un record con EXACTAMENTE los mismos campos.
 * 2) Todos los ejemplos de respuesta del contrato se pueden leer con esos records sin campos desconocidos.
 */
class ContratoDtoTest {

    static final JsonNode CONTRATO;
    static final ObjectMapper ESTRICTO = HttpApiCliente.JSON.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    static {
        try {
            CONTRATO = new ObjectMapper(new YAMLFactory()).readTree(new File("../api/barberhub_openapi.yaml"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static Class<?> dto(String esquema) {
        return Arrays.stream(Dto.class.getDeclaredClasses()).filter(c -> c.getSimpleName().equals(esquema))
                .findFirst().orElse(null);
    }

    @Test
    void cadaEsquemaTieneUnRecordConLosMismosCampos() {
        List<String> comprobados = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> it = CONTRATO.at("/components/schemas").fields();
        while (it.hasNext()) {
            var e = it.next();
            Class<?> c = dto(e.getKey());
            if (c == null || !c.isRecord() || !e.getValue().has("properties")) continue;
            Set<String> contrato = new java.util.TreeSet<>();
            e.getValue().get("properties").fieldNames().forEachRemaining(contrato::add);
            Set<String> record = Arrays.stream(c.getRecordComponents()).map(RecordComponent::getName)
                    .collect(Collectors.toCollection(java.util.TreeSet::new));
            // Las peticiones pueden omitir campos opcionales que la app no envía, pero nunca inventarlos
            if (e.getKey().endsWith("Peticion")) assertTrue(contrato.containsAll(record), e.getKey() + ": " + record);
            else assertEquals(contrato, record, "El DTO " + e.getKey() + " no coincide con el contrato");
            comprobados.add(e.getKey());
        }
        assertTrue(comprobados.size() >= 25, "Esquemas comprobados: " + comprobados);
    }

    @TestFactory
    List<DynamicTest> todosLosEjemplosSeLeenConLosDtos() {
        List<DynamicTest> pruebas = new ArrayList<>();
        CONTRATO.get("paths").fields().forEachRemaining(ruta -> ruta.getValue().fields().forEachRemaining(op -> {
            op.getValue().path("responses").fields().forEachRemaining(resp -> {
                JsonNode contenido = resp.getValue().path("content").path("application/json");
                JsonNode schema = contenido.path("schema");
                boolean lista = "array".equals(schema.path("type").asText());
                String ref = (lista ? schema.path("items") : schema).path("$ref").asText();
                Class<?> c = ref.isEmpty() ? null : dto(ref.substring(ref.lastIndexOf('/') + 1));
                if (c == null) return;
                contenido.path("examples").fields().forEachRemaining(ej -> pruebas.add(DynamicTest.dynamicTest(
                        op.getKey().toUpperCase() + " " + ruta.getKey() + " " + resp.getKey() + " · " + ej.getKey(), () -> {
                            JsonNode valor = ej.getValue().get("value");
                            if (lista) {
                                for (JsonNode n : valor) ESTRICTO.treeToValue(n, c);
                            } else {
                                ESTRICTO.treeToValue(valor, c);
                            }
                        })));
            });
        }));
        assertTrue(pruebas.size() > 50);
        return pruebas;
    }
}
