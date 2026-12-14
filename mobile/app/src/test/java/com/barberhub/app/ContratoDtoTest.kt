package com.barberhub.app

import com.barberhub.app.data.remoto.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.yaml.snakeyaml.Yaml
import java.io.File

/**
 * Prueba SDD de la app Android: los DTOs (Dtos.kt) cumplen el contrato api/barberhub_openapi.yaml.
 * - Cada ejemplo de respuesta del contrato se lee con su DTO en modo ESTRICTO (una clave que el DTO
 *   no tenga hace fallar la prueba).
 * - Los datos del modo demo (assets/contrato_ejemplos.json) son exactamente los ejemplos del contrato.
 */
class ContratoDtoTest {

    private val estricto = Json { ignoreUnknownKeys = false }

    private val dtos: Map<String, KSerializer<*>> = mapOf(
        "Error" to ErrorRespuesta.serializer(), "Mensaje" to Mensaje.serializer(),
        "AuthRespuesta" to AuthRespuesta.serializer(), "Usuario" to Usuario.serializer(),
        "Barberia" to Barberia.serializer(), "DiaEspecial" to DiaEspecial.serializer(),
        "Servicio" to Servicio.serializer(), "Barbero" to Barbero.serializer(),
        "JornadaSemanal" to JornadaSemanal.serializer(), "Disponibilidad" to Disponibilidad.serializer(),
        "DisponibilidadBarberos" to DisponibilidadBarberos.serializer(), "Reserva" to Reserva.serializer(),
        "ListaReservas" to ListaReservas.serializer(),
    )

    @Suppress("UNCHECKED_CAST")
    private val contrato: Map<String, Any?> = Yaml().load(File("../../api/barberhub_openapi.yaml").readText())

    private fun aJson(v: Any?): JsonElement = when (v) {
        null -> JsonNull
        is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to aJson(it.value) })
        is List<*> -> JsonArray(v.map { aJson(it) })
        is Number -> JsonPrimitive(v)
        is Boolean -> JsonPrimitive(v)
        else -> JsonPrimitive(v.toString())
    }

    @Suppress("UNCHECKED_CAST")
    private fun ejemplos(): List<Triple<String, String, JsonElement>> {
        val res = mutableListOf<Triple<String, String, JsonElement>>()
        (contrato["paths"] as Map<String, Map<String, Any?>>).forEach { (ruta, ops) ->
            ops.forEach { (metodo, op) ->
                ((op as? Map<String, Any?>)?.get("responses") as? Map<String, Any?>)?.forEach { (codigo, r) ->
                    val c = ((r as Map<String, Any?>)["content"] as? Map<String, Any?>)?.get("application/json") as? Map<String, Any?>
                    val schema = c?.get("schema") as? Map<String, Any?> ?: return@forEach
                    val lista = schema["type"] == "array"
                    val ref = ((if (lista) schema["items"] else schema) as Map<String, Any?>)["\$ref"] as? String ?: return@forEach
                    val nombre = ref.substringAfterLast('/')
                    (c["examples"] as? Map<String, Map<String, Any?>>)?.forEach { (n, ej) ->
                        res += Triple("${metodo.uppercase()} $ruta $codigo $n", (if (lista) "[]" else "") + nombre, aJson(ej["value"]))
                    }
                }
            }
        }
        return res
    }

    @Test
    fun losEjemplosDelContratoSeLeenConLosDtosEnModoEstricto() {
        var comprobados = 0
        for ((clave, esquema, valor) in ejemplos()) {
            val ser = dtos[esquema.removePrefix("[]")] ?: continue
            val s = if (esquema.startsWith("[]")) ListSerializer(ser) else ser
            runCatching { estricto.decodeFromJsonElement(s, valor) }
                .onFailure { throw AssertionError("$clave no cumple el DTO $esquema: ${it.message}") }
            comprobados++
        }
        assertTrue("Ejemplos comprobados: $comprobados", comprobados >= 50)
    }

    @Test
    fun losDatosDelModoDemoSonLosEjemplosDelContrato() {
        val asset = Json.parseToJsonElement(File("src/main/assets/contrato_ejemplos.json").readText()) as JsonObject
        val delContrato = ejemplos().associate { it.first to it.third }
        assertEquals(delContrato.keys, asset.keys)
        delContrato.forEach { (k, v) -> assertEquals("Ejemplo $k desactualizado en el modo demo", v.toString(), asset[k].toString()) }
    }
}
