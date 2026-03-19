
package pruebamysql;


import java.sql.*;
import java.util.Scanner;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

public class Terminal {

 
    private static final String URL  = "jdbc:mysql://localhost:3306/usuarios_db"
                                     + "?useSSL=false&serverTimezone=UTC";
    private static final String USER = "root";  
    private static final String PASS = "1234";       

    private static final Scanner sc = new Scanner(System.in);

   
    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════╗");
        System.out.println("║     SISTEMA DE AUTENTICACIÓN     ║");
        System.out.println("╚══════════════════════════════════╝");

       
        try (Connection con = conectar()) {
            System.out.println("✔ Conexión a MySQL exitosa\n");
        } catch (SQLException e) {
            System.out.println("✘ No se pudo conectar a MySQL: " + e.getMessage());
            return;
        }
 
        boolean salir = false
      ;
        while (!salir) {
            System.out.println("┌──────────────────────────────────┐");
            System.out.println("│  1. Iniciar sesión               │");
            System.out.println("│  2. Registrar usuario            │");
            System.out.println("│  3. Salir                        │");
            System.out.println("└──────────────────────────────────┘");
            System.out.print("Elige una opción: ");
            String opcion = sc.nextLine().trim();

            switch (opcion) {
                case "1" -> login();
                case "2" -> registrar();
                case "3" -> { salir = true; System.out.println("\n¡Hasta luego! 👋"); }
                default  -> System.out.println("⚠ Opción inválida. Intenta de nuevo.\n");
            }
        }
    }

    
    private static void login() {
        System.out.println("\n── Iniciar sesión ──────────────────");
        System.out.print("Usuario:     ");
        String username = sc.nextLine().trim();
        System.out.print("Contraseña:  ");
        String password = sc.nextLine().trim();

        if (username.isEmpty() || password.isEmpty()) {
            System.out.println("✘ Los campos no pueden estar vacíos.\n");
            return;
        }

        String sql = "SELECT id, username FROM usuarios "
                   + "WHERE username = ? AND password = ?";

        try (Connection con = conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, username);
            ps.setString(2, sha256(password));

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                System.out.println("✔ ¡Bienvenido al sistema, "
                    + rs.getString("username") + "! 🎉\n");
            } else {
                registrarIntentoFallido(username);
                int intentos = contarIntentosFallidos(username);
                System.out.println("✘ Credenciales inválidas.");
                System.out.println("  Intentos fallidos (últimas 24 h): " + intentos + "\n");
            }

        } catch (SQLException e) {
            System.out.println("✘ Error de BD: " + e.getMessage() + "\n");
        }
    }

   
    private static void registrar() {
        System.out.println("\n── Registrar usuario ───────────────");
        System.out.print("Usuario:             ");
        String username = sc.nextLine().trim();
        System.out.print("Contraseña:          ");
        String password = sc.nextLine().trim();
        System.out.print("Confirmar contraseña:");
        String confirmar = sc.nextLine().trim();

       
        if (username.isEmpty() || password.isEmpty() || confirmar.isEmpty()) {
            System.out.println("✘ Todos los campos son obligatorios.\n");
            return;
        }
        if (password.length() < 6) {
            System.out.println("✘ La contraseña debe tener al menos 6 caracteres.\n");
            return;
        }
        if (!password.equals(confirmar)) {
            System.out.println("✘ Las contraseñas no coinciden.\n");
            return;
        }

        try (Connection con = conectar()) {

            // Verificar si el usuario ya existe
            PreparedStatement check = con.prepareStatement(
                "SELECT COUNT(*) FROM usuarios WHERE username = ?");
            check.setString(1, username);
            ResultSet rs = check.executeQuery();
            rs.next();
            if (rs.getInt(1) > 0) {
                System.out.println("✘ El usuario \"" + username + "\" ya existe.\n");
                return;
            }

           
            PreparedStatement insert = con.prepareStatement(
                "INSERT INTO usuarios (username, password) VALUES (?, ?)");
            insert.setString(1, username);
            insert.setString(2, sha256(password));
            insert.executeUpdate();

            System.out.println("✔ ¡Usuario registrado correctamente! ✅\n");

        } catch (SQLException e) {
            System.out.println("✘ Error de BD: " + e.getMessage() + "\n");
        }
    }

    private static void registrarIntentoFallido(String username) {
        try (Connection con = conectar();
             PreparedStatement ps = con.prepareStatement(
                 "INSERT INTO intentos_fallidos (username) VALUES (?)")) {
            ps.setString(1, username);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    private static int contarIntentosFallidos(String username) {
        String sql = "SELECT COUNT(*) FROM intentos_fallidos "
                   + "WHERE username = ? "
                   + "  AND fecha_hora >= DATE_SUB(NOW(), INTERVAL 24 HOUR)";
        try (Connection con = conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException ignored) {}
        return 0;
    }

    
    private static Connection conectar() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(URL, USER, PASS);
        } catch (ClassNotFoundException e) {
            throw new SQLException("Driver MySQL no encontrado.", e);
        }
    }

    private static String sha256(String texto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(texto.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 no disponible.", e);
        }
    }
}