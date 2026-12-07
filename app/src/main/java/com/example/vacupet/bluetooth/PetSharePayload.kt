package com.example.vacupet.bluetooth

import com.example.vacupet.data.Mascota
import org.json.JSONException
import org.json.JSONObject

data class PetSharePayload(
    val nombre: String,
    val especie: String,
    val cumpleanos: String,
    val vacunas: String,
    val infoExtra: String
) {
    fun toJsonLine(): String = JSONObject()
        .put("type", TYPE)
        .put("nombre", nombre)
        .put("especie", especie)
        .put("cumpleanos", cumpleanos)
        .put("vacunas", vacunas)
        .put("infoExtra", infoExtra)
        .toString()

    companion object {
        private const val TYPE = "mascota"

        fun fromMascota(mascota: Mascota) = PetSharePayload(
            nombre = mascota.nombre,
            especie = mascota.especie,
            cumpleanos = mascota.cumpleanos,
            vacunas = mascota.vacunas,
            infoExtra = mascota.infoExtra
        )

        fun fromJsonLine(value: String): PetSharePayload? {
            return try {
                val json = JSONObject(value)
                val nombre = json.optString("nombre").trim()
                val especie = json.optString("especie").trim()
                if (json.optString("type") != TYPE || nombre.isBlank() || especie.isBlank()) {
                    null
                } else {
                    PetSharePayload(
                        nombre = nombre,
                        especie = especie,
                        cumpleanos = json.optString("cumpleanos"),
                        vacunas = json.optString("vacunas"),
                        infoExtra = json.optString("infoExtra")
                    )
                }
            } catch (_: JSONException) {
                null
            }
        }
    }
}
