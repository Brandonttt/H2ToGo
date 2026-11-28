package com.htogo.shared.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Una falla momentánea del servidor se reintenta sola; un error real no. */
class ClienteHttpReintentoTest {

    private fun cliente(respuestas: List<HttpStatusCode>, llamadas: MutableList<String>) =
        crearClienteHttp("https://api.test/api/v1/", engine = MockEngine { req ->
            llamadas += req.method.value
            respond("{}", respuestas[(llamadas.size - 1).coerceAtMost(respuestas.size - 1)])
        })

    @Test
    fun getReintentaTras503YTerminaBien() = runTest {
        val llamadas = mutableListOf<String>()
        val r = cliente(listOf(HttpStatusCode.ServiceUnavailable, HttpStatusCode.ServiceUnavailable, HttpStatusCode.OK), llamadas)
            .get("pedidos/1")
        assertEquals(HttpStatusCode.OK, r.status)
        assertEquals(3, llamadas.size)
    }

    @Test
    fun postConErrorInternoNoSeReintenta() = runTest {
        val llamadas = mutableListOf<String>()
        val r = cliente(listOf(HttpStatusCode.InternalServerError), llamadas).post("pedidos")
        assertEquals(HttpStatusCode.InternalServerError, r.status)
        assertEquals(1, llamadas.size)
    }

    @Test
    fun postCon503SiSeReintenta() = runTest {
        val llamadas = mutableListOf<String>()
        val r = cliente(listOf(HttpStatusCode.ServiceUnavailable, HttpStatusCode.Created), llamadas).post("pedidos")
        assertEquals(HttpStatusCode.Created, r.status)
        assertEquals(2, llamadas.size)
    }
}
