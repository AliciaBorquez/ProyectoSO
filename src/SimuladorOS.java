//Alicia Abigail Borquez Lapizco
//Luis Angel Vega Trinidad
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.PriorityQueue;



public class SimuladorOS extends JFrame {

    int NUM_CPUS = 2; // Numero de CPUs 
    private final int MEMORIA_TOTAL = 1024;
    private int tiempoSistema = 0;

    private PriorityQueue<Proceso> colaListos;
    private ArrayList<Proceso> listaTodos;
    private Proceso[] cpus;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JPanel panelMemoria, panelCpus;
    private JLabel lblTiempo;
    private Timer timerSimulacion;

    // Colores
    private final Color COLOR_FONDO = new Color(30, 30, 46);
    private final Color COLOR_TEXTO = new Color(205, 214, 244);
    private final Color COLOR_BORDE = new Color(137, 180, 250);
    private final Color COLOR_VERDE = new Color(166, 227, 161);
    private final Font FUENTE_TERMINAL = new Font("Monospaced", Font.BOLD, 12);

    public SimuladorOS() {
        setTitle("MONITOR DEL SISTEMA");
        setSize(1200, 800);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(COLOR_FONDO);

        colaListos = new PriorityQueue<>(Comparator.comparingInt(p -> p.deadline));
        listaTodos = new ArrayList<>();
        cpus = new Proceso[NUM_CPUS];

        // GUI
        JPanel panelTop = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panelTop.setBackground(COLOR_FONDO);
        panelTop.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, COLOR_BORDE));

        JButton btnAgregar = crearBotonEstilizado("[F2] NUEVA TAREA");
        JButton btnBloquear = crearBotonEstilizado("[I/O] INTERRUMPIR");
        JButton btnPausar = crearBotonEstilizado("PARAR/CONTINUAR");

        lblTiempo = new JLabel("TIEMPO ACTIVO: 00:00:00");
        lblTiempo.setForeground(COLOR_VERDE);
        lblTiempo.setFont(new Font("Monospaced", Font.BOLD, 16));

        panelTop.add(btnAgregar);
        panelTop.add(btnBloquear);
        panelTop.add(btnPausar);
        panelTop.add(Box.createHorizontalStrut(50));
        panelTop.add(lblTiempo);
        add(panelTop, BorderLayout.NORTH);

        // Layout Central
        panelCpus = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                drawCPUs(g);
            }
        };
        configurarPanel(panelCpus, "CPU (EDF PREEMPTIVO)");
        panelCpus.setPreferredSize(new Dimension(1200, 320));

        JPanel panelInferior = new JPanel(new BorderLayout());
        panelInferior.setBackground(COLOR_FONDO);

        panelMemoria = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                drawMemory(g);
            }
        };
        configurarPanel(panelMemoria, "MEMORIA");
        panelMemoria.setPreferredSize(new Dimension(350, 0));

        crearTablaEstilizada();
        JScrollPane scrollTabla = new JScrollPane(tabla);
        scrollTabla.setBackground(COLOR_FONDO);
        scrollTabla.getViewport().setBackground(COLOR_FONDO);
        scrollTabla.setBorder(crearBordeTitulo("PROCESOS"));

        JSplitPane splitInferior = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, panelMemoria, scrollTabla);
        splitInferior.setDividerLocation(350);
        splitInferior.setDividerSize(2);
        splitInferior.setBackground(COLOR_FONDO);
        splitInferior.setBorder(null);

        JSplitPane splitPrincipal = new JSplitPane(JSplitPane.VERTICAL_SPLIT, panelCpus, splitInferior);
        splitPrincipal.setDividerLocation(220);
        splitPrincipal.setDividerSize(2);
        splitPrincipal.setBackground(COLOR_FONDO);
        splitPrincipal.setBorder(null);

        add(splitPrincipal, BorderLayout.CENTER);

        // Eventos de las teclas de entradas
        btnAgregar.addActionListener(e -> crearProceso());
        btnBloquear.addActionListener(e -> gestionarBloqueo());
        btnPausar.addActionListener(e -> {
            if (timerSimulacion.isRunning())
                timerSimulacion.stop();
            else
                timerSimulacion.start();
        });

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0),
                "crear");
        getRootPane().getActionMap().put("crear", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                crearProceso();
            }
        });

        timerSimulacion = new Timer(1000, e -> cicloSistema());
        timerSimulacion.start();
    }

    // Ciclo principal
    private void cicloSistema() {
        tiempoSistema++;
        lblTiempo.setText(
                String.format("TIEMPO ACTIVO: %02d:%02d:%02d", tiempoSistema / 3600, (tiempoSistema % 3600) / 60,
                        tiempoSistema % 60));

        // Llenado de nucleos vacios
        for (int i = 0; i < NUM_CPUS; i++) {
            if (cpus[i] == null && !colaListos.isEmpty()) {
                Proceso p = colaListos.peek();
                if (hayMemoriaDisponible(p.memoriaRequerida)) {
                    colaListos.poll();
                    cpus[i] = p;
                    p.estado = Estado.EJECUTANDO;
                    if (p.tiempoInicio == -1)
                        p.tiempoInicio = tiempoSistema;
                }
            }
        }

        // Verificar si alguien en la cola tiene mejor deadline que alguien en CPU
        if (!colaListos.isEmpty()) {
            Proceso candidato = colaListos.peek();

            // Buscar la el proceso en CPU con el deadline más lejano (victima)
            int indexVictima = -1;
            int maxDeadline = -1;

            for (int i = 0; i < NUM_CPUS; i++) {
                if (cpus[i] != null) {
                    if (cpus[i].deadline > maxDeadline) {
                        maxDeadline = cpus[i].deadline;
                        indexVictima = i;
                    }
                }
            }

            if (indexVictima != -1 && candidato.deadline < maxDeadline) {
                Proceso victima = cpus[indexVictima];

                // Cálculo de memoria para el swap
                int memoriaUsadaActual = calcularMemoriaUsada();
                int memoriaProyectada = memoriaUsadaActual - victima.memoriaRequerida + candidato.memoriaRequerida;

                if (memoriaProyectada <= MEMORIA_TOTAL) {
                    // Sacar el proceso
                    cpus[indexVictima] = null;
                    victima.estado = Estado.LISTO;
                    colaListos.add(victima); // Vuelve a la cola

                    // Meter el candidato
                    colaListos.poll(); // Sacar de cola
                    cpus[indexVictima] = candidato;
                    candidato.estado = Estado.EJECUTANDO;

                    if (candidato.tiempoInicio == -1)
                        candidato.tiempoInicio = tiempoSistema;

                    System.out.println("PREEMPTIVO: " + candidato.id + " expropió a " + victima.id);
                }
            }
        }

        // Ejecucion del CPU
        for (int i = 0; i < NUM_CPUS; i++) {
            if (cpus[i] != null) {
                Proceso p = cpus[i];
                p.tiempoRestante--;
                if (p.tiempoRestante <= 0) {
                    p.estado = Estado.TERMINADO;
                    p.tiempoFinalizacion = tiempoSistema;
                    cpus[i] = null;
                }
            }
        }

        // Tiempo de espera
        for (Proceso p : listaTodos) {
            if (p.estado == Estado.LISTO)
                p.tiempoEspera++;
        }

        actualizarTabla();
        panelCpus.repaint();
        panelMemoria.repaint();
    }

    
    private int calcularMemoriaUsada() {
        int usada = 0;
        for (Proceso p : listaTodos) {
            if (p.estado == Estado.EJECUTANDO || p.estado == Estado.SUSPENDIDO) {
                usada += p.memoriaRequerida;
            }
        }
        return usada;
    }

    private boolean hayMemoriaDisponible(int requerida) {
        return (calcularMemoriaUsada() + requerida) <= MEMORIA_TOTAL;
    }

    // Estilos
    private JButton crearBotonEstilizado(String texto) {
        JButton btn = new JButton(texto);
        btn.setFont(FUENTE_TERMINAL);
        btn.setForeground(COLOR_FONDO);
        btn.setBackground(COLOR_BORDE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void configurarPanel(JPanel p, String titulo) {
        p.setBackground(COLOR_FONDO);
        p.setBorder(crearBordeTitulo(titulo));
    }

    private Border crearBordeTitulo(String titulo) {
        TitledBorder border = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(COLOR_BORDE, 1), titulo);
        border.setTitleColor(COLOR_TEXTO);
        border.setTitleFont(FUENTE_TERMINAL);
        return border;
    }

    //tabla
    private void crearTablaEstilizada() {
        String[] columnas = { "PID", "ESTADO", "LLEGADA", "BURST", "RESTANTE", "DEADLINE", "MEM(MB)", "ESPERA",
                "RETORNO" };
        modeloTabla = new DefaultTableModel(columnas, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(FUENTE_TERMINAL);
        tabla.setBackground(COLOR_FONDO);
        tabla.setForeground(COLOR_TEXTO);
        tabla.setGridColor(new Color(60, 60, 80));
        tabla.setRowHeight(25);
        tabla.setSelectionBackground(new Color(60, 60, 80));
        tabla.setSelectionForeground(Color.WHITE);

        JTableHeader header = tabla.getTableHeader();
        header.setBackground(COLOR_FONDO);
        header.setForeground(COLOR_BORDE);
        header.setFont(FUENTE_TERMINAL);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, COLOR_BORDE));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        tabla.setDefaultRenderer(Object.class, centerRenderer);
    }

    //Método para suspender
    private void gestionarBloqueo() {
        int fila = tabla.getSelectedRow();
        if (fila == -1)
            return;
        String id = (String) modeloTabla.getValueAt(fila, 0);
        Proceso p = buscarProceso(id);
        if (p == null || p.estado == Estado.TERMINADO)
            return;

        if (p.estado == Estado.EJECUTANDO) {
            p.estado = Estado.SUSPENDIDO;
            for (int i = 0; i < NUM_CPUS; i++) {
                if (cpus[i] == p) {
                    cpus[i] = null;
                    break;
                }
            }
        } else if (p.estado == Estado.SUSPENDIDO) {
            p.estado = Estado.LISTO;
            colaListos.add(p);
        }
        actualizarTabla();
    }

    private Proceso buscarProceso(String id) {
        for (Proceso p : listaTodos)
            if (p.id.equals(id))
                return p;
        return null;
    }

    private void crearProceso() {
        Proceso nuevo = new Proceso(tiempoSistema, MEMORIA_TOTAL);
        nuevo.estado = Estado.LISTO;
        listaTodos.add(nuevo);
        colaListos.add(nuevo);
        actualizarTabla();
    }

    private void actualizarTabla() {
        int seleccion = tabla.getSelectedRow();
        modeloTabla.setRowCount(0);
        for (Proceso p : listaTodos) {
            modeloTabla.addRow(new Object[] {
                    p.id, p.estado, p.tiempoLlegada, p.tiempoRafaga, p.tiempoRestante, p.deadline, p.memoriaRequerida,
                    p.tiempoEspera, (p.estado == Estado.TERMINADO ? p.getTurnaround() : "-")
            });
        }
        if (seleccion != -1 && seleccion < modeloTabla.getRowCount())
            tabla.setRowSelectionInterval(seleccion, seleccion);
    }

    // Visualizacion de CPUs
    private void drawCPUs(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int columnas = 4;
        if (NUM_CPUS <= 4)
            columnas = NUM_CPUS;

        int filas = (int) Math.ceil((double) NUM_CPUS / columnas);

        int w = panelCpus.getWidth() / columnas;
        int h = panelCpus.getHeight() / filas;

        for (int i = 0; i < NUM_CPUS; i++) {
            int col = i % columnas;
            int fila = i / columnas;

            int x = col * w + 10;
            int y = fila * h + 10;
            int boxW = w - 20;
            int boxH = h - 20;

            g2.setColor(new Color(40, 40, 60));
            g2.fillRoundRect(x, y, boxW, boxH, 10, 10);
            g2.setColor(COLOR_BORDE);
            g2.drawRoundRect(x, y, boxW, boxH, 10, 10);

            g2.setColor(COLOR_TEXTO);
            g2.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2.drawString("NUCLEO " + i, x + 10, y + 20);

            if (cpus[i] != null) {
                Proceso p = cpus[i];

                int barY = y + 30;
                int barH = boxH - 40;
                if (barH > 20)
                    barH = 20;

                g2.setColor(new Color(60, 60, 80));
                g2.fillRect(x + 10, barY, boxW - 20, barH);

                float progreso = 1.0f - ((float) p.tiempoRestante / p.tiempoRafaga);
                int anchoBarra = (int) ((boxW - 20) * progreso);
                g2.setColor(p.color);
                g2.fillRect(x + 10, barY, anchoBarra, barH);

                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Monospaced", Font.PLAIN, 10));
                if (boxH > 50) {
                    g2.drawString(p.id, x + 10, barY + barH + 12);
                    g2.drawString("T: " + p.tiempoRestante + "s", x + boxW - 50, y + 20);
                } else {
                    g2.drawString(p.id, x + 10, barY + 12);
                }

            } else {
                g2.setColor(Color.GRAY);
                g2.setFont(new Font("Monospaced", Font.ITALIC, 11));
                g2.drawString("IDLE", x + boxW / 2 - 15, y + boxH / 2 + 5);
            }
        }
    }

    // Visualizacion de RAM
    private void drawMemory(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        int w = panelMemoria.getWidth() - 30;
        int h = panelMemoria.getHeight() - 40;
        int x = 15, y = 25;

        int memoriaUsada = calcularMemoriaUsada();

        g2.setFont(FUENTE_TERMINAL);
        g2.setColor(COLOR_TEXTO);
        g2.drawString("TOTAL: " + MEMORIA_TOTAL + " MB", x, y);
        g2.drawString("USADO : " + memoriaUsada + " MB", x, y + 15);
        g2.drawString("LIBRE : " + (MEMORIA_TOTAL - memoriaUsada) + " MB", x, y + 30);

        int barY = y + 45;
        int barH = h - 60;

        g2.setColor(new Color(40, 40, 60));
        g2.fillRect(x, barY, w, barH);
        g2.setColor(COLOR_BORDE);
        g2.drawRect(x, barY, w, barH);

        int currentY = barY + barH;
        double scale = (double) barH / MEMORIA_TOTAL;

        for (Proceso p : listaTodos) {
            if (p.estado == Estado.EJECUTANDO || p.estado == Estado.SUSPENDIDO) {
                int altoBloque = (int) (p.memoriaRequerida * scale);
                currentY -= altoBloque;
                g2.setColor(p.color);
                g2.fillRect(x + 1, currentY, w - 1, altoBloque);
                g2.setColor(COLOR_FONDO);
                g2.drawLine(x, currentY, x + w, currentY);
                if (altoBloque > 15) {
                    g2.setColor(Color.BLACK);
                    g2.drawString(p.id, x + 5, currentY + 12);
                }
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SimuladorOS().setVisible(true));
    }
}
