package com.example.registroincidencias.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal

class CalculadoraTotalesTest {
    @Test
    fun calculaTotalConIvaDelDieciseisPorCiento() {
        val resultado = CalculadoraTotales.calcular(cantidad = 2, precioUnitario = 100.0, descuentoPorcentaje = 0.0)
        assertEquals(BigDecimal("232.00"), resultado.total)
        assertEquals(BigDecimal("32.00"), resultado.iva)
    }

    @Test
    fun aplicaDescuentoAntesDelIva() {
        val resultado = CalculadoraTotales.calcular(cantidad = 1, precioUnitario = 100.0, descuentoPorcentaje = 10.0)
        assertEquals(BigDecimal("10.00"), resultado.descuento)
        assertEquals(BigDecimal("14.40"), resultado.iva)
        assertEquals(BigDecimal("104.40"), resultado.total)
    }

    @Test
    fun rechazaCantidadNegativa() {
        assertThrows(IllegalArgumentException::class.java) {
            CalculadoraTotales.calcular(cantidad = -1, precioUnitario = 100.0, descuentoPorcentaje = 0.0)
        }
    }

    @Test
    fun rechazaDescuentoMayorA100PorCiento() {
        assertThrows(IllegalArgumentException::class.java) {
            CalculadoraTotales.calcular(cantidad = 1, precioUnitario = 100.0, descuentoPorcentaje = 101.0)
        }
    }
}
