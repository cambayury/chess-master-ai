package com.chessmasteria.chess_master_ia

import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CANAL_EDAD)
            .setMethodCallHandler { call, result ->
                if (call.method == "comprobar") {
                    comprobarEdad(result)
                } else {
                    result.notImplemented()
                }
            }
    }

    // Play Age Signals: pide la franja de edad solo donde la ley obliga
    // a compartirla (California, Brasil...). En el resto no se muestra nada.
    private fun comprobarEdad(result: MethodChannel.Result) {
        var respondido = false
        fun responder(datos: Map<String, Any?>) {
            if (!respondido) {
                respondido = true
                result.success(datos)
            }
        }
        fun fallar(e: Exception) {
            if (!respondido) {
                respondido = true
                result.error("EDAD", e.javaClass.simpleName + ": " + (e.message ?: ""), null)
            }
        }

        try {
            val manager: AgeSignalsManager = AgeSignalsManagerFactory.create(applicationContext)
            manager.getApplicableAgeFeatures(ApplicableAgeFeaturesRequest.builder().build())
                .addOnSuccessListener { funciones ->
                    if (!funciones.features().contains(ApplicableAgeFeature.MANDATORY_SHARING)) {
                        responder(mapOf("obligatoria" to false))
                    } else {
                        val acceso = AgeSignalsAccessRequest.builder()
                            .setActivity(this@MainActivity)
                            .build()
                        manager.requestAgeSignalsAccess(acceso)
                            .addOnSuccessListener { resultadoAcceso ->
                                val estado = resultadoAcceso.ageSignalsStatus()
                                if (estado != AgeSignalsStatus.SHARED) {
                                    responder(mapOf(
                                        "obligatoria" to true,
                                        "compartida" to false,
                                        "estado" to estado
                                    ))
                                } else {
                                    manager.checkAgeSignals(AgeSignalsRequest.builder().build())
                                        .addOnSuccessListener { senal ->
                                            responder(mapOf(
                                                "obligatoria" to true,
                                                "compartida" to true,
                                                "estado" to estado,
                                                "edadMin" to senal.ageLower(),
                                                "edadMax" to senal.ageUpper(),
                                                "fuente" to senal.ageRangeSource()
                                            ))
                                        }
                                        .addOnFailureListener { e -> fallar(e) }
                                }
                            }
                            .addOnFailureListener { e -> fallar(e) }
                    }
                }
                .addOnFailureListener { e -> fallar(e) }
        } catch (e: Exception) {
            fallar(e)
        }
    }

    companion object {
        private const val CANAL_EDAD = "chess_master_ia/edad"
    }
}