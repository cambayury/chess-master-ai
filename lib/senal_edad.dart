import 'dart:convert';
import 'dart:io' show Platform;

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Franja de edad que Google Play comparte donde la ley lo
/// exige (California, Brasil, Alabama...). Se guarda solo en el telefono.
class RangoEdad {
  final int edadMin;
  final int? edadMax;
  final DateTime fecha;

  const RangoEdad(this.edadMin, this.edadMax, this.fecha);

  bool get esMenor => edadMin < 18;
}

class SenalEdad {
  static const _canal = MethodChannel('chess_master_ia/edad');
  static const _clave = 'senal_edad_v1';
  static const _vigencia = Duration(days: 365);
  static bool _enCurso = false;

  /// Se llama al abrir la app. Si ya hay una senal guardada de menos de un
  /// ano, no vuelve a pedirla. Si algo falla, no guarda nada y lo intenta
  /// de nuevo la proxima vez que se abra la app.
  static Future<void> comprobar() async {
    if (!Platform.isAndroid || _enCurso) return;
    _enCurso = true;
    try {
      final prefs = await SharedPreferences.getInstance();
      final guardada = _leerDe(prefs);
      if (guardada != null &&
          DateTime.now().difference(guardada.fecha) < _vigencia) {
        return;
      }
      final r = await _canal.invokeMapMethod<String, dynamic>('comprobar');
      if (kDebugMode) debugPrint('SenalEdad: $r');
      if (r != null &&
          r['obligatoria'] == true &&
          r['compartida'] == true &&
          r['edadMin'] is int) {
        await prefs.setString(
          _clave,
          jsonEncode({
            'edadMin': r['edadMin'],
            'edadMax': r['edadMax'],
            'fecha': DateTime.now().millisecondsSinceEpoch,
          }),
        );
      }
    } catch (e) {
      if (kDebugMode) debugPrint('SenalEdad: $e');
    } finally {
      _enCurso = false;
    }
  }

  /// Devuelve la franja guardada, o null si no hay.
  static Future<RangoEdad?> leer() async {
    final prefs = await SharedPreferences.getInstance();
    return _leerDe(prefs);
  }

  static RangoEdad? _leerDe(SharedPreferences prefs) {
    final texto = prefs.getString(_clave);
    if (texto == null) return null;
    try {
      final d = jsonDecode(texto) as Map<String, dynamic>;
      return RangoEdad(
        d['edadMin'] as int,
        d['edadMax'] as int?,
        DateTime.fromMillisecondsSinceEpoch(d['fecha'] as int),
      );
    } catch (_) {
      return null;
    }
  }
}