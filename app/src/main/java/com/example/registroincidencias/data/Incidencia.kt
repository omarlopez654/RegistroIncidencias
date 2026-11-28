package com.example.registroincidencias.data

import kotlinx.serialization.Serializable

@Serializable
data class Incidencia(
    val articulo: String,
    val cantidad: Int,
    val precioUnitario: Double,
    val descuentoPorcentaje: Double,
    val subtotal: Double,
    val descuento: Double,
    val iva: Double,
    val total: Double,
    val imagenUri: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null
)
