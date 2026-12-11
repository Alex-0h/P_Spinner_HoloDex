package mx.edu.tesoem.g7s12.p_spinner;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/**
 * Lee la inclinacion del telefono (sensor de gravedad) para el paralaje 3D
 * de la ficha: al inclinar el equipo, la imagen y el proyector se desplazan en
 * sentidos opuestos y dan sensacion de profundidad.
 *
 * Entrega valores normalizados entre -1 y 1 ya suavizados (filtro paso bajo).
 * Si el equipo no tiene sensor de gravedad usa el acelerometro; si tampoco,
 * simplemente no hace nada.
 */
public class SensorInclinacion implements SensorEventListener {

    public interface Oyente {
        void inclinacion(float x, float y);
    }

    private static final float SUAVIZADO = 0.12f;

    private final SensorManager sensores;
    private final Sensor sensor;
    private final Oyente oyente;
    private float x = 0f;
    private float y = 0f;
    private boolean activo = false;

    public SensorInclinacion(Context contexto, Oyente oyente) {
        this.oyente = oyente;
        sensores = contexto.getSystemService(SensorManager.class);
        Sensor elegido = null;
        if (sensores != null) {
            elegido = sensores.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if (elegido == null) {
                elegido = sensores.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
        }
        sensor = elegido;
    }

    public void iniciar() {
        if (sensor != null && !activo) {
            activo = sensores.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    public void detener() {
        if (activo) {
            sensores.unregisterListener(this);
            activo = false;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent evento) {
        // Con el telefono vertical, gravedad ~ (0, 9.8, 0). Se toma la desviacion.
        float gx = -evento.values[0] / SensorManager.GRAVITY_EARTH;
        float gy = (evento.values[1] / SensorManager.GRAVITY_EARTH) - 0.75f;
        gx = Math.max(-1f, Math.min(1f, gx * 2.2f));
        gy = Math.max(-1f, Math.min(1f, gy * 2.2f));
        x += (gx - x) * SUAVIZADO;
        y += (gy - y) * SUAVIZADO;
        oyente.inclinacion(x, y);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int precision) {
        // No se usa
    }
}
