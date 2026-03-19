package pruebamysql;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import static java.awt.Component.CENTER_ALIGNMENT;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.util.Random;

public class matola {

   
    private static final String DB_URL  = "jdbc:mysql://localhost:3306/usuarios_db"
                                        + "?useSSL=false&serverTimezone=UTC"
                                        + "&allowPublicKeyRetrieval=true";
    private static final String DB_USER = "root";   
    private static final String DB_PASS = "1234";       

    
    private static final Color AZUL     = new Color(67,  97, 238);
    private static final Color AZUL_H   = new Color(58,  86, 210);
    private static final Color FONDO    = new Color(245, 247, 250);
    private static final Color BLANCO   = Color.WHITE;
    private static final Color BORDE    = new Color(209, 213, 219);
    private static final Color TEXTO    = new Color(31,  41,  55);
    private static final Color GRIS     = new Color(107, 114, 128);
    private static final Color VERDE    = new Color(5,  150, 105);
    private static final Color ROJO     = new Color(185, 28,  28);
    private static final Color[] AVATARES_COLOR = {
        new Color(99,102,241), new Color(236,72,153),
        new Color(16,185,129), new Color(245,158,11),
        new Color(239,68,68),  new Color(6,182,212)
    };

    
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            
            try (Connection c = conectar()) { /* ok */ }
            catch (SQLException ex) {
                JOptionPane.showMessageDialog(null,
                    "No se pudo conectar a MySQL.\n\nDetalle: " + ex.getMessage(),
                    "Error de conexión", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
            new LoginVentana().setVisible(true);
        });
    }

    
    
    static class LoginVentana extends JFrame {

        private JTextField     txtUser;
        private JPasswordField txtPass;
        private JLabel         lblAvatar;
        private JLabel         lblIntentos;
        private int            fallos = 0;

        LoginVentana() {
            setTitle("AuthSystem — Login");
            setSize(420, 560);
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setLocationRelativeTo(null);
            setResizable(false);
            getContentPane().setBackground(FONDO);
            setLayout(new GridBagLayout());
            add(buildCard(), new GridBagConstraints());
            generarAvatar("");
        }

        private JPanel buildCard() {
            JPanel p = card(350, 490);

            
            p.add(titulo("Bienvenido"));
            p.add(Box.createVerticalStrut(3));
            p.add(subtitulo("Inicia sesión en tu cuenta"));
            p.add(Box.createVerticalStrut(16));

            
            lblAvatar = new JLabel();
            lblAvatar.setAlignmentX(CENTER_ALIGNMENT);
            p.add(lblAvatar);
            p.add(Box.createVerticalStrut(6));

            JButton btnAvatar = botonSecundario("↻ Cambiar avatar");
            btnAvatar.setAlignmentX(CENTER_ALIGNMENT);
            btnAvatar.addActionListener(e ->
                generarAvatar(txtUser.getText().trim()));
            p.add(btnAvatar);
            p.add(Box.createVerticalStrut(20));

            
            p.add(campoTexto("Usuario", false));
            p.add(Box.createVerticalStrut(12));
            p.add(campoTexto("Contraseña", true));
            p.add(Box.createVerticalStrut(10));

            
            lblIntentos = new JLabel(" ");
            lblIntentos.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            lblIntentos.setForeground(ROJO);
            lblIntentos.setAlignmentX(CENTER_ALIGNMENT);
            p.add(lblIntentos);
            p.add(Box.createVerticalStrut(14));

            
            JButton btnOk      = botonPrimario("Iniciar sesión");
            JButton btnLimpiar = botonSecundario("Limpiar");
            p.add(filaBotones(btnOk, btnLimpiar));
            p.add(Box.createVerticalStrut(16));

            
            p.add(enlace("¿No tienes cuenta?", "Regístrate", () -> {
                new RegistroVentana(this).setVisible(true);
                setVisible(false);
            }));

            
            btnOk.addActionListener(e -> doLogin());
            btnLimpiar.addActionListener(e -> limpiar());
            txtPass.addActionListener(e -> doLogin());

            return p;
        }

        private JPanel campoTexto(String label, boolean pass) {
            JPanel p = new JPanel();
            p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
            p.setOpaque(false);
            p.setMaximumSize(new Dimension(270, 58));
            p.setAlignmentX(CENTER_ALIGNMENT);
            JLabel lbl = new JLabel(label);
            lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
            lbl.setForeground(TEXTO);
            p.add(lbl);
            p.add(Box.createVerticalStrut(4));
            if (pass) {
                txtPass = new JPasswordField();
                estilo(txtPass); p.add(txtPass);
            } else {
                txtUser = new JTextField();
                estilo(txtUser); p.add(txtUser);
            }
            return p;
        }

        private void doLogin() {
            String user = txtUser.getText().trim();
            String pass = new String(txtPass.getPassword());
            if (user.isEmpty() || pass.isEmpty()) {
                warn("Por favor completa todos los campos.", "Campos vacíos"); return;
            }
            try (Connection con = conectar()) {
                PreparedStatement ps = con.prepareStatement(
                    "SELECT username FROM usuarios WHERE username=? AND password=?");
                ps.setString(1, user);
                ps.setString(2, sha256(pass));
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    fallos = 0;
                    lblIntentos.setText(" ");
                    JOptionPane.showMessageDialog(this,
                        "¡Bienvenido al sistema, " + rs.getString("username") + "! 🎉",
                        "Acceso concedido", JOptionPane.INFORMATION_MESSAGE);
                    generarAvatar(user);
                    limpiar();
                } else {
                    fallos++;
                    registrarFallo(user);
                    int bd = fallosBD(user);
                    lblIntentos.setText("⚠ Intentos en sesión: " + fallos + "  |  BD (24 h): " + bd);
                    error("Credenciales inválidas.\nIntento #" + fallos, "Acceso denegado");
                }
            } catch (SQLException ex) {
                error("Error de BD:\n" + ex.getMessage(), "Error");
            }
        }

        private void generarAvatar(String seed) {
            String letra = seed.isEmpty() ? "?" : seed.substring(0, 1).toUpperCase();
            Color  color = AVATARES_COLOR[new Random().nextInt(AVATARES_COLOR.length)];
            lblAvatar.setIcon(new ImageIcon(avatarLetra(letra, color, 82)));
        }

        private void limpiar() {
            txtUser.setText(""); txtPass.setText(""); txtUser.requestFocus();
        }
    }

    
    static class RegistroVentana extends JFrame {

        private JTextField     txtUser;
        private JPasswordField txtPass, txtConf;
        private JLabel         lblPassInfo, lblMatchInfo;
        private final JFrame   padre;

        RegistroVentana(JFrame padre) {
            this.padre = padre;
            setTitle("AuthSystem — Registro");
            setSize(420, 590);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            setLocationRelativeTo(padre);
            setResizable(false);
            getContentPane().setBackground(FONDO);
            setLayout(new GridBagLayout());
            add(buildCard(), new GridBagConstraints());
            addWindowListener(new WindowAdapter() {
                @Override public void windowClosed(WindowEvent e) {
                    if (padre != null) padre.setVisible(true);
                }
            });
        }

        private JPanel buildCard() {
            JPanel p = card(350, 525);

            p.add(titulo("Crear cuenta"));
            p.add(Box.createVerticalStrut(3));
            p.add(subtitulo("Completa los campos para registrarte"));
            p.add(Box.createVerticalStrut(22));

            
            p.add(campoCon("Usuario", 0));
            p.add(Box.createVerticalStrut(12));
            p.add(campoCon("Contraseña", 1));
            p.add(Box.createVerticalStrut(3));
            lblPassInfo = infoLabel("Mínimo 6 caracteres");
            lblPassInfo.setAlignmentX(CENTER_ALIGNMENT);
            p.add(lblPassInfo);
            p.add(Box.createVerticalStrut(10));
            p.add(campoCon("Confirmar contraseña", 2));
            p.add(Box.createVerticalStrut(3));
            lblMatchInfo = infoLabel(" ");
            lblMatchInfo.setAlignmentX(CENTER_ALIGNMENT);
            p.add(lblMatchInfo);
            p.add(Box.createVerticalStrut(18));

            JButton btnReg     = botonPrimario("Crear cuenta");
            JButton btnLimpiar = botonSecundario("Limpiar");
            p.add(filaBotones(btnReg, btnLimpiar));
            p.add(Box.createVerticalStrut(16));
            p.add(enlace("¿Ya tienes cuenta?", "Inicia sesión", this::volver));

            btnReg.addActionListener(e -> doRegistro());
            btnLimpiar.addActionListener(e -> limpiar());
            return p;
        }

        private JPanel campoCon(String label, int tipo) {
            JPanel p = new JPanel();
            p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
            p.setOpaque(false);
            p.setMaximumSize(new Dimension(270, 58));
            p.setAlignmentX(CENTER_ALIGNMENT);
            JLabel lbl = new JLabel(label);
            lbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
            lbl.setForeground(TEXTO);
            p.add(lbl);
            p.add(Box.createVerticalStrut(4));
            switch (tipo) {
                case 0 -> { txtUser = new JTextField(); estilo(txtUser); p.add(txtUser); }
                case 1 -> {
                    txtPass = new JPasswordField();
                    estilo(txtPass);
                    txtPass.addKeyListener(new KeyAdapter() {
                        @Override public void keyReleased(KeyEvent e) { validarUI(); }
                    });
                    p.add(txtPass);
                }
                default -> {
                    txtConf = new JPasswordField();
                    estilo(txtConf);
                    txtConf.addKeyListener(new KeyAdapter() {
                        @Override public void keyReleased(KeyEvent e) { validarMatch(); }
                    });
                    p.add(txtConf);
                }
            }
            return p;
        }

        private void validarUI() {
            String p = new String(txtPass.getPassword());
            if (p.isEmpty()) {
                lblPassInfo.setForeground(GRIS); lblPassInfo.setText("Mínimo 6 caracteres");
            } else if (p.length() < 6) {
                lblPassInfo.setForeground(ROJO);
                lblPassInfo.setText("✗ Faltan " + (6 - p.length()) + " carácter(es)");
            } else {
                lblPassInfo.setForeground(VERDE); lblPassInfo.setText("✓ Longitud correcta");
            }
            validarMatch();
        }

        private void validarMatch() {
            String p1 = new String(txtPass.getPassword());
            String p2 = new String(txtConf.getPassword());
            if (p2.isEmpty()) { lblMatchInfo.setText(" "); return; }
            if (p1.equals(p2)) { lblMatchInfo.setForeground(VERDE); lblMatchInfo.setText("✓ Coinciden"); }
            else                { lblMatchInfo.setForeground(ROJO);  lblMatchInfo.setText("✗ No coinciden"); }
        }

        private void doRegistro() {
            String user = txtUser.getText().trim();
            String pass = new String(txtPass.getPassword());
            String conf = new String(txtConf.getPassword());

            if (user.isEmpty() || pass.isEmpty() || conf.isEmpty()) {
                warn("Todos los campos son obligatorios.", "Campos vacíos"); return;
            }
            if (pass.length() < 6) {
                warn("La contraseña debe tener al menos 6 caracteres.", "Contraseña débil"); return;
            }
            if (!pass.equals(conf)) {
                error("Las contraseñas no coinciden.", "Error de validación"); return;
            }
            try (Connection con = conectar()) {
                PreparedStatement chk = con.prepareStatement(
                    "SELECT COUNT(*) FROM usuarios WHERE username=?");
                chk.setString(1, user);
                ResultSet rs = chk.executeQuery();
                rs.next();
                if (rs.getInt(1) > 0) {
                    warn("El usuario \"" + user + "\" ya existe.", "Usuario duplicado"); return;
                }
                PreparedStatement ins = con.prepareStatement(
                    "INSERT INTO usuarios (username, password) VALUES (?,?)");
                ins.setString(1, user);
                ins.setString(2, sha256(pass));
                ins.executeUpdate();
                JOptionPane.showMessageDialog(this,
                    "¡Usuario registrado correctamente! ✅",
                    "Registro exitoso", JOptionPane.INFORMATION_MESSAGE);
                limpiar();
                volver();
            } catch (SQLException ex) {
                error("Error de BD:\n" + ex.getMessage(), "Error");
            }
        }

        private void limpiar() {
            txtUser.setText(""); txtPass.setText(""); txtConf.setText("");
            lblPassInfo.setForeground(GRIS); lblPassInfo.setText("Mínimo 6 caracteres");
            lblMatchInfo.setText(" ");
        }

        private void volver() { dispose(); if (padre != null) padre.setVisible(true); }
    }

    
    private static JPanel card(int w, int h) {
        JPanel p = new JPanel();
        p.setBackground(BLANCO);
        p.setBorder(new CompoundBorder(
            new LineBorder(BORDE, 1, true),
            new EmptyBorder(28, 38, 28, 38)));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setPreferredSize(new Dimension(w, h));
        return p;
    }

    private static JLabel titulo(String txt) {
        JLabel l = new JLabel(txt);
        l.setFont(new Font("Segoe UI", Font.BOLD, 25));
        l.setForeground(TEXTO);
        l.setAlignmentX(CENTER_ALIGNMENT);
        return l;
    }

    private static JLabel subtitulo(String txt) {
        JLabel l = new JLabel(txt);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        l.setForeground(GRIS);
        l.setAlignmentX(CENTER_ALIGNMENT);
        return l;
    }

    private static JLabel infoLabel(String txt) {
        JLabel l = new JLabel(txt);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(GRIS);
        return l;
    }

    private static void estilo(JComponent c) {
        c.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        c.setPreferredSize(new Dimension(270, 36));
        c.setMaximumSize(new Dimension(270, 36));
        c.setBorder(new CompoundBorder(
            new LineBorder(BORDE, 1, true),
            new EmptyBorder(3, 10, 3, 10)));
    }

    private static JButton botonPrimario(String txt) {
        JButton b = new JButton(txt);
        b.setFont(new Font("Segoe UI", Font.BOLD, 13));
        b.setBackground(AZUL); b.setForeground(BLANCO);
        b.setFocusPainted(false); b.setBorderPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { b.setBackground(AZUL_H); }
            @Override public void mouseExited(MouseEvent e)  { b.setBackground(AZUL);   }
        });
        return b;
    }

    private static JButton botonSecundario(String txt) {
        JButton b = new JButton(txt);
        b.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        b.setBackground(FONDO); b.setForeground(TEXTO);
        b.setFocusPainted(false);
        b.setBorder(new LineBorder(BORDE, 1, true));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private static JPanel filaBotones(JButton b1, JButton b2) {
        JPanel p = new JPanel(new GridLayout(1, 2, 10, 0));
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(270, 38));
        p.setAlignmentX(CENTER_ALIGNMENT);
        p.add(b1); p.add(b2);
        return p;
    }

    private static JPanel enlace(String texto, String link, Runnable accion) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(270, 22));
        JLabel l1 = new JLabel(texto);
        l1.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        l1.setForeground(GRIS);
        JLabel l2 = new JLabel(link);
        l2.setFont(new Font("Segoe UI", Font.BOLD, 12));
        l2.setForeground(AZUL);
        l2.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l2.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { accion.run(); }
        });
        p.add(l1); p.add(l2);
        return p;
    }

    
    static Connection conectar() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
        } catch (ClassNotFoundException e) {
            throw new SQLException("Driver MySQL no encontrado.", e);
        }
    }

    static String sha256(String txt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(txt.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    static void registrarFallo(String user) {
        try (Connection c = conectar();
             PreparedStatement ps = c.prepareStatement(
                 "INSERT INTO intentos_fallidos (username) VALUES (?)")) {
            ps.setString(1, user); ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    static int fallosBD(String user) {
        try (Connection c = conectar();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT COUNT(*) FROM intentos_fallidos "
                 + "WHERE username=? AND fecha_hora >= DATE_SUB(NOW(),INTERVAL 24 HOUR)")) {
            ps.setString(1, user);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException ignored) {}
        return 0;
    }

    static void warn(String msg, String title) {
        JOptionPane.showMessageDialog(null, msg, title, JOptionPane.WARNING_MESSAGE);
    }

    static void error(String msg, String title) {
        JOptionPane.showMessageDialog(null, msg, title, JOptionPane.ERROR_MESSAGE);
    }

    
    static BufferedImage avatarLetra(String letra, Color fondo, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setClip(new Ellipse2D.Float(0, 0, size, size));
        g.setColor(fondo);
        g.fillRect(0, 0, size, size);
        g.setClip(null);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI", Font.BOLD, size / 2));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(letra,
            (size - fm.stringWidth(letra)) / 2,
            (size - fm.getHeight()) / 2 + fm.getAscent());
        g.dispose();
        return img;
    }
}
