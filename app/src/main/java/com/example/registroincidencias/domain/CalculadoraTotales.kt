package com.example.registroincidencias.domain

import java.math.BigDecimal
import java.math.RoundingMode

data class Totales(
    val subtotal: BigDecimal,
    val descuento: BigDecimal,
    val iva: BigDecimal,
    val total: BigDecimal
)

object CalculadoraTotales {
    fun calcular(cantidad: Int, precioUnitario: Double, descuentoPorcentaje: Double): Totales {
        require(cantidad >= 0) { "La cantidad no puede ser negativa." }
        require(precioUnitario.isFinite() && precioUnitario >= 0.0) {
            "El precio unitario debe ser un número válido y no negativo."
        }
        require(descuentoPorcentaje.isFinite() && descuentoPorcentaje in 0.0..100.0) {
            "El descuento debe estar entre 0 y 100%."
        }

        fun moneda(value: BigDecimal) = value.setScale(2, RoundingMode.HALF_UP)

        val subtotal = moneda(BigDecimal.valueOf(precioUnitario).multiply(BigDecimal.valueOf(cantidad.toLong())))
        val descuento = moneda(subtotal.multiply(BigDecimal.valueOf(descuentoPorcentaje))
            .divide(BigDecimal.valueOf(100)))
        val base = subtotal.subtract(descuento)
        val iva = moneda(base.multiply(BigDecimal("0.16")))
        return Totales(subtotal, descuento, iva, moneda(base.add(iva)))
    }
}
