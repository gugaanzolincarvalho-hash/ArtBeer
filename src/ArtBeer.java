import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Executors;

public class ArtBeer {
    private static final Gson JSON = new Gson();
    private static String banco;
    record Produto(int id, String nome, String categoria, String descricao, int preco, int estoque) {}

    public static void main(String[] args) throws Exception {
        var config = new Properties();
        config.setProperty("porta", "3000");
        config.setProperty("host", "127.0.0.1");
        config.setProperty("banco", "dados/artbeer.sqlite");
        var arquivo = Path.of("conexao.properties");
        if (Files.exists(arquivo)) {
            try (var reader = Files.newBufferedReader(arquivo)) { config.load(reader); }
        }
        var caminho = Path.of(config.getProperty("banco")).toAbsolutePath();
        Files.createDirectories(caminho.getParent());
        banco = "jdbc:sqlite:" + caminho;
        try (var db = conectar(); var comando = db.createStatement()) {
            comando.execute("PRAGMA journal_mode=WAL");
            db.setAutoCommit(false);
            for (String sql : List.of("esquema.sql", "catalogo.sql")) {
                for (String trecho : Files.readString(Path.of("banco", sql)).split(";")) {
                    if (!trecho.isBlank()) comando.execute(trecho);
                }
            }
            db.commit();
        }
        int porta = Integer.parseInt(config.getProperty("porta"));
        String host = config.getProperty("host");
        var servidor = HttpServer.create(new InetSocketAddress(host, porta), 0);
        servidor.createContext("/", ArtBeer::atender);
        servidor.setExecutor(Executors.newFixedThreadPool(8));
        servidor.start();
        System.out.printf("ArtBeer disponível em http://%s:%d%n", host, porta);
    }

    private static Connection conectar() throws SQLException {
        var config = new org.sqlite.SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);
        return DriverManager.getConnection(banco, config.toProperties());
    }

    private static void atender(HttpExchange troca) throws IOException {
        try (troca) {
            try {
                String rota = troca.getRequestURI().getPath();
                String metodo = troca.getRequestMethod();
                if (rota.equals("/api/produtos") && metodo.equals("GET")) {
                    json(troca, 200, Map.of("produtos", produtos(), "frete", Pedido.FRETE));
                } else if (rota.equals("/api/pedidos") && metodo.equals("POST")) {
                    if (!Optional.ofNullable(troca.getRequestHeaders().getFirst("Content-Type"))
                            .orElse("").split(";", 2)[0].strip().equalsIgnoreCase("application/json")) {
                        json(troca, 415, Map.of("erro", "Envie os dados em JSON."));
                        return;
                    }
                    byte[] corpo = troca.getRequestBody().readNBytes(16001);
                    if (corpo.length > 16000) {
                        json(troca, 413, Map.of("erro", "Pedido muito grande."));
                        return;
                    }
                    var dados = JSON.fromJson(new String(corpo, StandardCharsets.UTF_8), Pedido.Dados.class);
                    try (var db = conectar()) {
                        json(troca, 201, Pedido.salvar(db, dados));
                    }
                } else if (metodo.equals("GET")) {
                    pagina(troca, rota);
                } else {
                    json(troca, 405, Map.of("erro", "Método indisponível."));
                }
            } catch (IllegalArgumentException | JsonParseException erro) {
                json(troca, 400, Map.of("erro", erro instanceof JsonParseException ? "Pedido inválido." : erro.getMessage()));
            } catch (IllegalStateException erro) {
                json(troca, 409, Map.of("erro", erro.getMessage()));
            } catch (SQLException erro) {
                erro.printStackTrace();
                json(troca, 503, Map.of("erro", "Banco de dados temporariamente indisponível."));
            }
        }
    }

    private static List<Produto> produtos() throws SQLException {
        var lista = new ArrayList<Produto>();
        try (var db = conectar(); var comando = db.createStatement();
             var r = comando.executeQuery("SELECT * FROM produtos ORDER BY id")) {
            while (r.next()) {
                lista.add(new Produto(r.getInt("id"), r.getString("nome"), r.getString("categoria"),
                    r.getString("descricao"), r.getInt("preco"), r.getInt("estoque")));
            }
        }
        return lista;
    }

    private static void pagina(HttpExchange troca, String rota) throws IOException {
        if (rota.equals("/")) rota = "/index.html";
        if (!rota.matches("/(?:index\\.html|app\\.js|estilo\\.css)")) {
            json(troca, 404, Map.of("erro", "Página não encontrada."));
            return;
        }
        var arquivo = Path.of("web" + rota);
        if (!Files.isRegularFile(arquivo)) {
            json(troca, 404, Map.of("erro", "Arquivo não encontrado."));
            return;
        }
        String tipo = switch (rota.substring(rota.lastIndexOf('.') + 1)) {
            case "js" -> "text/javascript; charset=utf-8";
            case "css" -> "text/css; charset=utf-8";
            default -> "text/html; charset=utf-8";
        };
        responder(troca, 200, tipo, Files.readAllBytes(arquivo));
    }

    private static void json(HttpExchange troca, int status, Object objeto) throws IOException {
        troca.getResponseHeaders().set("Cache-Control", "no-store");
        responder(troca, status, "application/json; charset=utf-8",
            JSON.toJson(objeto).getBytes(StandardCharsets.UTF_8));
    }

    private static void responder(HttpExchange troca, int status, String tipo, byte[] bytes) throws IOException {
        troca.getResponseHeaders().set("Content-Type", tipo);
        troca.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        troca.sendResponseHeaders(status, bytes.length);
        troca.getResponseBody().write(bytes);
    }
}
