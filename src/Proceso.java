import java.awt.*;
import java.util.Random;

class Proceso {
    static int contadorIds = 1;
    String id;
    Estado estado;
    int tiempoLlegada, tiempoRafaga, tiempoRestante, deadline, memoriaRequerida;
    boolean esForeground;
    int tiempoInicio = -1, tiempoFinalizacion = -1, tiempoEspera = 0;
    Color color;

    public Proceso(int tiempoActual, int maxMemoria) {
        // Genera un proceso con propiedades aleatorias
        Random rand = new Random();
        this.id = "PID-" + (1000 + contadorIds++);
        this.estado = Estado.NUEVO;
        this.tiempoLlegada = tiempoActual;
        this.tiempoRafaga = rand.nextInt(10) + 5;
        this.tiempoRestante = this.tiempoRafaga;
        this.deadline = tiempoActual + tiempoRafaga + rand.nextInt(15) + 5;
        this.memoriaRequerida = rand.nextInt(200) + 50;
        this.esForeground = rand.nextBoolean();
        this.color = new Color(rand.nextInt(155) + 100, rand.nextInt(155) + 100, rand.nextInt(255));
    }

    public int getTurnaround() {
        return tiempoFinalizacion - tiempoLlegada;
    }

    public int getResponseTime() {
        return (tiempoInicio == -1) ? -1 : (tiempoInicio - tiempoLlegada);
    }
}
